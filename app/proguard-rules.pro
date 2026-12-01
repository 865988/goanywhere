# Baidu Map & Location SDK (internally uses OkHttp at runtime)
-keep class com.baidu.** { *; }
-keep class vi.com.** { *; }
-keep class com.baidu.vi.** { *; }
-dontwarn com.baidu.**
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.wei.goanywhere.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.wei.goanywhere.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.wei.goanywhere.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.wei.goanywhere.core.util.**$$serializer { *; }
-keepclassmembers class com.wei.goanywhere.core.util.** {
    *** Companion;
}
-keepclasseswithmembers class com.wei.goanywhere.core.util.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Jetpack DataStore Preferences (Protobuf Lite uses reflection on field names)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-keep class androidx.datastore.preferences.PreferencesProto$** { *; }