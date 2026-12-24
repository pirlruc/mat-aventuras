package pt.mataventuras.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pt.mataventuras.data.local.AvatarEntity
import pt.mataventuras.data.local.BadgeEntity
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.mapping.toDomain
import pt.mataventuras.data.mapping.toEntity
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildName
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.model.UnlockedAvatar
import pt.mataventuras.domain.model.UnlockedBadge
import pt.mataventuras.domain.progress.AvatarCode

/**
 * On-device profile, session, badge, and avatar store.
 */
class LocalRepository(
    private val database: MatAventurasDatabase,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    /** Live list of profiles, strongest first. */
    fun observeProfiles(): Flow<List<ChildProfile>> =
        database.profileDao().observeAll().map { list -> list.map { it.toDomain() } }

    /** Live sessions for one child. */
    fun observeSessions(profileId: Long): Flow<List<LearningSession>> =
        database.sessionDao().observeFor(profileId).map { list -> list.map { it.toDomain() } }

    /** Live badges for one child. */
    fun observeBadges(profileId: Long): Flow<List<UnlockedBadge>> =
        database.badgeDao().observeFor(profileId).map { list -> list.map { it.toDomain() } }

    /** Live avatars for one child. */
    fun observeAvatars(profileId: Long): Flow<List<UnlockedAvatar>> =
        database.avatarDao().observeFor(profileId).map { list -> list.map { it.toDomain() } }

    /** Creates a profile and grants the starter avatar. */
    suspend fun createProfile(
        name: String,
        ageGroup: AgeBand,
        mascot: Mascot,
    ): Long {
        val nowMs = now()
        val id =
            database.profileDao().insert(
                ChildProfile(
                    id = 0,
                    name = ChildName.sanitize(name),
                    ageGroup = ageGroup,
                    favouriteMascot = mascot,
                    avatarId = AvatarCode.STARTER.name,
                    points = 0,
                    createdAtEpochMs = nowMs,
                ).toEntity().copy(id = 0),
            )
        database.avatarDao().insert(
            AvatarEntity(
                profileId = id,
                avatarId = AvatarCode.STARTER.name,
                unlockedAtEpochMs = nowMs,
            ),
        )
        return id
    }

    /** Sets how long a prize lasts. The rest of the profile is not touched. */
    suspend fun setPrizeLimit(
        id: Long,
        seconds: Int,
    ) = database.profileDao().setPrizeLimit(id, seconds)

    /** Sets how many questions lead to a prize. The rest of the profile is not touched. */
    suspend fun setPrizeEvery(
        id: Long,
        every: Int,
    ) = database.profileDao().setPrizeEvery(id, every)

    /** Sets the picture of the child. */
    suspend fun setAvatar(
        id: Long,
        avatarId: String,
    ) = database.profileDao().setAvatar(id, avatarId)

    /** Erases a child with every session, badge, and avatar, or nothing at all. */
    suspend fun deleteProfile(id: Long) {
        database.withTransaction {
            database.sessionDao().deleteFor(id)
            database.badgeDao().deleteFor(id)
            database.avatarDao().deleteFor(id)
            database.profileDao().delete(id)
        }
    }

    /**
     * Applies [delta] in SQL so concurrent lesson taps and reward bonuses cannot
     * clobber each other. [finishedActivity] counts one completed activity and never
     * resets that total. Returns the stored profile, or null when [id] is unknown.
     */
    suspend fun addPoints(
        id: Long,
        delta: Int,
        finishedActivity: Boolean = false,
    ): ChildProfile? {
        val dao = database.profileDao()
        if (dao.get(id) == null) return null
        if (delta != 0) dao.addPoints(id, delta)
        if (finishedActivity) dao.recordCompleted(id)
        return dao.get(id)?.toDomain()
    }

    /** Loads one profile, or null. */
    suspend fun getProfile(id: Long): ChildProfile? = database.profileDao().get(id)?.toDomain()

    /** Every stored session. */
    suspend fun allSessions(): List<LearningSession> = database.sessionDao().all().map { it.toDomain() }

    /** Sessions for one child, newest first. */
    suspend fun sessionsFor(profileId: Long): List<LearningSession> =
        database.sessionDao().forProfile(profileId).map { it.toDomain() }

    /** Inserts a session and returns its row id. */
    suspend fun saveSession(session: LearningSession): Long =
        database.sessionDao().insert(session.toEntity().copy(id = 0))

    /** Overwrites a session saved earlier in the same lesson. */
    suspend fun updateSession(session: LearningSession) = database.sessionDao().update(session.toEntity())

    /** Unlocks a badge; duplicates are ignored. */
    suspend fun unlockBadge(
        profileId: Long,
        code: String,
    ) {
        database.badgeDao().insert(
            BadgeEntity(
                profileId = profileId,
                code = code,
                unlockedAtEpochMs = now(),
            ),
        )
    }

    /** Unlocks an avatar; duplicates are ignored. */
    suspend fun unlockAvatar(
        profileId: Long,
        avatarId: String,
    ) {
        database.avatarDao().insert(
            AvatarEntity(
                profileId = profileId,
                avatarId = avatarId,
                unlockedAtEpochMs = now(),
            ),
        )
    }

    /** Badge codes already owned by [profileId]. */
    suspend fun badgeCodes(profileId: Long): Set<String> = database.badgeDao().codesFor(profileId).toSet()

    /** Avatar ids already owned by [profileId]. */
    suspend fun avatarIds(profileId: Long): Set<String> = database.avatarDao().idsFor(profileId).toSet()
}
