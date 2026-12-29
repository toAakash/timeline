package io.github.toaakash.timeline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Country
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.SeasonTable
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.inOrder
import java.text.Collator
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** A country's name in the user's language. Names come from the phone, so only codes are stored. */
internal fun countryName(code: String, locale: Locale): String =
    runCatching { Locale.Builder().setRegion(code).build().getDisplayCountry(locale) }.getOrNull()
        ?.ifBlank { null } ?: code

@Composable
internal fun countryName(code: String): String = countryName(code, LocalConfiguration.current.locales[0])

/** A home being added or changed. [country] is null until one is picked. */
private data class HomeDraft(val id: Long, val country: String?, val start: LocalDate)

/**
 * Where the user lived, as a small timeline of its own (F59), apart from the cards. [date] is the
 * date on screen, which a new home starts from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomesSheet(
    timeline: Timeline,
    homes: List<Home>,
    date: LocalDate,
    onSave: (Home) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf<HomeDraft?>(null) }
    var pickingCountry by remember { mutableStateOf(false) }

    GlassSheet(onDismiss) {
        val current = draft
        when {
            current != null && pickingCountry -> CountryPicker(
                onBack = { pickingCountry = false },
                onPick = {
                    draft = current.copy(country = it)
                    pickingCountry = false
                },
            )
            current != null -> HomeEditor(
                draft = current,
                onChange = { draft = it },
                onPickCountry = { pickingCountry = true },
                onBack = { draft = null },
                onSave = { country ->
                    onSave(Home(current.id, timeline.id, country, current.start))
                    draft = null
                },
                onRemove = {
                    onDelete(current.id)
                    draft = null
                },
            )
            else -> HomeList(
                timeline = timeline,
                homes = homes,
                onDismiss = onDismiss,
                onChange = { draft = HomeDraft(it.id, it.country, it.start) },
                onAdd = {
                    // The first home covers the whole life so far; later ones start at the date on screen.
                    draft = HomeDraft(0L, null, if (homes.isEmpty()) timeline.start else date)
                    pickingCountry = true
                },
            )
        }
    }
}

@Composable
private fun HomeList(
    timeline: Timeline,
    homes: List<Home>,
    onDismiss: () -> Unit,
    onChange: (Home) -> Unit,
    onAdd: () -> Unit,
) {
    SheetHeader(stringResource(R.string.homes), onClose = onDismiss)
    Column(Modifier.padding(horizontal = 24.dp)) {
        Text(
            text = if (homes.isEmpty()) {
                stringResource(R.string.homes_empty)
            } else {
                stringResource(R.string.homes_hint, timeline.name)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        val ordered = homes.inOrder()
        LazyColumn(Modifier.weight(1f, fill = false)) {
            // Newest at the top, the same way up as the timeline.
            items(ordered.indices.reversed().toList(), key = { ordered[it].id }) { index ->
                HomeRow(ordered[index], ordered.getOrNull(index + 1)?.start, onChange)
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 52.dp)) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.add_home))
        }
    }
}

@Composable
private fun HomeRow(home: Home, until: LocalDate?, onChange: (Home) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(18.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(accent.copy(alpha = 0.7f)))
            Box(
                Modifier.padding(top = 12.dp).size(16.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(4.dp, accent, CircleShape),
            )
        }
        Column(Modifier.weight(1f).padding(start = 16.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(countryName(home.country), style = MaterialTheme.typography.titleMedium)
                    val from = home.start.formatted("MMMyyyy")
                    Text(
                        text = if (until == null) {
                            stringResource(R.string.home_until_today, from)
                        } else {
                            stringResource(R.string.home_until, from, until.formatted("MMMyyyy"))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { onChange(home) }) { Text(stringResource(R.string.change)) }
            }
            SeasonTable.country(home.country)?.let { SeasonStrip(it, Modifier.padding(top = 8.dp)) }
        }
    }
}

/** The 12 months of weather in a country, as icons with the month's first letter (F59). */
@Composable
private fun SeasonStrip(country: Country, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val names = country.seasons.map { stringResource(it.label) }
    val description = names.mapIndexed { index, name ->
        Month.of(index + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale) + ": " + name
    }.joinToString(". ")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
    ) {
        country.seasons.forEachIndexed { index, season ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth().height(28.dp)
                        .background(Color(season.swatch), RoundedCornerShape(5.dp)),
                ) {
                    Icon(painterResource(season.icon), null, tint = Color(0xFF17233A), modifier = Modifier.size(16.dp))
                }
                Text(
                    text = Month.of(index + 1).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HomeEditor(
    draft: HomeDraft,
    onChange: (HomeDraft) -> Unit,
    onPickCountry: () -> Unit,
    onBack: () -> Unit,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var pickingDate by remember { mutableStateOf(false) }
    val isNew = draft.id == 0L
    SheetHeader(stringResource(if (isNew) R.string.add_home else R.string.edit_home), onBack = onBack) {
        if (!isNew) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove)) }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        FieldLabel(stringResource(R.string.home_country))
        OutlinedButton(onClick = onPickCountry, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(draft.country?.let { countryName(it) } ?: stringResource(R.string.choose_country))
        }
        draft.country?.let(SeasonTable::country)?.let { SeasonStrip(it, Modifier.padding(top = 12.dp)) }
        FieldLabel(stringResource(R.string.home_from), Modifier.padding(top = 16.dp))
        DateButton(draft.start, onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { draft.country?.let(onSave) },
            enabled = draft.country != null,
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp).heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
    }
    if (pickingDate) {
        CardDatePicker(
            initialEpochDay = draft.start.toEpochDay(),
            onDismiss = { pickingDate = false },
            onPicked = {
                onChange(draft.copy(start = LocalDate.ofEpochDay(it)))
                pickingDate = false
            },
        )
    }
}

@Composable
private fun ColumnScope.CountryPicker(onBack: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val named = remember(locale) {
        SeasonTable.countries.map { it.code to countryName(it.code, locale) }
            .sortedWith { a, b -> Collator.getInstance(locale).compare(a.second, b.second) }
    }
    val found = named.filter { (_, name) -> name.contains(query.trim(), ignoreCase = true) }
    SheetHeader(stringResource(R.string.choose_country), onBack = onBack)
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        singleLine = true,
        label = { Text(stringResource(R.string.search_countries)) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    )
    LazyColumn(Modifier.weight(1f, fill = false).padding(vertical = 8.dp)) {
        items(found, key = { it.first }) { (code, name) ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxWidth().clickable { onPick(code) }
                    .heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            ) { Text(name, style = MaterialTheme.typography.bodyLarge) }
        }
        if (found.isEmpty()) {
            item { Text(stringResource(R.string.no_country_found), Modifier.padding(24.dp)) }
        }
    }
}

/** A nearly solid glass sheet from the bottom of the screen, in the photo's colours (F54). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = LocalGlass.current.sheet,
        contentColor = MaterialTheme.colorScheme.onSurface,
        content = content,
    )
}

/** A sheet's title, with a way back or a way out, and room for one action. */
@Composable
internal fun SheetHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .padding(start = if (onBack == null) 24.dp else 8.dp, end = 12.dp, bottom = 8.dp),
    ) {
        onBack?.let {
            IconButton(onClick = it) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action()
        onClose?.let {
            IconButton(onClick = it) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
        }
    }
}

@Composable
internal fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelLarge)
}

@Composable
internal fun DateButton(date: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clip(RoundedCornerShape(14.dp)).heightIn(min = 52.dp),
    ) {
        Icon(painterResource(R.drawable.ic_event), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
        Text(date.formatted("dMMMyyyy"))
    }
}
