# Default ProGuard rules.
# Room ships its own consumer ProGuard rules in room-runtime.
# OSMDroid instantiates IArchiveFile implementations reflectively in ArchiveFileFactory.
# MapView XML inflation is kept automatically by AAPT2 rules.
-keep class * implements org.osmdroid.tileprovider.modules.IArchiveFile { <init>(); }
-dontwarn org.osmdroid.**

# General security: Remove logging code in release builds
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
}

# Preserve line numbers for stack traces in crash reports (if any added later)
-keepattributes SourceFile,LineNumberTable
