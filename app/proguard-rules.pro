# Media3 / ExoPlayer membawa consumer rules sendiri.
-keep class com.liteplayer.app.playback.PlaybackService { *; }
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class com.naman14.androidlame.** { *; }
-dontwarn io.github.anilbeesetti.nextlib.**
-keepattributes *Annotation*, SourceFile, LineNumberTable
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
