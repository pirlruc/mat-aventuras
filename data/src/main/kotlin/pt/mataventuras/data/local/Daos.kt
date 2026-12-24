package pt.mataventuras.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room accessors for child profiles.
 */
@Dao
interface ProfileDao {
    /** Profiles ordered by points, then name. */
    @Query("SELECT * FROM profiles ORDER BY points DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    /** One profile by id. */
    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    /** Inserts a profile and returns the row id. */
    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    /**
     * Adds [delta] to a profile's points without a read-modify-write race.
     * The stored total never goes below zero.
     */
    @Query("UPDATE profiles SET points = MAX(0, points + :delta) WHERE id = :id")
    suspend fun addPoints(
        id: Long,
        delta: Int,
    )

    /** Counts one finished activity without rewriting the rest of the row. */
    @Query("UPDATE profiles SET activitiesCompleted = activitiesCompleted + 1 WHERE id = :id")
    suspend fun recordCompleted(id: Long)

    /** Stores the parent cadence without rewriting the finished-activity count. */
    @Query("UPDATE profiles SET prizeEvery = :every WHERE id = :id")
    suspend fun setPrizeEvery(
        id: Long,
        every: Int,
    )

    /** Stores the parent's prize length without rewriting the points. */
    @Query("UPDATE profiles SET prizeLimitSeconds = :seconds WHERE id = :id")
    suspend fun setPrizeLimit(
        id: Long,
        seconds: Int,
    )

    /** Stores the picture the child chose. */
    @Query("UPDATE profiles SET avatarId = :avatarId WHERE id = :id")
    suspend fun setAvatar(
        id: Long,
        avatarId: String,
    )

    /** Removes one profile row. */
    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}

/**
 * Room accessors for lesson sessions.
 */
@Dao
interface SessionDao {
    /** Sessions for one child, newest first. */
    @Query("SELECT * FROM sessions WHERE profileId = :profileId ORDER BY startedAtEpochMs DESC")
    fun observeFor(profileId: Long): Flow<List<SessionEntity>>

    /** Sessions for one child (one-shot). */
    @Query("SELECT * FROM sessions WHERE profileId = :profileId ORDER BY startedAtEpochMs DESC")
    suspend fun forProfile(profileId: Long): List<SessionEntity>

    /** Every session in the database. */
    @Query("SELECT * FROM sessions")
    suspend fun all(): List<SessionEntity>

    /** Inserts a session and returns the row id. */
    @Insert
    suspend fun insert(session: SessionEntity): Long

    /** Overwrites the row of a lesson that is still being played. */
    @Update
    suspend fun update(session: SessionEntity)

    /** Removes the sessions of one child. */
    @Query("DELETE FROM sessions WHERE profileId = :profileId")
    suspend fun deleteFor(profileId: Long)
}

/**
 * Room accessors for unlocked badges.
 */
@Dao
interface BadgeDao {
    /** Badges owned by one child. */
    @Query("SELECT * FROM badges WHERE profileId = :profileId")
    fun observeFor(profileId: Long): Flow<List<BadgeEntity>>

    /** Badge codes owned by one child. */
    @Query("SELECT code FROM badges WHERE profileId = :profileId")
    suspend fun codesFor(profileId: Long): List<String>

    /** Inserts a badge; duplicates are ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(badge: BadgeEntity): Long

    /** Removes the badges of one child. */
    @Query("DELETE FROM badges WHERE profileId = :profileId")
    suspend fun deleteFor(profileId: Long)
}

/**
 * Room accessors for unlocked avatars.
 */
@Dao
interface AvatarDao {
    /** Avatars owned by one child. */
    @Query("SELECT * FROM avatars WHERE profileId = :profileId")
    fun observeFor(profileId: Long): Flow<List<AvatarEntity>>

    /** Avatar ids owned by one child. */
    @Query("SELECT avatarId FROM avatars WHERE profileId = :profileId")
    suspend fun idsFor(profileId: Long): List<String>

    /** Inserts an avatar; duplicates are ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(avatar: AvatarEntity): Long

    /** Removes the avatars of one child. */
    @Query("DELETE FROM avatars WHERE profileId = :profileId")
    suspend fun deleteFor(profileId: Long)
}
