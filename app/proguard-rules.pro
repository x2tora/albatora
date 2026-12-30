-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep all kotlinx.serialization models, routes, serializers, and companions
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.albatora.app.model.** { *; }
-keep,includedescriptorclasses class com.albatora.app.ui.screens.ToraRoute { *; }
-keep,includedescriptorclasses class com.albatora.app.ui.screens.ToraRoute$** { *; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep ViewModel constructors and foreground service / receiver components
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class com.albatora.app.viewmodel.** { *; }
-keep class com.albatora.app.service.** { *; }
-keep class com.albatora.app.data.AlbaToraDatabaseHelper { *; }
-keep class com.albatora.app.data.AutoBackupWorker { <init>(...); }

# WorkManager & Room (R8 full mode strips reflective WorkDatabase_Impl / Initializer constructors)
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
