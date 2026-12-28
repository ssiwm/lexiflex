# Add project specific ProGuard rules here.
-keepattributes *Annotation*,Signature,EnclosingMethod,InnerClasses
-keepclassmembers class com.engapp.lexiflow.data.** { *; }
-keep class com.engapp.lexiflow.data.local.** { *; }
-keep class com.engapp.lexiflow.data.remote.** { *; }
-keep class com.engapp.lexiflow.domain.RoleplayMessage { *; }
-keep class com.engapp.lexiflow.domain.RoleplayScenario { *; }
-keep class com.engapp.lexiflow.domain.RoleplayTurnResult { *; }
-keep class com.engapp.lexiflow.commute.CommuteConfig { *; }
-keep class com.engapp.lexiflow.domain.SrsState { *; }
-keepclassmembers class com.engapp.lexiflow.domain.** {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
