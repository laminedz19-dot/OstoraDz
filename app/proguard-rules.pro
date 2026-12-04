# --- OstoraDz release (R8) rules ---
# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Firestore maps documents to these classes by reflection (toObject / toObjects / set).
# Obfuscating or stripping their fields/constructors breaks reads and writes.
-keep class dz.ostoradz.app.data.** { *; }
-keepclassmembers class dz.ostoradz.app.data.** { <init>(...); }

# Kotlin metadata used by Firestore's Kotlin support.
-keep class kotlin.Metadata { *; }

-dontwarn org.slf4j.**
