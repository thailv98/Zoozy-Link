# Zoozy Link release rules.

# kotlinx.serialization: keep generated serializers for saved game snapshots.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.zoozy.link.** {
    *** Companion;
}
-keepclasseswithmembers class com.zoozy.link.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.zoozy.link.**$$serializer { *; }

# Google Play Billing ships its own consumer rules; nothing extra is required.

# Strip verbose logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
