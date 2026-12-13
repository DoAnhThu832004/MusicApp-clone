package com.example.app.model.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSong(song: DownloadedSongEntity)

    @Query("SELECT * FROM downloaded_songs WHERE userId = :userId")
    fun getAllDownloadedSongs(userId: String): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE userId = :userId AND downloadedByUser = 1 ORDER BY downloadedAt DESC")
    fun getUserDownloadedSongs(userId: String): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE userId = :userId")
    suspend fun getDownloadedSongsOnce(userId: String): List<DownloadedSongEntity>

    @Query("SELECT * FROM downloaded_songs WHERE id = :songId AND userId = :userId")
    suspend fun getDownloadedSongById(songId: String, userId: String): DownloadedSongEntity?

    @Query("SELECT * FROM downloaded_songs WHERE id = :songId AND userId = :userId")
    fun observeDownloadedSong(songId: String, userId: String): Flow<DownloadedSongEntity?>

    @Query("DELETE FROM downloaded_songs WHERE id = :songId AND userId = :userId")
    suspend fun deleteSong(songId: String, userId: String)

    /** Còn tài khoản nào khác trên máy giữ bài này không (để quyết định có xóa file trong cache hay không). */
    @Query("SELECT COUNT(*) FROM downloaded_songs WHERE id = :songId")
    suspend fun countOwners(songId: String): Int

    /** Media3 báo trạng thái theo songId; mọi tài khoản trên máy dùng chung một bản file. */
    @Query("UPDATE downloaded_songs SET state = :state, bytes = CASE WHEN :bytes > 0 THEN :bytes ELSE bytes END WHERE id = :songId")
    suspend fun updateState(songId: String, state: String, bytes: Long)

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM downloaded_songs WHERE userId = :userId AND state = 'COMPLETED'")
    fun observeTotalBytes(userId: String): Flow<Long>
}
