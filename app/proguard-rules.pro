-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep AndroidX ViewModel constructors used via reflection (by viewModels())
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>();
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keep class com.ps5tv.gamehub.ui.viewmodel.** { *; }

# Keep kotlinx.serialization models, enums, and generated serializers under R8
-keepclassmembers class com.ps5tv.gamehub.data.model.** { *; }
-keep,includedescriptorclasses class com.ps5tv.gamehub.data.model.**$$serializer { *; }
-keepclassmembers class com.ps5tv.gamehub.data.model.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class * extends java.lang.Enum {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Android manifest components & AccessibilityService
-keep class com.ps5tv.gamehub.PS5GameHubApp { *; }
-keep class com.ps5tv.gamehub.MainActivity { *; }
-keep class com.ps5tv.gamehub.service.TouchMapperAccessibilityService { *; }
-keep class com.ps5tv.gamehub.receiver.** { *; }

-dontwarn kotlinx.serialization.**
-dontwarn androidx.tv.**
