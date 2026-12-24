package pt.mataventuras.app.ui.lesson

import android.os.SystemClock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.progress.LessonProgress

/**
 * Writes one lesson as it is played, with one session row for each skill. A row
 * starts at the first answer, so opening a lesson saves nothing, and it is
 * updated at every answer, so closing the app loses nothing.
 */
internal class LessonLedger(
    private val container: AppContainer,
    private val profile: ChildProfile,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val lock = Mutex()
    private val rows = LinkedHashMap<LearningModule, LearningSession>()
    private var mark = elapsed()

    /** Starts counting time from now, after a prize or a pause. */
    fun restart() {
        mark = elapsed()
    }

    /** Time since the last call, without the part a device was left alone. */
    fun lap(): Long {
        val next = elapsed()
        val spent = (next - mark).coerceIn(0, LONGEST_MS)
        mark = next
        return spent
    }

    /** Saves one answer. A right one also counts towards the next prize. */
    suspend fun answer(
        skill: LearningModule,
        right: Boolean,
        spentMs: Long,
    ) = lock.withLock {
        val row = rows[skill] ?: LearningSession(0, profile.id, skill, 0, 0, 0, now())
        val next =
            row.copy(
                hits = row.hits + if (right) 1 else 0,
                misses = row.misses + if (right) 0 else 1,
                durationMs = row.durationMs + spentMs,
            )
        rows[skill] =
            if (row.id == 0L) {
                next.copy(id = container.repository.saveSession(next))
            } else {
                next.also { container.repository.updateSession(it) }
            }
        val points = container.rewards.pointsForAttempt(right, profile.ageGroup)
        container.repository.addPoints(profile.id, points, finishedActivity = right)
        Unit
    }

    /** Unlocks what the lesson earned. A lesson without answers earns nothing. */
    suspend fun close() =
        lock.withLock {
            val current = container.repository.getProfile(profile.id)
            if (rows.isEmpty() || current == null) return@withLock
            val totals =
                LessonProgress.totals(
                    container.repository.sessionsFor(profile.id),
                    rows.values.sumOf { it.hits },
                    rows.values.sumOf { it.misses },
                )
            container.rewards
                .newBadges(container.repository.awards.badgeCodes(profile.id), totals)
                .forEach { container.repository.awards.unlockBadge(profile.id, it.name) }
            container.rewards
                .newAvatars(container.repository.awards.avatarIds(profile.id), current.points)
                .forEach { container.repository.awards.unlockAvatar(profile.id, it.name) }
        }

    private companion object {
        const val LONGEST_MS: Long = 2 * 60 * 1000L
    }
}
