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

# --- Room Database, Entities, Seed Catalog & Local Backup DTOs ---
# Covers:
#   - LexiFlowDatabase (+ KSP-generated LexiFlowDatabase_Impl), LexiFlowDao
#   - SeedFile, SeedTrack, SeedEntry, ExampleSentence
#   - VocabEntryEntity, SavedArticleEntity, RoleplayHistoryEntity, TrackEntity,
#     TrackWordCrossRef, WritingSubmissionEntity, StudyLogEntity
#   - TrackWithProgress, KnowledgeStats, UserProfile, AppSettings, AiProvider
#   - BackupPayload (v4 + legacy v1-v3), BackupSettingsSnapshot,
#     WordProgressSnapshot, TrackMembershipSnapshot
-keep class com.engapp.lexiflow.data.local.** { *; }
-keepclassmembers class com.engapp.lexiflow.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# --- Remote DTOs (AiResponseParser, AiService, FreeDictionaryClient) ---
# Covers: WritingEvaluation, AiWordEnrichment, DictionaryLookupResult
-keep class com.engapp.lexiflow.data.remote.** { *; }

# --- Domain Models Serialized via Gson or Restored via Enum.valueOf ---
-keep class com.engapp.lexiflow.domain.RoleplayMessage { *; }
-keep class com.engapp.lexiflow.domain.RoleplayScenario { *; }
-keep class com.engapp.lexiflow.domain.RoleplayTurnResult { *; }
-keep class com.engapp.lexiflow.domain.SrsState { *; }
-keep class com.engapp.lexiflow.commute.CommuteConfig { *; }
-keepclassmembers class com.engapp.lexiflow.domain.** {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep enum com.engapp.lexiflow.data.local.AiProvider { *; }
-keep enum com.engapp.lexiflow.domain.QuizMode { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Android Manifest Entry Points & WorkManager Reflective Constructors ---
-keep public class com.engapp.lexiflow.LexiFlowApp { *; }
-keep public class com.engapp.lexiflow.MainActivity { *; }
-keep public class com.engapp.lexiflow.QuickLookupActivity { *; }
-keep public class com.engapp.lexiflow.commute.AudioCommuteService { *; }
-keep public class com.engapp.lexiflow.widget.LexiFlowWidgetProvider { *; }
-keep public class com.engapp.lexiflow.widget.WidgetActionReceiver { *; }
-keep public class com.engapp.lexiflow.reminder.DailyReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
