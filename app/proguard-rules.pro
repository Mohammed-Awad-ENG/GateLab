# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the Android SDK proguard-android-optimize.txt file.

-dontwarn java.lang.invoke.StringConcatFactory
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep GateLab circuit models and serialization classes
-keep class com.gatelab.core.circuit.** { *; }
