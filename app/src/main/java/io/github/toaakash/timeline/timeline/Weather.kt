package io.github.toaakash.timeline.timeline

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.toaakash.timeline.R

/**
 * How strongly each moving effect runs, where 0 is off and about 1 is normal (F64). Weather is only
 * movement over the photo, so nothing here describes scenery (F63).
 */
data class WeatherLevels(
    val rain: Float = 0f,
    val snow: Float = 0f,
    val petals: Float = 0f,
    val leaves: Float = 0f,
    val fog: Float = 0f,
    val clouds: Float = 0f,
    val dust: Float = 0f,
    val sun: Float = 0f,
    val lightning: Float = 0f,
    val wind: Float = 0f,
) {
    companion object {
        val None = WeatherLevels()
    }
}

/** The weather a country has in a month. [code] is its letter in the built-in table (F65). */
enum class Season(
    val code: Char,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    /** Background of the month's square on the Homes screen; its icon is always dark. */
    val swatch: Long,
    val levels: WeatherLevels,
) {
    Snow('S', R.string.season_snow, R.drawable.ic_weather_snow, 0xFFDCEBFA, WeatherLevels(snow = 1.2f, wind = 0.06f)),
    Spring('B', R.string.season_spring, R.drawable.ic_weather_blossom, 0xFFF7B9D2, WeatherLevels(petals = 1f, wind = 0.1f)),
    Summer('U', R.string.season_summer, R.drawable.ic_weather_sun, 0xFFFFD75E, WeatherLevels(sun = 1f)),
    Autumn('A', R.string.season_autumn, R.drawable.ic_weather_leaf, 0xFFF0A05A, WeatherLevels(leaves = 1f, wind = 0.4f)),
    Monsoon('M', R.string.season_monsoon, R.drawable.ic_weather_storm, 0xFF6DB3BF, WeatherLevels(rain = 1.3f, lightning = 0.4f, wind = 0.25f)),
    HotSeason('H', R.string.season_hot_season, R.drawable.ic_weather_sun, 0xFFFF9168, WeatherLevels(sun = 1.3f, dust = 0.5f)),
    MistyWinter('F', R.string.season_misty_winter, R.drawable.ic_weather_fog, 0xFFC9D1DC, WeatherLevels(fog = 1f)),
    AfterRains('C', R.string.season_after_rains, R.drawable.ic_weather_cloud, 0xFF9CC8F5, WeatherLevels(sun = 0.4f, wind = 0.3f)),
    RainyWinter('R', R.string.season_rainy_winter, R.drawable.ic_weather_rain, 0xFF9DB5CB, WeatherLevels(rain = 0.7f, fog = 0.2f)),
    RainySeason('L', R.string.season_rainy_season, R.drawable.ic_weather_storm, 0xFF6DB3BF, WeatherLevels(rain = 1.3f, lightning = 0.4f, wind = 0.25f)),
    Showers('T', R.string.season_showers, R.drawable.ic_weather_rain, 0xFF84D3C8, WeatherLevels(rain = 0.5f, sun = 0.5f)),
    DrySeason('D', R.string.season_dry_season, R.drawable.ic_weather_sun, 0xFFEBD59C, WeatherLevels(sun = 0.8f, dust = 0.15f)),
    MildWinter('W', R.string.season_mild_winter, R.drawable.ic_weather_cloud, 0xFF9CC8F5, WeatherLevels(sun = 0.4f, wind = 0.3f)),
    DustyWind('X', R.string.season_dusty_wind, R.drawable.ic_weather_wind, 0xFFD9B57E, WeatherLevels(dust = 1.3f, wind = 0.7f, fog = 0.3f)),
    ;

    companion object {
        fun of(code: Char): Season = entries.first { it.code == code }
    }
}

/** Weather that the user records on a card pinned to a single day (F68). */
enum class CardWeather(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val levels: WeatherLevels,
) {
    Sunny(R.string.weather_sunny, R.drawable.ic_weather_sun, WeatherLevels(sun = 1f)),
    Cloudy(R.string.weather_cloudy, R.drawable.ic_weather_cloud, WeatherLevels(clouds = 1.2f)),
    Rain(R.string.weather_rain, R.drawable.ic_weather_rain, WeatherLevels(rain = 0.7f, fog = 0.2f)),
    Storm(R.string.weather_storm, R.drawable.ic_weather_storm, WeatherLevels(rain = 1.5f, lightning = 1f, wind = 0.8f)),
    Snow(R.string.weather_snow, R.drawable.ic_weather_snow, WeatherLevels(snow = 1.2f, wind = 0.06f)),
    Fog(R.string.weather_fog, R.drawable.ic_weather_fog, WeatherLevels(fog = 1f)),
    Windy(R.string.weather_windy, R.drawable.ic_weather_wind, WeatherLevels(wind = 1.5f, leaves = 0.35f, clouds = 0.4f)),
}

