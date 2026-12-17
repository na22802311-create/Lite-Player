# Media3 / ExoPlayer membawa consumer rules sendiri.
-keep class com.liteplayer.app.playback.PlaybackService { *; }
-keepattributes *Annotation*, SourceFile, LineNumberTable
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
