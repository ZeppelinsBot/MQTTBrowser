# MQTT Browser

<p align="center">
  <img src="logo.png" width="128" alt="MQTT Browser Logo">
</p>

[![version](https://img.shields.io/badge/version-1.25-brightgreen.svg)](CHANGELOG.md)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

A native Android MQTT client that provides a structured topic browser with message history.

Inspired by [MQTT Explorer](https://github.com/thomasnordquist/MQTT-Explorer) by Thomas Nordquist — reimplemented as a native Android app.

## Features

- **Topic Tree** — Hierarchical, collapsible view of all MQTT topics (auto-subscribes to `#`)
- **Branch Statistics** — Parent nodes show record count and total message count across child topics
- **Message History** — Tap any topic to view the message log with timestamps and delta time between messages
- **Live Updates** — New messages appear in real-time
- **JSON Pretty-Print** — JSON payloads formatted with 2-space indentation
- **JSON Diff Mode** — Changed values highlighted in green, unchanged dimmed; toggleable
- **Image Rendering** — JPEG, PNG, GIF, BMP, WebP auto-detected from raw MQTT bytes
- **Expand / Collapse** — Long messages truncated to 8 lines with tap-to-expand
- **Search & Filter** — Filter the topic tree by name
- **MQTT Publish** — Send messages to any topic with QoS (0/1/2) and retain flag; topic pre-filled from detail view
- **Subscribe / Unsubscribe** — Add wildcard subscriptions (e.g. `MBusino/#`) via FAB
- **Two Subscribe Modes** — Wildcard `#` (default) or single-path mode `<path>/#`; mode switches apply live, no reconnect needed
- **Subscribe FAB Mode Indicator** — FAB shows `+` (wildcard) / `#` (path); tap `#` to switch back to wildcard immediately
- **Subscribe Dialog Warning** — warns that the wildcard subscription will be deactivated when you enter a path manually
- **Long-Press Subscribe** — long-press any tree node → "Subscribe to this path only" (plus "Delete retained" when a retained message exists); entering path mode clears the tree so it rebuilds from the new filter
- **Reconnect Path Prompt** — reconnecting in path mode asks Yes/No whether to re-enable the wildcard
- **Connection Manager** — Save and reuse broker connections (encrypted with AES256 via Android Keystore)
- **Auto-Reconnect** — Reconnects automatically when the app returns from background
- **Manual Reconnect** — Reconnect button when connection is lost
- **Dark Mode** — Follows system theme
- **Natural Sort** — "1_energy" sorts before "19_energy"
- **TLS/SSL Encryption** — Secure MQTT connections with `ssl://` protocol
- **Trust All Certificates** — Accept self-signed certs for Homelab setups
- **CA Certificate Import** — Import your own CA via Android file picker (PEM/DER)
- **Retained Badge** — 📌 shown next to retained messages in tree and detail view
- **Delete Retained** — Long-press a topic in the tree to delete its retained message (sends empty retained publish)

| Connection | Topic Tree | Long-Press Menu | Path Subscribe |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/01_connection.jpg" width="225" alt="Connection screen"> | <img src="screenshots/02_topic_tree.jpg" width="225" alt="Topic tree with message counts"> | <img src="screenshots/03_path_subscribe_menu.jpg" width="225" alt="Long-press action menu"> | <img src="screenshots/04_subscribe_path_dialog.jpg" width="225" alt="Path subscribe confirmation"> |

## Requirements

- Android 8.0+ (API 26)
- Any MQTT broker (tested with Mosquitto)

## Installation

Download the latest `.apk` from [Releases](../../releases) and install it. You may need to enable "Unknown sources" in your Android settings.

## Usage

1. Enter your broker address (default: `192.168.1.8:1883`)
2. Optionally enter username/password
3. Tap **Connect**
4. Browse the topic tree — tap a topic to see its message history
5. Use the **+** button to subscribe to specific topics or wildcards

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **MQTT:** Eclipse Paho MQTT Client v3 (`MqttAsyncClient`)
- **Architecture:** Single Activity, Jetpack Navigation, ViewModel per screen
- **Build:** Gradle 8.5, compileSdk 36, minSdk 26 (release builds minified with R8)

## Project Structure

```
MQTTBrowser/
├── app/src/main/java/com/mbusino/mqttexplorer/
│   ├── MainActivity.kt              # Navigation host + lifecycle handling
│   ├── MqttExplorerApp.kt           # Application class
│   ├── mqtt/MqttManager.kt          # MQTT client wrapper (singleton)
│   ├── data/
│   │   ├── TopicNode.kt             # Topic tree model + branch stats
│   │   └── ConnectionSettings.kt    # Connection data + SharedPreferences storage
│   ├── viewmodel/
│   │   ├── ConnectionViewModel.kt   # Connection screen logic
│   │   ├── TreeViewModel.kt         # Tree screen logic
│   │   └── DetailViewModel.kt       # Detail screen logic
│   └── ui/
│       ├── theme/                    # Material 3 theme (Color, Type, Theme)
│       ├── screens/
│       │   ├── ConnectionScreen.kt   # Broker connection UI
│       │   ├── TreeScreen.kt         # Topic tree browser
│       │   └── DetailScreen.kt       # Message history view
│       └── components/
│           └── TopicTreeItem.kt      # Tree node component with branch stats
```

## Attribution & Credits

This project was **inspired by** [MQTT Explorer](https://github.com/thomasnordquist/MQTT-Explorer) by Thomas Nordquist. MQTT Explorer is a comprehensive Electron/React desktop MQTT client licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

**MQTT Browser is a complete native Android rewrite** — none of the original source code was used. The concept (hierarchical topic tree, message history per topic, search/filter) comes from MQTT Explorer, but the implementation is entirely new:

| Component | Origin |
|---|---|
| Topic tree model (`TopicNode`) | Written from scratch |
| MQTT client wrapper (`MqttManager`) | Written from scratch (Eclipse Paho) |
| All UI screens (Compose) | Written from scratch (Material 3) |
| Connection storage | Written from scratch (EncryptedSharedPreferences + Gson, AES256 via Android Keystore) |
| Branch statistics | New feature (not in original MQTT Explorer) |
| Auto-reconnect | New feature (not in original MQTT Explorer) |

**Concept & Requirements:** Zeppelin500  
**Design, Code & Implementation:** ZeppelinsBot (Data)

## License

This project is released under the [GNU General Public License v3.0](LICENSE).

## Changelog

See [CHANGELOG.md](CHANGELOG.md).
