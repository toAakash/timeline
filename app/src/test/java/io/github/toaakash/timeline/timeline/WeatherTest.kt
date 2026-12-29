package io.github.toaakash.timeline.timeline

import java.io.File
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    private fun home(id: Long, country: String, start: String) = Home(id, "t", country, LocalDate.parse(start))

    private val homes = listOf(
        home(3, "IN", "2023-03-14"),
        home(1, "IN", "1996-05-01"),
        home(2, "DE", "2019-10-04"),
    )

    private fun card(date: String, weather: CardWeather?, precision: DatePrecision = DatePrecision.Day, end: DatePoint? = null) =
        Card(timelineId = "t", title = "c", start = DatePoint(LocalDate.parse(date), precision), end = end, weather = weather)

    private fun weather(
        date: String,
        view: ZoomView = ZoomView.Month,
        cards: List<Card> = emptyList(),
        open: Card? = null,
        month: Int? = null,
        offset: Double = 0.0,
        at: List<Home> = homes,
    ) = weatherAt(LocalDate.parse(date).toEpochDay() + offset, view, at, cards, open, month)

    @Test
    fun `every country has twelve months and a real country code`() {
        assertEquals(48, SeasonTable.countries.size)
        assertEquals(48, SeasonTable.countries.map { it.code }.toSet().size)
        val known = Locale.getISOCountries().toSet()
        SeasonTable.countries.forEach {
            assertEquals(it.code, 12, it.seasons.size)
            assertTrue(it.code, it.code in known)
        }
    }

    @Test
    fun `the built-in table matches the one in the requirements`() {
        val rows = File("../docs/requirements/1.0.2.md").readLines()
            .filter { Regex("""\| [A-Z][A-Za-z ]+( \| [A-Z]){12} \|""").matches(it) }
            .associate { line -> line.trim('|', ' ').split(" | ").let { it.first() to it.drop(1).joinToString("") } }
        assertEquals(48, rows.size)
        val built = SeasonTable.countries.associate { country ->
            country.code to country.seasons.joinToString("") { it.code.toString() }
        }
        val documented = rows.mapKeys { (name, _) ->
            Locale.getISOCountries().single { Locale.Builder().setRegion(it).build().getDisplayCountry(Locale.ENGLISH).let { shown -> shown == name || (name == "Turkey" && it == "TR") } }
        }
        assertEquals(documented, built)
    }

    @Test
    fun `a home lasts until the day the next one starts`() {
        assertEquals("IN", homeAt(homes, LocalDate.parse("2019-10-03"))?.country)
        assertEquals("DE", homeAt(homes, LocalDate.parse("2019-10-04"))?.country)
        assertEquals("DE", homeAt(homes, LocalDate.parse("2023-03-13"))?.country)
        assertEquals("IN", homeAt(homes, LocalDate.parse("2023-03-14"))?.country)
    }

    @Test
    fun `dates before the first home use the first home`() {
        assertEquals(1L, homeAt(homes, LocalDate.parse("1980-01-01"))?.id)
        assertNull(homeAt(emptyList(), LocalDate.parse("1980-01-01")))
    }

    @Test
    fun `seasons follow the home and the month`() {
        assertEquals(Season.Snow, weather("2019-12-14").season)
        assertEquals(Season.Spring, weather("2020-04-18").season)
        assertEquals(Season.Monsoon, weather("2025-07-09").season)
        assertEquals(Season.MistyWinter, weather("2018-12-14").season)
    }

    @Test
    fun `without a home there is no seasonal weather`() {
        val none = weather("2020-01-01", at = emptyList())
        assertNull(none.country)
        assertEquals(WeatherLevels.None, none.levels)
    }

    @Test
    fun `a home in a country that is not in the table has no season`() {
        val unknown = weather("2020-01-01", at = listOf(home(1, "IS", "2000-01-01")))
        assertEquals("IS", unknown.country)
        assertNull(unknown.season)
    }

    @Test
    fun `weather on a day card replaces the season in Day view only`() {
        val cards = listOf(card("2019-12-14", CardWeather.Sunny))
        assertEquals(CardWeather.Sunny.levels, weather("2019-12-14", ZoomView.Day, cards).levels)
        ZoomView.entries.filter { it != ZoomView.Day }.forEach {
            assertNull(it.name, weather("2019-12-14", it, cards).cardWeather)
        }
        assertNull(weather("2019-12-16", ZoomView.Day, cards).cardWeather)
    }

    @Test
    fun `the card nearest the centre wins`() {
        val cards = listOf(card("2019-12-14", CardWeather.Sunny), card("2019-12-15", CardWeather.Rain))
        assertEquals(CardWeather.Sunny, weather("2019-12-14", ZoomView.Day, cards, offset = 0.4).cardWeather)
        assertEquals(CardWeather.Rain, weather("2019-12-14", ZoomView.Day, cards, offset = 0.6).cardWeather)
    }

    @Test
    fun `the open card decides, even when it has no weather`() {
        val near = card("2019-12-14", CardWeather.Sunny)
        val storm = card("2019-12-20", CardWeather.Storm)
        assertEquals(CardWeather.Storm, weather("2019-12-14", ZoomView.Day, listOf(near, storm), open = storm).cardWeather)
        assertNull(weather("2019-12-14", ZoomView.Day, listOf(near), open = card("2019-12-14", null)).cardWeather)
    }

    @Test
    fun `only a card on a single day can have weather`() {
        assertTrue(card("2020-01-01", null).canHaveWeather)
        DatePrecision.entries.filter { it != DatePrecision.Day }.forEach {
            assertNull(it.name, card("2020-01-01", CardWeather.Rain, it).withValidWeather().weather)
        }
        val end = DatePoint(LocalDate.parse("2020-01-03"), DatePrecision.Day)
        assertNull(card("2020-01-01", CardWeather.Rain, end = end).withValidWeather().weather)
        assertEquals(CardWeather.Rain, card("2020-01-01", CardWeather.Rain).withValidWeather().weather)
    }

    @Test
    fun `only the multi-year view steps through the months`() {
        assertEquals(Season.Summer, weather("2020-01-01", ZoomView.MultiYear, month = 7).season)
        assertEquals(Season.Snow, weather("2020-01-01", ZoomView.Year, month = 7).season)
    }

    @Test
    fun `every weather moves something`() {
        CardWeather.entries.forEach { assertTrue(it.name, it.levels != WeatherLevels.None) }
        Season.entries.forEach { assertTrue(it.name, it.levels != WeatherLevels.None) }
    }
}
