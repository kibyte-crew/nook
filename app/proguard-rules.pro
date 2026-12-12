# Nook release rules. Keep this list short; most libraries ship consumer rules.

# kotlinx.serialization: keep generated serializers for @Serializable route and DTO classes.
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class io.github.kibyte_crew.nook.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Strip debug/info logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Credential Manager finds its Google Play services provider by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

# LiteRT is called from its native library by name.
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
# LiteRT's Google Play model delivery, which is excluded: Nook fetches its own models.
-dontwarn com.google.android.play.core.**
