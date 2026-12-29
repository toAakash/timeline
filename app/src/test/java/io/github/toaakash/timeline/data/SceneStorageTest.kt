package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardWeather
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.PresetBackground
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineBackground
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Homes, backgrounds and card weather in storage and in bundles (F44–F53, F58, F68–F72). */
class SceneStorageTest {
    private val dao = FakeTimelineDao()
    private val repository = TimelineRepository(dao, { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { 42L })
    private val dusk = TimelineBackground.Preset(PresetBackground.Photo1)
    private val own = TimelineBackground.Custom("own.jpg")

    private fun day(text: String) = LocalDate.parse(text)
    private fun range(start: String, end: String, background: TimelineBackground, id: Long = 0) =
        BackgroundRange(id, "t", day(start), day(end), background)

    private suspend fun addTimeline(id: String = "t", background: TimelineBackground = TimelineBackground.Default) =
        dao.upsertTimeline(Timeline(id, id, day("1996-07-14"), background = background).toEntity())

    @Test
    fun `scene data survives the trip through its entities`() {
        val timeline = Timeline("t", "Life", day("1996-07-14"), 3, BackgroundMode.ByDates, own)
        assertEquals(timeline, timeline.toEntity().toDomain())
        val home = Home(4, "t", "DE", day("2019-10-04"))
        assertEquals(home, home.toEntity().toDomain())
        val range = range("2019-10-04", "2023-03-13", dusk, id = 9).copy(rank = 5)
        assertEquals(range, range.toEntity().toDomain())
        val photo = BackgroundPhoto("own.jpg", 1L, PhotoTint(true, -1, -2))
        assertEquals(photo, photo.toEntity().toDomain())
        val card = Card(1, "t", "Snow", DatePoint(day("2019-12-14"), DatePrecision.Day), weather = CardWeather.Snow)
        assertEquals(card, card.toEntity().toDomain())
    }

    @Test
    fun `saving a range again moves it to the front`() = runBlocking {
        addTimeline()
        repository.saveBackgroundRange(range("2020-01-01", "2020-12-31", dusk))
        repository.saveBackgroundRange(range("2020-06-01", "2021-12-31", own))
        val first = repository.backgroundRanges("t").first().single { it.background == dusk }
        repository.saveBackgroundRange(first)
        assertEquals(dusk, repository.backgroundRanges("t").first().maxBy { it.rank }.background)
        assertEquals(2, repository.backgroundRanges("t").first().size)
    }

    @Test
    fun `a range that ends before it starts is not saved`() = runBlocking {
        addTimeline()
        repository.saveBackgroundRange(range("2020-01-02", "2020-01-01", dusk))
        assertTrue(repository.backgroundRanges("t").first().isEmpty())
    }

    @Test
    fun `the old app-wide background moves to timelines that have none`() = runBlocking {
        addTimeline("a")
        addTimeline("b", background = dusk)
        repository.adoptAppBackground(own)
        assertEquals(mapOf("a" to own, "b" to dusk), repository.timelines.first().associate { it.id to it.background })
        assertTrue(repository.timelines.first().all { it.backgroundMode == BackgroundMode.OnePhoto })
    }

    @Test
    fun `removing a photo sends everything that used it back to the default`() = runBlocking {
        addTimeline(background = own)
        repository.addBackgroundPhoto("own.jpg", PhotoTint(false, 1, 2))
        repository.saveBackgroundRange(range("2020-01-01", "2020-12-31", own))
        repository.saveBackgroundRange(range("2021-01-01", "2021-12-31", dusk))
        repository.removeBackgroundPhoto("own.jpg")
        assertEquals(TimelineBackground.Default, repository.timelines.first().single().background)
        assertEquals(
            listOf(TimelineBackground.Default, dusk),
            repository.backgroundRanges("t").first().sortedBy { it.start }.map { it.background },
        )
        assertTrue(repository.backgroundPhotos.first().isEmpty())
    }

    @Test
    fun `weather is dropped when a card moves off a single day`() = runBlocking {
        val card = Card(1, "t", "Trip", DatePoint(day("2020-01-01"), DatePrecision.Day), weather = CardWeather.Rain)
        repository.addCard(card)
        assertEquals(CardWeather.Rain, repository.cards("t").first().single().weather)
        repository.updateCard(card.copy(start = DatePoint(day("2020-01-01"), DatePrecision.Month)))
        assertNull(repository.cards("t").first().single().weather)
    }

    @Test
    fun `homes, backgrounds and weather survive an export and import`() = runBlocking {
        addTimeline(background = own)
        repository.setBackgroundMode("t", BackgroundMode.ByDates)
        // The later one is saved first, so the order in the file matters.
        repository.saveBackgroundRange(range("2022-01-01", "2022-12-31", own))
        repository.saveBackgroundRange(range("2019-10-04", "2023-03-13", dusk))
        repository.saveHome(Home(0, "t", "IN", day("1996-05-01")))
        repository.saveHome(Home(0, "t", "DE", day("2019-10-04")))
        repository.addCard(
            Card(1, "t", "Snow", DatePoint(day("2019-12-14"), DatePrecision.Day), weather = CardWeather.Snow),
        )
        val file = TimelineBundle.decode(repository.exportBundle(null, 0L))
        assertEquals(2, file.version)
        assertEquals(setOf("own.jpg"), TimelineBundle.uploadedPhotos(file))

        listOf(ImportConflict.Replace, ImportConflict.KeepBoth).forEach { conflict ->
            repository.applyImport(file, conflict)
            val id = repository.timelines.first().maxBy { it.position }.id
            val timeline = repository.timelines.first().single { it.id == id }
            assertEquals(BackgroundMode.ByDates, timeline.backgroundMode)
            assertEquals(own, timeline.background)
            assertEquals(listOf("IN", "DE"), repository.homes(id).first().map { it.country })
            assertEquals(listOf(own, dusk), repository.backgroundRanges(id).first().map { it.background })
            assertEquals(CardWeather.Snow, repository.cards(id).first().single().weather)
        }
        // Replace left one copy, then Keep both added a second.
        assertEquals(2, repository.timelines.first().size)
    }

    @Test
    fun `a version 1 bundle still imports, with no weather or homes`() = runBlocking {
        val text = """{"format":"timeline-bundle","version":1,"exportedAt":0,"timelines":[{"id":"old","name":"Old",
            "startEpochDay":0,"position":0,"cards":[{"title":"A","startEpochDay":5,"startPrecision":"Day",
            "type":"Event","importance":2,"color":"Blue"}]}]}"""
        repository.applyImport(TimelineBundle.decode(text), ImportConflict.KeepBoth)
        val timeline = repository.timelines.first().single()
        assertEquals(BackgroundMode.OnePhoto, timeline.backgroundMode)
        assertEquals(TimelineBackground.Default, timeline.background)
        assertTrue(repository.homes("old").first().isEmpty())
        assertNull(repository.cards("old").first().single().weather)
    }
}
