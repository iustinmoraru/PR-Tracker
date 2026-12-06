# R8 rules for release builds (minification is enabled in app/build.gradle.kts).
# Firebase, Compose and AndroidX ship their own consumer rules; the app reads Firestore
# documents as maps (no reflection on model classes), so only these are needed.

# Credential Manager loads its Play Services implementation by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

# Keep line numbers in crash stack traces, but hide the original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
