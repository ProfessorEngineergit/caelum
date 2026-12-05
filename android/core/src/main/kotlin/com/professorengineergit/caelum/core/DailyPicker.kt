package com.professorengineergit.caelum.core

import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import kotlin.random.Random

/**
 * Decides what the daily wallpaper is, from one or several collections.
 *
 *  - APOD alone: the newest APOD, as soon as NASA publishes it.
 *  - Anything else: one picture a day, drawn from the chosen collections — the
 *    collection first, then a picture of it (APOD joins in with today's picture).
 *    The draw is seeded by the date, so every run on the same day agrees, and
 *    pictures shown recently are left out so nothing comes back too soon.
 *
 * Each pick has a [Pick.key]: the job only sets a wallpaper when the key changes, so
 * its runs every few hours never undo a picture the user skipped to.
 */
object DailyPicker {
    const val APOD = "apod"

    /** How many pictures of a collection are in the draw (APOD's API caps it lower). */
    private const val POOL = 50

    data class Pick(val key: String, val image: CosmicImage)

    fun isApodOnly(selection: Set<String>): Boolean = selection == setOf(APOD)

    /** Today's picture of [selected] (sources in [selection], in any order). */
    suspend fun daily(selected: List<ImageSource>, recent: Collection<String>, date: LocalDate): Pick? {
        if (selected.isEmpty()) return null
        val ids = selected.map { it.id }.toSet()
        if (isApodOnly(ids)) {
            val newest = selected.single().fetchRecent(4).firstOrNull { !it.isVideo } ?: return null
            return Pick(newest.id, newest)
        }
        val random = Random(seed(date, ids))
        val image = draw(selected.shuffled(random), recent.toSet(), current = null, random, apodNewestOnly = true) ?: return null
        return Pick(dayKey(date, ids), image)
    }

    /**
     * A random picture to replace the current one with, from the [pool] the
     * user picked ([skipPool]); never [current], and not a recent one if avoidable.
     */
    suspend fun skip(pool: List<ImageSource>, current: String?, recent: Collection<String>, random: Random = Random.Default): CosmicImage? =
        draw(pool.shuffled(random), recent.toSet() + listOfNotNull(current), current, random, apodNewestOnly = false)

    /** The daily collections without APOD — or, if that leaves nothing, every curated gallery. */
    fun skipPool(all: List<ImageSource>, selection: Set<String>): List<ImageSource> =
        all.filter { it.id in selection && it.id != APOD }
            .ifEmpty { all.filterIsInstance<GallerySource>() }
            .ifEmpty { all.filter { it.id != APOD } }

    fun dayKey(date: LocalDate, ids: Set<String>): String = "$date|" + ids.sorted().joinToString(",")

    private fun seed(date: LocalDate, ids: Set<String>): Long =
        date.toEpochDay() * 1_000_003L + ids.sorted().joinToString(",").hashCode()

    /**
     * Tries the sources in [order] until one has a fitting picture. A source that
     * fails to load is passed over; only when all fail is the last error thrown, so
     * the job retries later. When every picture was shown recently, the history is
     * ignored rather than giving up.
     */
    private suspend fun draw(
        order: List<ImageSource>,
        exclude: Set<String>,
        current: String?,
        random: Random,
        apodNewestOnly: Boolean,
    ): CosmicImage? {
        val loaded = mutableListOf<List<CosmicImage>>()
        var failure: Exception? = null
        for (source in order) {
            val images = try {
                source.fetchRecent(POOL).filter { !it.isVideo }.let { list ->
                    if (apodNewestOnly && source.id == APOD) list.take(1) else list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                continue
            }
            loaded += images
            val fresh = images.filter { it.id !in exclude }
            if (fresh.isNotEmpty()) return fresh.random(random)
        }
        // Everything was shown recently: allow a repeat, but still not the current picture.
        loaded.flatten().filter { it.id != current }.takeIf { it.isNotEmpty() }?.let { return it.random(random) }
        failure?.let { throw it }
        return null
    }
}
