-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class app.fittrack.**$$serializer { *; }
-keepclassmembers class app.fittrack.** {
    *** Companion;
}
-keepclasseswithmembers class app.fittrack.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# The phone and Glance tell widgets apart by class name. Left alone, R8 made one class of the three widgets, and every
# one placed on the home screen turned into the exercise widget.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(...); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(...); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(...); }
