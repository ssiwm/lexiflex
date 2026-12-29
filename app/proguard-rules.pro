# LexiFlow C1-C2 ProGuard / R8 Full Mode Rules

# Preserve generic signatures, annotations, and inner/enclosing class metadata
# required by Gson reflection, TypeToken, and Kotlin metadata in R8 full mode.
-keepattributes *Annotation*,Signature,EnclosingMethod,InnerClasses
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# --- Gson & TypeToken (used in SeedImporter, VocabEntities, SettingsStore, BackupCodec, RoleplayEngine) ---
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken { *; }
-keep class com.google.gson.stream.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# --- Seed JSON Catalog & Gson-Serialized DTOs ---
-keep class com.engapp.lexiflow.data.local.SeedFile { *; }
-keep class com.engapp.lexiflow.data.local.SeedTrack { *; }
-keep class com.engapp.lexiflow.data.local.SeedEntry { *; }
-keep class com.engapp.lexiflow.data.local.ExampleSentence { *; }

# --- Room Database & Entities ---
-keep class com.engapp.lexiflow.data.local.VocabEntryEntity { *; }
-keep class com.engapp.lexiflow.data.local.TrackEntity { *; }
-keep class com.engapp.lexiflow.data.local.TrackWordCrossRef { *; }
-keep class com.engapp.lexiflow.data.local.WritingSubmissionEntity { *; }
-keep class com.engapp.lexiflow.data.local.StudyLogEntity { *; }
-keep class com.engapp.lexiflow.data.local.SavedArticleEntity { *; }
-keep class com.engapp.lexiflow.data.local.RoleplayHistoryEntity { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# --- Backup & Profile DTOs (Gson) ---
-keep class com.engapp.lexiflow.data.local.UserProfile { *; }
-keep class com.engapp.lexiflow.data.local.BackupPayload { *; }
-keep class com.engapp.lexiflow.data.local.BackupSettingsSnapshot { *; }
-keep class com.engapp.lexiflow.data.local.WordProgressSnapshot { *; }
-keep class com.engapp.lexiflow.data.local.TrackMembershipSnapshot { *; }

# --- Domain Models Serialized via Gson or Restored via Enum.valueOf ---
-keep class com.engapp.lexiflow.domain.RoleplayMessage { *; }
-keep enum com.engapp.lexiflow.data.local.AiProvider { *; }
-keep enum com.engapp.lexiflow.domain.QuizMode { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- WorkManager Reflective Constructors ---
# (AGP/AAPT2 automatically retains manifest entry point classes and default constructors.)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
