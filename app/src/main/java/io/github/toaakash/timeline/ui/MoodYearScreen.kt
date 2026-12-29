package io.github.toaakash.timeline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Mood
import io.github.toaakash.timeline.timeline.moodCounts
import io.github.toaakash.timeline.timeline.moodsIn
import java.time.LocalDate
import java.time.YearMonth

/** From warm for a great day to dark for an awful one. The order also reads without colour vision. */
internal val Mood.color: Long
    get() = when (this) {
        Mood.Great -> 0xFFFFD166
        Mood.Good -> 0xFF9BD770
        Mood.Okay -> 0xFF5AB1BB
        Mood.Low -> 0xFF5B7DB1
        Mood.Awful -> 0xFF5A3E7A
    }

/** Steps through years, for the moods and the year in review. */
@Composable
internal fun YearStepper(year: Int, onYear: (Int) -> Unit, latest: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
        IconButton(onClick = { onYear(year - 1) }) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.earlier_year))
        }
        Text(year.toString(), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.headlineSmall)
        IconButton(onClick = { onYear(year + 1) }, enabled = year < latest) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.later_year), Modifier.rotate(180f))
        }
    }
}

/** Every day of a year in the colour of its mood, a row for each month (F97). */
@Composable
internal fun MoodYearScreen(entries: List<JournalEntry>, today: LocalDate, onBack: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val moods = remember(entries, year) { moodsIn(year, entries) }
    SubScreen(stringResource(R.string.mood_year), onBack) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            YearStepper(year, { year = it }, latest = today.year)
            (1..12).forEach { MonthRow(YearMonth.of(year, it), moods) }
            if (moods.isEmpty()) {
                Text(stringResource(R.string.mood_year_empty))
            } else {
                val counts = moods.values.groupingBy { it }.eachCount()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Mood.entries.forEach { mood ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(16.dp).background(Color(mood.color), RoundedCornerShape(4.dp)))
                            Text(
                                text = mood.emoji + " " + stringResource(R.string.mood_count, stringResource(mood.label), counts[mood] ?: 0),
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthRow(month: YearMonth, moods: Map<LocalDate, Mood>) {
    val name = month.atDay(1).formatted("MMM")
    val counts = moodCounts(moods, month)
    val summary = Mood.entries.mapNotNull { mood ->
        counts[mood]?.let { stringResource(R.string.mood_count, stringResource(mood.label), it) }
    }.joinToString(", ").ifEmpty { stringResource(R.string.mood_none) }
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        // A screen reader hears the month's total rather than 31 squares.
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name, $summary" },
    ) {
        Text(name, Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium)
        for (day in 1..31) {
            val cell = Modifier.weight(1f).aspectRatio(0.6f).padding(1.dp)
            if (day > month.lengthOfMonth()) {
                Box(cell)
            } else {
                val color = moods[month.atDay(day)]?.let { Color(it.color) } ?: empty
                Box(cell.background(color, RoundedCornerShape(2.dp)))
            }
        }
    }
}