internal fun parseCardWeather(name: String?): CardWeather? = CardWeather.entries.firstOrNull { it.name == name }

/** A country in the built-in table: its ISO [code] and one season letter per month, from January. */
data class Country(val code: String, private val pattern: String) {
    val seasons: List<Season> = pattern.map(Season::of)

    /** The season in [month], where 1 is January. */
    fun seasonIn(month: Int): Season = seasons[month - 1]
}

/**
 * One simplified weather pattern per country, so seasons work offline (N15). Large countries vary
 * by region. This is a first draft: see docs/requirements/1.0.2.md for which rows were checked.
 */
object SeasonTable {
    val countries: List<Country> = listOf(
        Country("AG", "DDDDDLLLLLLD"), // Antigua & Barbuda
        Country("AR", "UUAAARRRBBBU"), // Argentina
        Country("AU", "UUAAARRRBBBU"), // Australia
        Country("AT", "SSBBBUUUAAAS"), // Austria
        Country("BD", "FFHHHMMMMMCF"), // Bangladesh
        Country("BB", "DDDDDLLLLLLD"), // Barbados
        Country("BE", "RRBBBUUUAAAR"), // Belgium
        Country("BR", "LLLDDDDDDLLL"), // Brazil
        Country("CA", "SSSBBUUUAASS"), // Canada
        Country("CL", "UUAAARRRBBBU"), // Chile
        Country("CN", "SSBBBUUUAAAS"), // China
        Country("DK", "RRBBBUUUAAAR"), // Denmark
        Country("DM", "DDDDDLLLLLLD"), // Dominica
        Country("EG", "WWWHHHHHHHWW"), // Egypt
        Country("FI", "SSSBBUUUAASS"), // Finland
        Country("FR", "RRBBBUUUAAAR"), // France
        Country("DE", "SSBBBUUUAAAS"), // Germany
        Country("GR", "RRBBBUUUUAAR"), // Greece
        Country("GY", "LDDDLLLLDDDL"), // Guyana
        Country("IN", "FFHHHMMMMCCF"), // India
        Country("ID", "LLLTTDDDDTLL"), // Indonesia
        Country("IE", "RRBBBUUUAAAR"), // Ireland
        Country("IT", "RRBBBUUUUAAR"), // Italy
        Country("JM", "DDDDLTTTLLTD"), // Jamaica
        Country("JP", "SSBBBUUUAAAS"), // Japan
        Country("KE", "DDLLLDDDDLLL"), // Kenya
        Country("KW", "WWWHHHHHHHWW"), // Kuwait
        Country("MY", "LLTTTTTTTTLL"), // Malaysia
        Country("NP", "FFHHHMMMMCCF"), // Nepal
        Country("NL", "RRBBBUUUAAAR"), // Netherlands
        Country("NZ", "UUAAARRRBBBU"), // New Zealand
        Country("NG", "XXHLLLLLLLXX"), // Nigeria
        Country("NO", "SSSBBUUUAASS"), // Norway
        Country("OM", "WWWHHHHHHHWW"), // Oman
        Country("PK", "FFHHHHMMMCCF"), // Pakistan
        Country("PH", "DDHHHLLLLLDD"), // Philippines
        Country("PL", "SSBBBUUUAAAS"), // Poland
        Country("PT", "RRBBBUUUUAAR"), // Portugal
        Country("QA", "WWWHHHHHHHWW"), // Qatar
        Country("RU", "SSSBBUUUAASS"), // Russia
        Country("SA", "WWWHHHHHHHWW"), // Saudi Arabia
        Country("SG", "LLTTTTTTTTLL"), // Singapore
        Country("ZA", "UUAAARRRBBBU"), // South Africa
        Country("KR", "SSBBBUUUAAAS"), // South Korea
        Country("ES", "RRBBBUUUUAAR"), // Spain
        Country("LK", "LLTTMMMMMTTL"), // Sri Lanka
        Country("KN", "DDDDDLLLLLLD"), // St. Kitts & Nevis
        Country("LC", "DDDDDLLLLLLD"), // St. Lucia
        Country("SE", "SSSBBUUUAASS"), // Sweden
        Country("CH", "SSBBBUUUAAAS"), // Switzerland
        Country("TH", "DDHHHLLLLLDD"), // Thailand
        Country("TT", "DDDDDLLLLLLL"), // Trinidad & Tobago
        Country("TR", "RRBBBUUUUAAR"), // Turkey
        Country("AE", "WWWHHHHHHHWW"), // United Arab Emirates
        Country("GB", "RRBBBUUUAAAR"), // United Kingdom
        Country("US", "SSBBBUUUAAAS"), // United States
        Country("ZW", "LLLDDDDDHHLL"), // Zimbabwe
    )

    private val byCode = countries.associateBy { it.code }

    fun country(code: String): Country? = byCode[code]
}
