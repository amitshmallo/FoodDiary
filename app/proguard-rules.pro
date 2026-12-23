# Workers are created by reflection from their class name.
-keep class com.shmallo.fooddiary.notify.** extends androidx.work.ListenableWorker { *; }
# OkHttp optional platform classes
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
