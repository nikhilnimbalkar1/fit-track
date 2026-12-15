-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class app.fittrack.**$$serializer { *; }
-keepclassmembers class app.fittrack.** {
    *** Companion;
}
-keepclasseswithmembers class app.fittrack.** {
    kotlinx.serialization.KSerializer serializer(...);
}
