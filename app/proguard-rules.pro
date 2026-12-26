-keep public class by.med.vncalculator.MainActivity { *; }
-keep class by.med.vncalculator.** { *; }
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
-keep class io.appmetrica.analytics.** { *; }
-dontwarn io.appmetrica.analytics.**
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**