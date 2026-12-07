# BİRİZ R8 / ProGuard Koruma Kuralları
# Kullanılmayan ikonları, kütüphane sınıflarını ve kaynakları güvenle ayıklarken
# çalışma zamanı refleksiyon / JNI / Firebase / WebRTC / WorkManager çağrılarını korur.

-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Uygulama veri modelleri ve enum sabitleri (Firestore / JSON / durum serileştirme güvenliği)
-keep class com.example.data.model.** { *; }
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Android bileşenleri (Activity, Service, Receiver, Worker)
-keep class com.example.MainActivity { *; }
-keep class com.example.util.AppUpdateDownloadService { *; }
-keep class com.example.util.SmartBoardScreenCastService { *; }
-keep class com.example.util.BirizFirebaseMessagingService { *; }
-keep class com.example.util.AppUpdateInstallReceiver { *; }
-keep class * extends androidx.work.ListenableWorker { *; }

# WebRTC (Akıllı Tahta canlı ekran yansıtma JNI çağrıları)
-keep class org.webrtc.** { *; }
-keep class io.getstream.webrtc.** { *; }
-dontwarn org.webrtc.**
-dontwarn io.getstream.webrtc.**

# Firebase, Google Identity & Credential Manager
-keep class com.google.firebase.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }

# ML Kit OCR & CameraX
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# OkHttp & Kotlin Coroutines opsiyonel JVM referansları
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
