# Names stay readable, so that a crash report can be understood.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# These are only ever created by their name, which the shrinker doesn't see. Without them the widgets load forever.
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
