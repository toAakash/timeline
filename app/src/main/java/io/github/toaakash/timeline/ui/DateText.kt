package io.github.toaakash.timeline.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Formats the date in the user's language, with the parts named in [skeleton]. */
@Composable
internal fun LocalDate.formatted(skeleton: String): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
    return format(formatter)
}

/** A date point written at its own precision, so a year stays a year and a month stays a month. */
@Composable
internal fun DatePoint.label(): String = when (precision) {
    DatePrecision.Day -> date.formatted("dMMMyyyy")
    DatePrecision.Week -> stringResource(R.string.week_of, date.formatted("dMMMyyyy"))
    DatePrecision.Month -> date.formatted("MMMyyyy")
    DatePrecision.Year -> date.formatted("yyyy")
}

/** A single date for a point card, or a start–end span for a range. */
@Composable
internal fun Card.dateText(): String {
    val endPoint = end
    return if (!isRange || endPoint == null) start.label() else "${start.label()} – ${endPoint.label()}"
}
