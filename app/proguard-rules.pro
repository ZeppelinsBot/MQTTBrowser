# Add project specific ProGuard rules here.
-keepattributes Signature
-keepattributes *Annotation*

# Eclipse Paho
-keep class org.eclipse.paho.** { *; }
-dontwarn org.eclipse.paho.**

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keep class com.mbusino.mqttexplorer.data.** { *; }

# Tink (pulled in by androidx.security:security-crypto) references compile-time
# annotations that are not on the runtime classpath. Required for R8 to succeed.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
