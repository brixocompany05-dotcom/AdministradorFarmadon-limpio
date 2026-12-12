# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Preservar líneas y nombres de archivo para stacktraces legibles en Crashlytics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Reglas R8 / ProGuard para Farmadon
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Clases o miembros protegidos explícitamente contra ofuscación
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Modelos y contratos serializados con Firestore / Moshi / Gson
-keep class com.app.administradorfarmadon.**.modelo.** { *; }
-keep class com.app.administradorfarmadon.facturacion.**.datos.** { *; }
-keep class com.app.administradorfarmadon.configuracion.**.datos.** { *; }
-keep class com.app.administradorfarmadon.soporte.**.datos.** { *; }
-keep class com.app.administradorfarmadon.compras.**.datos.** { *; }
-keep class com.app.administradorfarmadon.analitica_reportes.**.datos.** { *; }
-keep class com.app.administradorfarmadon.autenticacion.**.datos.** { *; }

# Workers de WorkManager instanciados por reflexión
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Moshi / Retrofit / OkHttp / Coroutines
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keepclassmembers class * {
    @com.squareup.moshi.JsonClass <fields>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.osmdroid.**
-dontwarn com.airbnb.lottie.**
