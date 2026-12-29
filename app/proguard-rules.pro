-keepattributes *Annotation*
-keepclassmembers class com.ps5tv.gamehub.data.model.** { *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ps5tv.gamehub.data.model.**$$serializer { *; }
-keep class com.ps5tv.gamehub.service.TouchMapperAccessibilityService { *; }
-keep class com.ps5tv.gamehub.receiver.** { *; }
-dontwarn kotlinx.serialization.**
