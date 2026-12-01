# Baidu Map & Location SDK
-keep class com.baidu.** { *; }
-keep class vi.com.** { *; }
-keep class com.baidu.vi.** { *; }
-dontwarn com.baidu.**

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.zcshou.gogogo.data.remote.**$$serializer { *; }
-keepclassmembers class com.zcshou.gogogo.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.zcshou.gogogo.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.zcshou.gogogo.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.zcshou.gogogo.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.zcshou.gogogo.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}