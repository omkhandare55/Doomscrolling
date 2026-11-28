# Add project specific ProGuard rules here.
# Keep Room entities & DAOs intact in release builds
-keep class com.scrollstop.app.data.db.** { *; }
-dontwarn org.jetbrains.annotations.**
