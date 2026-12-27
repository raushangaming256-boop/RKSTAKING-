# Add project specific ProGuard rules here.
# Preserve line numbers for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin reflection & Metadata (required for Moshi KotlinJsonAdapterFactory)
-keep class kotlin.Metadata { *; }
-keepclassmembers class * {
    @kotlin.Metadata <fields>;
}

# OkKhata Data Entities, Backup Payloads & Gemini Models
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Moshi & Retrofit
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keep class com.squareup.moshi.** { *; }
-dontwarn okio.**
-dontwarn javax.annotation.**
