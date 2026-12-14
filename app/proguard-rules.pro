# R8 Shrinking and Optimization Rules for PDFile

-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**

-keep class com.smartpdf.reader.** { *; }
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
