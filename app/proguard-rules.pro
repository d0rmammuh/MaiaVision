# Keep ONNX Runtime JNI classes
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Keep DataStore preferences
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Keep WebView JavaScript bridge methods under R8 minification
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep v30.0 Rust JNI bridge signatures intact under R8
-keep class com.maiavision.chess.NativeRustCoreBridge { *; }
