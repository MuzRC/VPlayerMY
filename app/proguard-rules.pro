# VPlayerMY ProGuard / R8 Rules (Sedia untuk diaktifkan pada fasa akan datang)

# Kekalkan kelas JNI / Media3 / FFmpeg Extension
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class io.github.anilbeesetti.nextlib.** { *; }
-dontwarn io.github.anilbeesetti.nextlib.**
-keep class org.jellyfin.media3.** { *; }
-dontwarn org.jellyfin.media3.**

# Kekalkan Room & model data
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Kekalkan atribut sumber untuk diagnostik crash yang jelas
-keepattributes SourceFile,LineNumberTable
