# Release minification is disabled in app/build.gradle.kts (optimization.enable = false).
# If you enable it, keep Firestore model classes so toObject() can use reflection:
-keep class com.autosync.autocarehub.data.model.** { *; }
