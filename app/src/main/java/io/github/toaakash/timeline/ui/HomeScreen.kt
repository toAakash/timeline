package io.github.toaakash.timeline.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.BundleFile
import io.github.toaakash.timeline.data.ImportConflict
import io.github.toaakash.timeline.data.TimelineBundle
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.rememberToday
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    timelines: List<Timeline>,
    selected: Timeline,
    cards: List<Card>,
    onSelectTimeline: (String) -> Unit,
    onAddTimeline: (name: String, start: LocalDate) -> Unit,
    onAddCard: (Card) -> Unit,
    onUpdateCard: (Card) -> Unit,
    onExport: suspend (List<String>?) -> String,
    onImport: (BundleFile, ImportConflict) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    backgroundSettings: BackgroundSettings = BackgroundSettings(),
    onBackgroundSelect: (TimelineBackground) -> Unit = {},
    onBackgroundUploaded: (String) -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Start) }
    var showAddTimeline by rememberSaveable { mutableStateOf(false) }
    var addCardOn by rememberSaveable { mutableStateOf<Long?>(null) }
    var expandedCard by remember { mutableStateOf<Card?>(null) }
    var editingCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showBackgroundDialog by rememberSaveable { mutableStateOf(false) }
    var showExportChooser by rememberSaveable { mutableStateOf(false) }
    var importFile by remember { mutableStateOf<BundleFile?>(null) }
    val today by rememberToday()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Which timelines a pending export covers: null means "all".
    var pendingExportIds by remember { mutableStateOf<List<String>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExport(pendingExportIds)
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }.isSuccess
                Toast.makeText(
                    context,
                    context.getString(if (ok) R.string.export_done else R.string.export_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                val file = text?.let { runCatching { TimelineBundle.decode(it) }.getOrNull() }
                if (file == null) {
                    Toast.makeText(context, R.string.import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    importFile = file
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            SidePanel(
                drawerState = drawerState,
                timelines = timelines,
                selectedId = selected.id,
                onSelectTimeline = {
                    onSelectTimeline(it)
                    scope.launch { drawerState.close() }
                },
                onAddTimeline = {
                    showAddTimeline = true
                    scope.launch { drawerState.close() }
                },
                onExport = {
                    showExportChooser = true
                    scope.launch { drawerState.close() }
                },
                onImport = {
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                    scope.launch { drawerState.close() }
                },
                onEditBackground = {
                    showBackgroundDialog = true
                    scope.launch { drawerState.close() }
                },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(selected.name) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.open_side_panel),
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                if (selectedTab == HomeTab.ZoomableTimeline) {
                    FloatingActionButton(onClick = { addCardOn = today.toEpochDay() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = stringResource(R.string.add_card),
                        )
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    HomeTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selectedTab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.title)) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val direction =
                            if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                        slideIntoContainer(direction, tween(350)) + fadeIn(tween(350)) togetherWith
                            slideOutOfContainer(direction, tween(350)) + fadeOut(tween(200))
                    },
                    label = "tab",
                ) { tab ->
                    when (tab) {
                        HomeTab.ZoomableTimeline -> TimelineCanvas(
                            timeline = selected,
                            cards = cards,
                            today = today,
                            onAddAt = { date -> addCardOn = date.toEpochDay() },
                            onCardTap = { expandedCard = it },
                            modifier = Modifier.fillMaxSize(),
                            background = backgroundSettings.active,
                        )
                        HomeTab.Memories -> MemoriesScreen(
                            cards = cards,
                            today = today,
                            onCardClick = { expandedCard = it },
                        )
                    }
                }
            }
        }
    }

    if (showAddTimeline) {
        AddTimelineDialog(
            today = today,
            onDismiss = { showAddTimeline = false },
            onConfirm = { name, start ->
                onAddTimeline(name, start)
                showAddTimeline = false
            },
        )
    }

    addCardOn?.let { epochDay ->
        AddCardDialog(
            timelineId = selected.id,
            initialDate = LocalDate.ofEpochDay(epochDay),
            onDismiss = { addCardOn = null },
            onConfirm = { card ->
                onAddCard(card)
                addCardOn = null
            },
        )
    }

    cards.firstOrNull { it.id == editingCardId }?.let { card ->
        AddCardDialog(
            timelineId = card.timelineId,
            initialDate = card.anchorDate,
            existing = card,
            onDismiss = { editingCardId = null },
            onConfirm = { updated ->
                onUpdateCard(updated)
                editingCardId = null
            },
        )
    }

    if (showBackgroundDialog) {
        BackgroundDialog(
            settings = backgroundSettings,
            onSelect = onBackgroundSelect,
            onUploaded = onBackgroundUploaded,
            onDismiss = { showBackgroundDialog = false },
        )
    }

    if (showExportChooser) {
        ExportChooserDialog(
            currentName = selected.name,
            onDismiss = { showExportChooser = false },
            onExportCurrent = {
                pendingExportIds = listOf(selected.id)
                showExportChooser = false
                exportLauncher.launch("timeline-${selected.name}.json")
            },
            onExportAll = {
                pendingExportIds = null
                showExportChooser = false
                exportLauncher.launch("timeline-all.json")
            },
        )
    }

    expandedCard?.let { card ->
        CardPopup(
            card = card,
            onDismiss = { expandedCard = null },
            onAddHere = {
                addCardOn = card.anchorDate.toEpochDay()
                expandedCard = null
            },
            onEdit = {
                editingCardId = card.id
                expandedCard = null
            },
        )
    }

    importFile?.let { file ->
        val hasConflict = file.timelines.any { bundle -> timelines.any { it.id == bundle.id } }
        ImportPreviewDialog(
            file = file,
            hasConflict = hasConflict,
            onDismiss = { importFile = null },
            onImport = { conflict ->
                onImport(file, conflict)
                importFile = null
                Toast.makeText(context, R.string.import_done, Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun ExportChooserDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onExportCurrent: () -> Unit,
    onExportAll: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export)) },
        text = { Text(stringResource(R.string.export_warning)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onExportCurrent) {
                    Text(stringResource(R.string.export_this, currentName))
                }
                TextButton(onClick = onExportAll) { Text(stringResource(R.string.export_all)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun ImportPreviewDialog(
    file: BundleFile,
    hasConflict: Boolean,
    onDismiss: () -> Unit,
    onImport: (ImportConflict) -> Unit,
) {
    val preview = remember(file) { TimelineBundle.preview(file) }
    val range = when {
        preview.earliest == null || preview.latest == null -> null
        else -> "${preview.earliest.formatted("dMMMyyyy")} – ${preview.latest.formatted("dMMMyyyy")}"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_preview_title)) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(preview.timelineNames.joinToString(", ").ifBlank { "—" })
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.import_card_count, preview.cardCount),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                )
                range?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                }
                if (hasConflict) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.import_conflict),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasConflict) {
                    TextButton(onClick = { onImport(ImportConflict.KeepBoth) }) {
                        Text(stringResource(R.string.import_keep_both))
                    }
                    TextButton(onClick = { onImport(ImportConflict.Replace) }) {
                        Text(stringResource(R.string.import_replace))
                    }
                } else {
                    TextButton(onClick = { onImport(ImportConflict.KeepBoth) }) {
                        Text(stringResource(R.string.import_bundle))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Preview(name = "Light")
@Composable
private fun LightPreview() {
    val india = IndiaTimeline.timeline()
    TimelineTheme(dark = false) {
        HomeScreen(listOf(india), india, IndiaTimeline.cards(), {}, { _, _ -> }, {}, {}, { "" }, { _, _ -> }, ThemeMode.Light, {})
    }
}

@Preview(name = "Dark")
@Composable
private fun DarkPreview() {
    val india = IndiaTimeline.timeline()
    TimelineTheme(dark = true) {
        HomeScreen(listOf(india), india, IndiaTimeline.cards(), {}, { _, _ -> }, {}, {}, { "" }, { _, _ -> }, ThemeMode.Dark, {})
    }
}
