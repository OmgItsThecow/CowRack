# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cowrack.model.**$$serializer { *; }
-keepclassmembers class com.cowrack.model.** {
    *** Companion;
}

# Keep JNI native methods (Oboe C++20 bridge & SIMD DSP kernels)
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.cowrack.dsp.NativeAudioBridge { *; }
