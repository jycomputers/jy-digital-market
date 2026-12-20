# Preserve Kotlin and Firebase / Gson / Moshi reflection contracts
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Keep @Keep annotated Firestore/Moshi models and their fields/constructors
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.model.** { *; }

# Keep BuildConfig accessed via reflection
-keepclassmembers class com.example.BuildConfig {
    public static final <fields>;
}

# Keep Firebase / Google Play Services / Credential Manager runtime contracts
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keepnames class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Retrofit / OkHttp / Moshi
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Strip verbose and debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
