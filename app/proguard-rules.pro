-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep kotlinx.serialization models, routes, serializers, and companions
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.albatora.app.ui.screens.ToraRoute { *; }
-keep,includedescriptorclasses class com.albatora.app.ui.screens.ToraRoute$** { *; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep reflective entry-point constructors only (no blanket wildcard keeps)
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class com.albatora.app.data.AutoBackupWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# WorkManager, Room & App Startup (R8 full mode reflective constructors)
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.startup.Initializer { <init>(); }

-dontwarn kotlinx.serialization.**

# Strip verbose/debug/info logs from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
