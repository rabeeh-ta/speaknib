# called from the engine by name
-keep class dev.zameel.speaknib.Engine { *; }
-keep interface dev.zameel.speaknib.Engine$Io { *; }
-keepclassmembers class * implements dev.zameel.speaknib.Engine$Io { *; }
