# DALVETER Release R8 / ProGuard Rules (v1.1.0)

# 1. Native llama.cpp JNI bridge (must preserve exact class & native method signatures)
-keep class ru.dikora.app.data.ai.LlamaCppRuntime {
    native <methods>;
    public <methods>;
}

# 2. Room Database, DAOs & Entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# 3. Mapsforge & AndroidSVG reflection/rendering classes
-keep class org.mapsforge.** { *; }
-keep class com.caverock.androidsvg.** { *; }
-dontwarn org.mapsforge.**

# 4. Kotlin Coroutines & Metadata
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keepattributes Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
