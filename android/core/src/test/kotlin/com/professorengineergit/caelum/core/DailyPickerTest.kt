package com.professorengineergit.caelum.core

import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DailyPickerTest {

    private class FakeSource(override val id: String, count: Int, private val fails: Boolean = false) : ImageSource {
        override val name = id
        override val subtitle = ""
        override val accent = 0L
        val images = (0 until count).map { image("$id-$it", id) }
        override suspend fun fetchRecent(limit: Int): List<CosmicImage> {
            if (fails) throw SourceException("offline")
            return images.take(limit)
        }
    }

    private val day = LocalDate.of(2026, 12, 5)
    private val apod = FakeSource(DailyPicker.APOD, 25)
    private val hubble = FakeSource("hubble", 20)
    private val webb = FakeSource("webb", 20)

    @Test
    fun apodAloneIsTheNewestApod() = runBlocking {
        val pick = DailyPicker.daily(listOf(apod), emptyList(), day)!!
        assertEquals("apod-0", pick.image.id)
        assertEquals("apod-0", pick.key)
    }

    @Test
    fun mixIsTheSameAllDayAndKeyedByDayAndSelection() = runBlocking {
        val a = DailyPicker.daily(listOf(apod, hubble, webb), emptyList(), day)!!
        val b = DailyPicker.daily(listOf(apod, hubble, webb), emptyList(), day)!!
        assertEquals(a, b)
        assertEquals("2026-12-05|apod,hubble,webb", a.key)
        val other = DailyPicker.daily(listOf(apod, hubble), emptyList(), day)!!
        assertNotEquals(a.key, other.key)
    }

    @Test
    fun mixedApodIsOnlyTodaysPicture() = runBlocking {
        repeat(60) { offset ->
            val pick = DailyPicker.daily(listOf(apod, hubble), emptyList(), day.plusDays(offset.toLong()))!!
            if (pick.image.sourceId == DailyPicker.APOD) assertEquals("apod-0", pick.image.id)
        }
    }

    @Test
    fun recentPicturesAreLeftOut() = runBlocking {
        val recent = hubble.images.dropLast(1).map { it.id }
        val pick = DailyPicker.daily(listOf(hubble), recent, day)!!
        assertEquals(hubble.images.last().id, pick.image.id)
    }

    @Test
    fun aFailingSourceIsPassedOver() = runBlocking {
        val pick = DailyPicker.daily(listOf(FakeSource("down", 5, fails = true), hubble), emptyList(), day)!!
        assertEquals("hubble", pick.image.sourceId)
        assertFailsWith<SourceException> {
            DailyPicker.daily(listOf(FakeSource("a", 5, fails = true), FakeSource("b", 5, fails = true)), emptyList(), day)
        }
        Unit
    }

    @Test
    fun skipNeverReturnsTheCurrentPicture() = runBlocking {
        val tiny = FakeSource("tiny", 2)
        repeat(20) { seed ->
            val image = DailyPicker.skip(listOf(tiny), current = "tiny-0", recent = listOf("tiny-0", "tiny-1"), random = Random(seed))
            assertEquals("tiny-1", image?.id)
        }
    }

    @Test
    fun skipPoolLeavesOutApodAndFallsBackToGalleries() {
        val gallery = GallerySource(GallerySource.Gallery("deep", "Deep", "", "#ffffff", listOf(asset())))
        val all = listOf(apod, hubble, gallery)
        assertEquals(listOf("hubble"), DailyPicker.skipPool(all, setOf("apod", "hubble")).map { it.id })
        assertEquals(listOf("deep"), DailyPicker.skipPool(all, setOf("apod")).map { it.id })
        assertTrue(DailyPicker.skipPool(all, setOf("apod")).none { it.id == DailyPicker.APOD })
    }

    private fun asset() = GallerySource.Asset(identifier = "x", title = "X", credit = "", imageURL = "https://example.com/x.jpg")
}

private fun image(id: String, sourceId: String) = CosmicImage(
    id = id,
    title = id,
    credit = "",
    explanation = null,
    date = null,
    sourceId = sourceId,
    pageUrl = null,
    imageUrl = "https://example.com/$id.jpg",
    thumbUrl = null,
    isVideo = false,
    resolution = Resolution.HD,
)
