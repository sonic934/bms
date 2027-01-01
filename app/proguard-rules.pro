# Релизная сборка JBD BMS: R8 + shrink resources.
# BLE, JSON и компоненты манифеста должны остаться доступными после минификации.

-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

-keep class com.sonic934.jbdbms.MainActivity { *; }
-keep class com.sonic934.jbdbms.service.BmsForegroundService { *; }
-keep class com.sonic934.jbdbms.ble.** { *; }
-keep class com.sonic934.jbdbms.protocol.** { *; }
-keep class com.sonic934.jbdbms.data.GpsTracker { *; }
-keep class com.sonic934.jbdbms.data.GpsTracker$* { *; }
-keep class * implements android.location.LocationListener { *; }
-keep class * extends android.location.GnssStatus$Callback { *; }

-keep class org.json.** { *; }
-dontwarn org.json.**

-keep class kotlin.Metadata { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

-keep class androidx.core.content.FileProvider { *; }
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
