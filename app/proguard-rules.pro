# ZXing and ML Kit ship their own consumer rules; keep ZXing writers/readers used reflectively-safe.
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
# Room entities
-keep class com.smartscan.pro.data.** { *; }
# Kotlin metadata used by enums valueOf()
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
