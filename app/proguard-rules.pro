# Keep Android entry points and ViewModel constructor for R8
-keep class com.c10ck.app.MainActivity { *; }
-keep class com.c10ck.app.service.TimerForegroundService { *; }
-keep class com.c10ck.app.ui.NixieClockViewModel { <init>(...); }

# Google Filament & gltfio JNI / reflection keep rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.google.android.filament.** { *; }
-keep class com.google.android.filament.gltfio.** { *; }
-keep class com.google.android.filament.utils.** { *; }
