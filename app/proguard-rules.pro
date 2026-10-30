# Keep kotlinx.serialization models of the versioned content pack.
-keepclassmembers class com.footballiq.kids.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.footballiq.kids.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.footballiq.kids.**$$serializer { *; }
