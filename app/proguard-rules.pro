# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.apkzero.core.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.apkzero.engine.detect.**$$serializer { *; }

# Keep apksig & dexlib2 reflection entrypoints
-keep class com.android.apksig.** { *; }
-keep class com.android.tools.smali.** { *; }
