# ProGuard rules for KharchAI
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# SQLCipher (sqlcipher-android 4.5.x — actual package is net.zetetic)
-keep class net.zetetic.** { *; }
-dontwarn net.zetetic.**

# Kotlinx Serialization
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
-keep,includedescriptorclasses class *$$serializer { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-dontwarn kotlinx.serialization.**

# Room generated code
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.**

# OkHttp / Okio (used by update checker)
-dontwarn okhttp3.**
-dontwarn okio.**

# Kotlin metadata / reflection-lite needs
-keepclassmembers class * {
    @kotlin.Metadata <methods>;
}

# Kotlinx Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
