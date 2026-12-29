package com.engapp.lexiflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LexiFlowDao {

    @Query("SELECT COUNT(*) FROM vocab_entries")
    suspend fun getEntryCount(): Int

    @Query("SELECT * FROM vocab_entries ORDER BY term COLLATE NOCASE ASC")
    fun observeAllEntries(): Flow<List<VocabEntryEntity>>

    @Query("SELECT * FROM vocab_entries ORDER BY term COLLATE NOCASE ASC")
    suspend fun getAllEntriesOnce(): List<VocabEntryEntity>

    @Query("SELECT * FROM vocab_entries WHERE id = :wordId LIMIT 1")
    fun observeEntryById(wordId: Long): Flow<VocabEntryEntity?>

    @Query("SELECT * FROM vocab_entries WHERE id = :wordId LIMIT 1")
    suspend fun getEntryById(wordId: Long): VocabEntryEntity?

    @Query("SELECT * FROM vocab_entries WHERE id IN (:ids)")
    suspend fun getEntriesByIds(ids: List<Long>): List<VocabEntryEntity>

    @Query("SELECT * FROM vocab_entries WHERE LOWER(term) = LOWER(:term) LIMIT 1")
    suspend fun getEntryByTerm(term: String): VocabEntryEntity?

    @Query(
        """
        SELECT * FROM vocab_entries
        WHERE knowledgeState = 'TO_LEARN' AND srsNextReviewAt <= :nowMillis
        ORDER BY srsNextReviewAt ASC
        """
    )
    fun observeDueEntries(nowMillis: Long): Flow<List<VocabEntryEntity>>

    @Query(
        """
        SELECT * FROM vocab_entries
        WHERE knowledgeState = 'TO_LEARN'
        ORDER BY srsNextReviewAt ASC
        """
    )
    fun observeToLearnEntries(): Flow<List<VocabEntryEntity>>

    @Query(
        """
        SELECT * FROM vocab_entries
        WHERE knowledgeState = 'UNSEEN'
        ORDER BY cefrLevel ASC, id ASC
        """
    )
    fun observeUnseenEntries(): Flow<List<VocabEntryEntity>>

    @Query(
        """
        SELECT * FROM vocab_entries
        WHERE entryType IN ('IDIOM', 'PHRASAL_VERB')
        ORDER BY term COLLATE NOCASE ASC
        """
    )
    fun observeIdiomsAndPhrasals(): Flow<List<VocabEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntryIgnore(entry: VocabEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntriesIgnore(entries: List<VocabEntryEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: VocabEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<VocabEntryEntity>)

    @Update
    suspend fun updateEntry(entry: VocabEntryEntity)

    @Update
    suspend fun updateEntries(entries: List<VocabEntryEntity>)

    @Query("UPDATE vocab_entries SET audioUkUrl = :url WHERE id = :wordId")
    suspend fun updateAudioUkUrl(wordId: Long, url: String)

    @Query("UPDATE vocab_entries SET customImagePath = :path WHERE id = :wordId")
    suspend fun updateCustomImagePath(wordId: Long, path: String)

    @Query("UPDATE vocab_entries SET isFavorite = :favorite WHERE id = :wordId")
    suspend fun updateFavorite(wordId: Long, favorite: Boolean)

    @Query("UPDATE vocab_entries SET userNote = :note WHERE id = :wordId")
    suspend fun updateUserNote(wordId: Long, note: String)

    @Query("DELETE FROM vocab_entries WHERE id = :wordId")
    suspend fun deleteEntry(wordId: Long)

    // --- Tracks ---
    @Query("SELECT * FROM tracks ORDER BY isBuiltIn DESC, createdAt ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY isBuiltIn DESC, createdAt ASC")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :trackId LIMIT 1")
    fun observeTrackById(trackId: String): Flow<TrackEntity?>

    @Query("SELECT * FROM track_word_cross_ref")
    fun observeAllCrossRefs(): Flow<List<TrackWordCrossRef>>

    @Query("SELECT * FROM track_word_cross_ref")
    suspend fun getAllCrossRefsOnce(): List<TrackWordCrossRef>

    @Query(
        """
        SELECT v.* FROM vocab_entries v
        INNER JOIN track_word_cross_ref c ON v.id = c.wordId
        WHERE c.trackId = :trackId
        ORDER BY v.term COLLATE NOCASE ASC
        """
    )
    fun observeEntriesForTrack(trackId: String): Flow<List<VocabEntryEntity>>

    @Query("SELECT trackId FROM track_word_cross_ref WHERE wordId = :wordId")
    fun observeTrackIdsForWord(wordId: Long): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("DELETE FROM tracks WHERE id = :trackId AND isBuiltIn = 0")
    suspend fun deleteCustomTrack(trackId: String)

    @Query("DELETE FROM track_word_cross_ref WHERE trackId IN (SELECT id FROM tracks WHERE id = :trackId AND isBuiltIn = 0)")
    suspend fun deleteCrossRefsForCustomTrack(trackId: String)

    @Query("DELETE FROM track_word_cross_ref WHERE trackId = :trackId")
    suspend fun deleteCrossRefsForTrack(trackId: String)

    @Query("DELETE FROM track_word_cross_ref WHERE wordId = :wordId")
    suspend fun deleteCrossRefsForWord(wordId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(crossRef: TrackWordCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRefs(crossRefs: List<TrackWordCrossRef>)

    @Query("DELETE FROM track_word_cross_ref WHERE trackId = :trackId AND wordId = :wordId")
    suspend fun deleteCrossRef(trackId: String, wordId: Long)

    // --- Writing submissions ---
    @Query("SELECT * FROM writing_submissions ORDER BY createdAt DESC")
    fun observeWritingSubmissions(): Flow<List<WritingSubmissionEntity>>

    @Query("SELECT * FROM writing_submissions ORDER BY createdAt DESC")
    suspend fun getAllWritingSubmissionsOnce(): List<WritingSubmissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWritingSubmission(submission: WritingSubmissionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWritingSubmissions(submissions: List<WritingSubmissionEntity>)

    @Query("DELETE FROM writing_submissions WHERE id = :id")
    suspend fun deleteWritingSubmission(id: Long)

    // --- Study logs ---
    @Query("SELECT * FROM study_logs ORDER BY epochDay DESC")
    fun observeStudyLogs(): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs ORDER BY epochDay DESC")
    suspend fun getAllStudyLogsOnce(): List<StudyLogEntity>

    @Query("SELECT * FROM study_logs WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getStudyLog(epochDay: Long): StudyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyLog(log: StudyLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyLogs(logs: List<StudyLogEntity>)

    // --- Saved Articles (Reading Library) ---
    @Query("SELECT * FROM saved_articles ORDER BY isRead ASC, createdAt DESC")
    fun observeSavedArticles(): Flow<List<SavedArticleEntity>>

    @Query("SELECT * FROM saved_articles ORDER BY createdAt DESC")
    suspend fun getAllSavedArticlesOnce(): List<SavedArticleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedArticle(article: SavedArticleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedArticles(articles: List<SavedArticleEntity>)

    @Query("UPDATE saved_articles SET isRead = :isRead WHERE id = :id")
    suspend fun updateArticleRead(id: Long, isRead: Boolean)

    @Query("DELETE FROM saved_articles WHERE id = :id")
    suspend fun deleteSavedArticle(id: Long)

    // --- Roleplay History ---
    @Query("SELECT * FROM roleplay_history ORDER BY createdAt DESC")
    fun observeRoleplayHistory(): Flow<List<RoleplayHistoryEntity>>

    @Query("SELECT * FROM roleplay_history ORDER BY createdAt DESC")
    suspend fun getAllRoleplayHistoryOnce(): List<RoleplayHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoleplayHistory(item: RoleplayHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoleplayHistory(items: List<RoleplayHistoryEntity>)

    @Query("DELETE FROM roleplay_history WHERE id = :id")
    suspend fun deleteRoleplayHistory(id: Long)
}
