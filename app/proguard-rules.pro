# Keep kotlinx.serialization metadata, serializers, and @Serializable models intact under R8
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    public static kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.auratv.launcher.model.**$$serializer { *; }
-keepclassmembers class com.auratv.launcher.model.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.auratv.launcher.data.**$$serializer { *; }
-keepclassmembers class com.auratv.launcher.data.** {
    *** Companion;
}
-keep enum com.auratv.launcher.model.** { *; }

# Keep Android entry points, services, and receivers
-keep public class com.auratv.launcher.AuraTvApplication
-keep public class com.auratv.launcher.MainActivity
-keep public class com.auratv.launcher.safety.HomeButtonAccessibilityService
-keep public class com.auratv.launcher.media.NowPlayingListenerService
-keep public class com.auratv.launcher.data.PackageChangeReceiver
-keep class com.auratv.launcher.ui.LauncherViewModel { *; }

# Keep standard Coroutines / AndroidX runtime internals safely
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
