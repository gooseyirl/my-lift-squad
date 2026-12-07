# R8 rules for release builds (R8 full mode, code + resource shrinking).
# AndroidX (Room, Navigation, Compose), OkHttp, Gson 2.11+, Play Billing and
# Play services ship their own consumer rules, so only the app's own
# reflection-based code needs rules here.

# Keep line numbers so Play Console crash reports can be de-obfuscated with the
# uploaded mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson reads and writes these by reflection (backup/restore files and API
# models), so their fields must keep their names, and R8 full mode must keep
# generic signatures for List<...> fields.
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.gooseco.myliftsquad.data.** { *; }
-keep class com.gooseco.myliftsquad.ui.viewmodel.BackupData { *; }
-keep class com.gooseco.myliftsquad.ui.viewmodel.BackupSquad { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# ML Kit code scanner (share-code QR scanning). Its components are looked up
# by reflection; R8 in AGP 9 optimised one away, so GmsBarcodeScanning.getClient
# crashed with a NullPointerException on every launch of 2.6.0 (15).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_code_scanner.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
