package pt.mataventuras.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pt.mataventuras.data.local.AvatarEntity
import pt.mataventuras.data.local.BadgeEntity
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.mapping.toDomain
import pt.mataventuras.domain.model.UnlockedAvatar
import pt.mataventuras.domain.model.UnlockedBadge

/** On-device badges and avatars of each child. */
class AwardRepository internal constructor(
    private val database: MatAventurasDatabase,
    private val now: () -> Long,
) {
    /** Live badges for one child. */
    fun observeBadges(profileId: Long): Flow<List<UnlockedBadge>> =
        database.badgeDao().observeFor(profileId).map { list -> list.map { it.toDomain() } }

    /** Live avatars for one child. */
    fun observeAvatars(profileId: Long): Flow<List<UnlockedAvatar>> =
        database.avatarDao().observeFor(profileId).map { list -> list.map { it.toDomain() } }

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
