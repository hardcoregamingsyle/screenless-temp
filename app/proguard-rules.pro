-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }

-keep,includedescriptorclasses class com.screenless.app.**$$serializer { *; }
-keepclassmembers class com.screenless.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.screenless.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
