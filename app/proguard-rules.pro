# Rules R8 untuk build release LinkTok.
#
# Tujuan: menyusutkan kode tak terpakai dan menyamarkan nama class/method
# aplikasi, tanpa merusak komponen yang dipanggil lewat manifest, WebView,
# atau JNI.

# Simpan nomor baris/file untuk stack trace crash yang masih bisa dibaca.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Bridge JS -> native pada WebView (LinkTokTts.speak / cancel).
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Interface JS bridge di WebView juga dipanggil berdasarkan nama objek.
-keep class com.ferdifir.linktok.SceneWebViewActivity$TtsBridge {
    public *;
}

# Library internal memanggil balik Listener dari thread native lewat JNI.
-keep class com.ferdifir.linktokbridge.** { *; }
-keep class go.** { *; }

# Jangan buang anotasi yang dibutuhkan library (AppCompat/Material/WebView).
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Workaround umum R8 untuk library yang memakai reflective enum/valueOf.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
