# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in C:\tools\adt-bundle-windows-x86_64-20131030\sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# We use Reflection on the builder to avoid creating too many objects
 -keep class net.objecthunter.exp4j.ExpressionBuilder**
 -keepclassmembers class net.objecthunter.exp4j.ExpressionBuilder** {
    *;
 }
# Option screens
 -keep class net.kdt.pojavlaunch.prefs.screens** {*;}



# Código do launcher: o nativo (JNI) e o Gson acham classes, métodos e campos pelo nome,
# então o código do próprio app fica inteiro. O R8 só corta o que sobra das bibliotecas.
-keep class net.kdt.** { *; }
-keep class com.kdt.** { *; }
-keep class org.lwjgl.** { *; }
-keep class com.oracle.dalvik.** { *; }
-keep class dalvik.annotation.optimization.** { *; }
-keep class com.ipaulpro.afilechooser.** { *; }
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod
-dontoptimize
-dontwarn **
