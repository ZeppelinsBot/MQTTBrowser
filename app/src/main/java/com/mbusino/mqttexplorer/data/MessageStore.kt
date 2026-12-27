package com.mbusino.mqttexplorer.data

import android.content.Context
import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Persists the in-memory message history (topic -> messages) as a single JSON file
 * in filesDir so it survives process death (issue #11, v1.26).
 *
 * Writes are asynchronous and debounced: the latest snapshot is written at most
 * every [DEBOUNCE_MS] on an IO dispatcher, never on the Paho callback thread.
 * Callers pass a snapshot provider, which is invoked on the IO thread right before
 * writing (so no costly copy happens on the MQTT callback).
 *
 * Limits: [MAX_PER_TOPIC] messages per topic and [MAX_TOTAL] messages overall;
 * the oldest messages are dropped first.
 */
object MessageStore {
    private const val TAG = "MessageStore"
    private const val FILE_NAME = "message_history.json"
    const val MAX_PER_TOPIC = 1000
    const val MAX_TOTAL = 20000
    private const val DEBOUNCE_MS = 2000L

    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val ioLock = Any()

    private var pending = false
    private var flushJob: Job? = null

    /** Compact on-disk form; short keys keep the file small. */
    private data class StoredMessage(
        val p: String,
        val b: String? = null,   // base64 raw payload, only for binary messages
        val t: Long = 0,         // timestamp millis
        val r: Boolean = false   // retained flag
    )

    private data class StoredTopic(
        val topic: String,
        val messages: List<StoredMessage>
    )

    private fun file(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    /**
     * Loads the persisted history. Returns an empty map when the file is missing
     * or corrupt — never throws.
     */
    fun load(context: Context): MutableMap<String, MutableList<TopicMessage>> {
        val result = LinkedHashMap<String, MutableList<TopicMessage>>()
        try {
            val f = file(context)
            if (!f.exists()) return result
            val stored = gson.fromJson(f.readText(), Array<StoredTopic>::class.java) ?: return result
            var total = 0
            for (entry in stored) {
                val topic = entry.topic
                if (topic.isNullOrEmpty() || entry.messages == null) continue
                val list = result.getOrPut(topic) { mutableListOf() }
                for (sm in entry.messages) {
                    val raw = sm.b?.let {
                        runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull()
                    }
                    list.add(
                        TopicMessage(
                            payload = sm.p ?: "",
                            rawPayload = raw,
                            timestamp = if (sm.t > 0) sm.t else System.currentTimeMillis(),
                            isRetained = sm.r
                        )
                    )
                }
                if (list.size > MAX_PER_TOPIC) {
                    list.subList(0, list.size - MAX_PER_TOPIC).clear()
                }
                total += list.size
            }
            // Global cap: drop the oldest messages across all topics
            if (total > MAX_TOTAL) {
                val all = ArrayList<Pair<Long, String>>(total)
                for ((topic, list) in result) {
                    for (m in list) all.add(m.timestamp to topic)
                }
                all.sortBy { it.first }
                var toDrop = total - MAX_TOTAL
                for ((_, topic) in all) {
                    if (toDrop <= 0) break
                    val list = result[topic] ?: continue
                    if (list.isNotEmpty()) {
                        list.removeAt(0)
                        toDrop--
                    }
                }
                result.entries.removeAll { it.value.isEmpty() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not load message history, starting empty", e)
            result.clear()
        }
        return result
    }

    /**
     * Requests a debounced write. [snapshotProvider] is called on the IO thread and
     * must return an immutable copy of the current history.
     */
    fun scheduleSave(context: Context, snapshotProvider: () -> Map<String, List<TopicMessage>>) {
        val appContext = context.applicationContext
        synchronized(lock) {
            latestProvider = snapshotProvider
            pending = true
            if (flushJob?.isActive == true) return
            startFlushJobLocked(appContext)
        }
    }

    private var latestProvider: (() -> Map<String, List<TopicMessage>>)? = null

    private fun startFlushJobLocked(context: Context) {
        flushJob = scope.launch {
            delay(DEBOUNCE_MS)
            while (true) {
                val provider = synchronized(lock) {
                    if (!pending) null else {
                        pending = false
                        latestProvider
                    }
                } ?: break
                writeSnapshot(context, provider)
            }
            synchronized(lock) {
                flushJob = null
                // A save request raced with the end of the loop -> restart the timer
                if (pending) startFlushJobLocked(context)
            }
        }
    }

    private fun writeSnapshot(context: Context, provider: () -> Map<String, List<TopicMessage>>) {
        try {
            val snapshot = provider()
            val json = serialize(snapshot)
            synchronized(ioLock) {
                val f = file(context)
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.writeText(json)
                if (!tmp.renameTo(f)) {
                    f.writeText(json)
                    tmp.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not save message history", e)
        }
    }

    /** Writes any pending snapshot immediately (called from onPause / process stop). */
    fun flush(context: Context) {
        val provider = synchronized(lock) {
            if (!pending) return
            pending = false
            flushJob?.cancel()
            flushJob = null
            latestProvider
        } ?: return
        writeSnapshot(context, provider)
    }

    /** Deletes the persisted history (explicit user action only). */
    fun clear(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            pending = false
            flushJob?.cancel()
            flushJob = null
            latestProvider = null
        }
        try {
            synchronized(ioLock) {
                val f = file(appContext)
                if (f.exists()) f.delete()
                File(f.parentFile, f.name + ".tmp").delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete message history", e)
        }
    }

    private fun serialize(snapshot: Map<String, List<TopicMessage>>): String {
        val out = ArrayList<StoredTopic>(snapshot.size)
        for ((topic, msgs) in snapshot) {
            if (msgs.isEmpty()) continue
            out.add(
                StoredTopic(
                    topic = topic,
                    messages = msgs.map { m ->
                        val raw = m.rawPayload
                        // Only keep raw bytes for binary payloads; text is already in `p`.
                        val binary = raw != null && (m.payload.indexOf('\uFFFD') >= 0 || m.isImage)
                        StoredMessage(
                            p = m.payload,
                            b = if (binary) Base64.encodeToString(raw, Base64.NO_WRAP) else null,
                            t = m.timestamp,
                            r = m.isRetained
                        )
                    }
                )
            )
        }
        return gson.toJson(out)
    }
}
