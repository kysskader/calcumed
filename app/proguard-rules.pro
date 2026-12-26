-keep public class by.med.vncalculator.MainActivity { *; }
-keep class by.med.vncalculator.** { *; }
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
-keep class io.appmetrica.analytics.** { *; }
-dontwarn io.appmetrica.analytics.**
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-dontwarn com.googlecode.tesseract.android.**
-dontwarn com.googlecode.leptonica.android.**
-dontwarn com.google.mlkit.**