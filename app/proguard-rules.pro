# Release R8 / ProGuard rules for Meneger 2.0

# Preserve line numbers for Play Console / crash deobfuscation while hiding local file paths
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Strip verbose and debug logs in Release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Room Database & Entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Application & Entry Activity
-keep class com.example.MenegerApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.data.model.** { *; }

# Firebase Auth, Firestore & Google Credential Manager
-keep class com.google.firebase.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn com.google.firebase.**
-dontwarn io.grpc.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
