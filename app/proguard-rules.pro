# Keep source file names and line numbers for readable Bugly crash stack traces
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep WebView @JavascriptInterface methods (AndroidImageBridge)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Tencent Bugly SDK
-dontwarn com.tencent.bugly.**
-keep public class com.tencent.bugly.** { *; }

# Sherpa-ONNX JNI classes & native config models (passed across JNI boundary)
-dontwarn com.k2fsa.sherpa.onnx.**
-keep class com.k2fsa.sherpa.onnx.** { *; }

# kotlinx.serialization models & generated serializers
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep,includedescriptorclasses class com.logamee.app.data.model.** { *; }
-keep,includedescriptorclasses class com.logamee.app.data.local.** { *; }
-keep,includedescriptorclasses class com.logamee.app.data.repository.** { *; }
-keep,includedescriptorclasses class com.logamee.app.data.update.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers class * {
    static final ** Companion;
}

# Retrofit / OkHttp / Commons Compress optional dependencies
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.apache.commons.compress.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
