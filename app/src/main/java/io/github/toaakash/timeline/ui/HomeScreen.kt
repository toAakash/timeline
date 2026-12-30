package io.github.toaakash.timeline.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.ImportResult
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.OpenResult
import io.github.toaakash.timeline.data.OpenedBundle
import io.github.toaakash.timeline.data.OpenedShare
import io.github.toaakash.timeline.data.ShareOpenResult
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundPlan
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineScale
import io.github.toaakash.timeline.timeline.WeatherLevels
import io.github.toaakash.timeline.timeline.YEARS_AHEAD
import io.github.toaakash.timeline.timeline.ZoomView
import io.github.toaakash.timeline.timeline.buildStories
import io.github.toaakash.timeline.timeline.linkedCards
import io.github.toaakash.timeline.timeline.rememberToday
import io.github.toaakash.timeline.timeline.sharedStory
import io.github.toaakash.timeline.timeline.storyWith
import io.github.toaakash.timeline.timeline.weatherAt
import io.github.toaakash.timeline.timeline.withReturns
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long each season shows in the multi-year view. */
private const val SEASON_STEP_MILLIS = 4_000L

/** In place of a person's uid: the cards go to everyone who is tagged on them. */
private const val EVERYONE = ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    timelines: List<Timeline>,
    selected: Timeline,
    cards: List<Card>,
    onSelectTimeline: (String) -> Unit,
    onAddTimeline: (name: String, start: LocalDate, kind: ProfileKind) -> Unit,
    onAddCard: (Card) -> Unit,
    onUpdateCard: (Card) -> Unit,
    library: Library,
    actions: LibraryActions,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    homes: List<Home> = emptyList(),
    onSaveHome: (Home) -> Unit = {},
    onDeleteHome: (Long) -> Unit = {},
    backgroundRanges: List<BackgroundRange> = emptyList(),
    backgroundPhotos: List<BackgroundPhoto> = emptyList(),
    backgroundActions: BackgroundActions = BackgroundActions(),
    movingWeather: Boolean = true,
    onMovingWeatherChange: (Boolean) -> Unit = {},
    onDarkBars: (Boolean) -> Unit = {},
    request: LaunchRequest? = null,
    onRequestDone: () -> Unit = {},
    // While true, nothing new may open: a new window would lie on top of the lock screen.
    locked: Boolean = false,
) {
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Start) }
    var showAddTimeline by rememberSaveable { mutableStateOf(false) }
    var addCardOn by rememberSaveable { mutableStateOf<Long?>(null) }
    var expandedCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Where the open card was tapped, which its details grow out of (F57).
    var expandedFrom by remember { mutableStateOf<Rect?>(null) }
    var editingCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showBackground by rememberSaveable { mutableStateOf(false) }
    var showHomes by rememberSaveable { mutableStateOf(false) }
    var showExportChooser by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf<OpenedBundle?>(null) }
    // A protected file waiting for its password, and whether the last one was wrong.
    var protectedFile by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    var working by remember { mutableStateOf(false) }
    var screen by rememberSaveable { mutableStateOf<Screen?>(null) }
    var personId by rememberSaveable { mutableStateOf<String?>(null) }
    // Who cards are being picked for: a person by uid, or everyone tagged with an empty one.
    var shareWith by rememberSaveable { mutableStateOf<String?>(null) }
    var receiving by rememberSaveable { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf<OpenedShare?>(null) }
    var filter by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(CardFilter()) }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var compareId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingCompare by rememberSaveable { mutableStateOf(false) }
    // The journal entry being written: an existing one by id, or a new one with this question.
    var entryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var entryPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    // The same seed tells the same stories after the phone is turned.
    var storySeed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var storyId by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<Card?>(null) }
    // A date to show once its timeline is open.
    var goTo by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val today by rememberToday()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val onTimeline = selectedTab == HomeTab.ZoomableTimeline
    // Any timeline's card can be open, because search, people and links reach all of them.
    val expandedCard = library.cards.firstOrNull { it.id == expandedCardId }
    val appDark = themeMode.isDark()
    val density = LocalDensity.current.density
    val view = remember(selected.id, density) { TimelineViewState(today, density, scope) }

    val lastReturn = remember(today) { today.plusYears(YEARS_AHEAD) }
    val shownCards = remember(cards, filter, lastReturn) { cards.filter(filter::matches).withReturns(lastReturn) }
    val compared = timelines.firstOrNull { it.id == compareId && it.id != selected.id }
    val comparedCards = remember(library.cards, compared?.id, filter, lastReturn) {
        compared?.let { other ->
            library.cards.filter { it.timelineId == other.id && filter.matches(it) }.withReturns(lastReturn)
        }
    }

    fun showOnTimeline(card: Card) {
        // A card the filter hides could not be shown.
        if (!filter.matches(card)) filter = CardFilter()
        storyId = null
        goTo = card.timelineId to card.anchorDate.toEpochDay()
        if (card.timelineId != selected.id && card.timelineId != compared?.id) onSelectTimeline(card.timelineId)
        screen = null
        personId = null
        shareWith = null
        reviewing = null
        expandedCardId = null
        selectedTab = HomeTab.ZoomableTimeline
    }
    LaunchedEffect(goTo, view, compared?.id) {
        val (timelineId, day) = goTo ?: return@LaunchedEffect
        if (timelineId != selected.id && timelineId != compared?.id) return@LaunchedEffect
        view.fitted = true
        view.jumpTo(day.toDouble(), TimelineScale.pixelsPerDay(ZoomView.Week, density))
        goTo = null
    }

    fun openCard(card: Card) {
        expandedFrom = null
        expandedCardId = card.id
    }

    fun toast(text: Int, length: Int = Toast.LENGTH_SHORT) = Toast.makeText(context, text, length).show()

    fun showShare(result: ShareOpenResult) = when (result) {
        is ShareOpenResult.Ready -> reviewing = result.share
        ShareOpenResult.NotForYou -> toast(R.string.share_not_for_you, Toast.LENGTH_LONG)
        ShareOpenResult.Invalid -> toast(R.string.share_invalid, Toast.LENGTH_LONG)
    }

    fun openShare(load: suspend (ShareService) -> ShareOpenResult) {
        val shares = actions.shares ?: return
        scope.launch {
            working = true
            showShare(try { load(shares) } finally { working = false })
        }
    }

    fun openShareUri(uri: Uri) = openShare { shares -> shares.receive(uri)?.let { shares.open(it) } ?: ShareOpenResult.Invalid }

    LaunchedEffect(request, library.cards, library.people, locked) {
        if (locked) return@LaunchedEffect
        when (request) {
            null -> Unit
            LaunchRequest.AddCard -> {
                draft = null
                addCardOn = today.toEpochDay()
                onRequestDone()
            }
            is LaunchRequest.OpenCard -> library.cards.firstOrNull { it.id == request.id }?.let {
                openCard(it)
                onRequestDone()
            }
            is LaunchRequest.SharePerson -> library.people.firstOrNull { it.uid == request.uid }?.let {
                shareWith = it.uid
                onRequestDone()
            }
            is LaunchRequest.OpenShare -> {
                val uri = request.uri
                onRequestDone()
                openShareUri(uri)
            }
        }
    }

    val telling = selectedTab == HomeTab.Memories
    val stories = remember(telling, cards, library.journal, library.people, today, storySeed) {
        if (telling) buildStories(cards, library.journal, library.people, today, Random(storySeed)) else emptyList()
    }
    val storyCovered = listOf(expandedCard, screen, personId, shareWith, reviewing, entryId, addCardOn, editingCardId).any { it != null }

    // Rows of the timeline that was open before can linger for a moment after switching.
    val ownHomes = remember(homes, selected.id) { homes.filter { it.timelineId == selected.id } }
    val plan = remember(selected, backgroundRanges) {
        BackgroundPlan(
            mode = selected.backgroundMode,
            main = selected.background,
            ranges = backgroundRanges.filter { it.timelineId == selected.id },
        )
    }
    val background by remember(plan, view) { derivedStateOf { plan.at(view.centerDate) } }
    val tint = if (onTimeline) background.tint(backgroundPhotos) else null
    val darkBars = (storyId != null && !storyCovered) || (tint?.light?.not() ?: appDark)
    LaunchedEffect(darkBars) { onDarkBars(darkBars) }

    var seasonMonth by remember { mutableStateOf<Int?>(null) }
    val weather by remember(view, ownHomes, cards, expandedCard) {
        derivedStateOf {
            weatherAt(view.centerEpochDay, view.zoomView, ownHomes, cards, expandedCard, seasonMonth)
        }
    }
    val weatherStore = remember(context) { MovingWeatherStore(context) }
    var weatherAnyway by remember { mutableStateOf(weatherStore.loadAnyway()) }
    fun playWeatherAnyway() {
        weatherAnyway = true
        weatherStore.saveAnyway(true)
    }
    val motion = rememberWeatherMotion(
        target = if (onTimeline) weather.levels else WeatherLevels.None,
        enabled = movingWeather,
        anyway = weatherAnyway,
    )
    val cycling = view.zoomView == ZoomView.MultiYear && motion.running && ownHomes.isNotEmpty()
    LaunchedEffect(cycling, view) {
        // Many seasons share the screen in the multi-year view, so step through them (F66).
        seasonMonth = null
        while (cycling) {
            delay(SEASON_STEP_MILLIS)
            seasonMonth = (seasonMonth ?: view.centerDate.monthValue) % 12 + 1
        }
    }

    // What a pending export covers, null for everything, and its password.
    var pendingExportIds by remember { mutableStateOf<List<String>?>(null) }
    var pendingPassword by remember { mutableStateOf<String?>(null) }

    fun export(uri: Uri?) {
        val password = pendingPassword?.toCharArray()
        pendingPassword = null
        if (uri == null) return
        scope.launch {
            working = true
            val worked = try { actions.onExport(pendingExportIds, password, uri) } finally { working = false }
            toast(if (worked) R.string.export_done else R.string.export_failed)
        }
    }
    val zipLauncher = rememberLauncherForActivityResult(CreateDocument("application/zip"), ::export)
    val protectedLauncher = rememberLauncherForActivityResult(CreateDocument("application/octet-stream"), ::export)

    fun openBundle(uri: Uri, password: String?) = scope.launch {
        working = true
        val result = try { actions.onOpenBundle(uri, password?.toCharArray()) } finally { working = false }
        protectedFile = null
        when (result) {
            is OpenResult.Ready -> importing = result.bundle
            is OpenResult.NeedsPassword -> protectedFile = uri to result.wrong
            OpenResult.Invalid -> toast(R.string.import_failed)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openBundle(uri, null)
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
                    importLauncher.launch(arrayOf("*/*"))
                    scope.launch { drawerState.close() }
                },
                onEditBackground = {
                    showBackground = true
                    scope.launch { drawerState.close() }
                },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onOpenHomes = {
                    showHomes = true
                    scope.launch { drawerState.close() }
                },
                movingWeather = movingWeather,
                onMovingWeatherChange = {
                    // Turning it on by hand also means playing it when the phone's animations are off.
                    if (it) playWeatherAnyway()
                    onMovingWeatherChange(it)
                },
                onCompare = {
                    pickingCompare = true
                    scope.launch { drawerState.close() }
                },
                onOpenScreen = {
                    screen = it
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        PhotoTheme(tint, appDark) {
        Box(Modifier.fillMaxSize()) {
            val backdrop = rememberBackdrop(background, appDark, weather.levels)
            if (onTimeline) {
                Box(Modifier.matchParentSize().backdropSource(backdrop)) {
                    TimelineBackdrop(background, appDark, Modifier.matchParentSize())
                    WeatherLayer(motion, light = !isDarkSurface, modifier = Modifier.matchParentSize())
                }
            }
            CompositionLocalProvider(LocalBackdrop provides backdrop.takeIf { onTimeline }) {
            Scaffold(
                containerColor = if (onTimeline) Color.Transparent else MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                // What covers the tabs should be all that a screen reader finds.
                modifier = if (listOf(expandedCard, screen, personId, shareWith, reviewing, entryId, storyId).any { it != null }) {
                    Modifier.clearAndSetSemantics {}
                } else {
                    Modifier
                },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(selected.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_menu),
                                    contentDescription = stringResource(R.string.open_side_panel),
                                )
                            }
                        },
                        actions = {
                            if (onTimeline) {
                                IconButton(onClick = { showFilter = true }) {
                                    BadgedBox(badge = { if (!filter.isEmpty) Badge() }) {
                                        Icon(painterResource(R.drawable.ic_filter), stringResource(R.string.filter))
                                    }
                                }
                                PhotoButton(background, onClick = { showBackground = true })
                            }
                        },
                    )
                },
                bottomBar = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        if (onTimeline) ZoomBar(view.zoomView, onSelect = view::zoomTo)
                        BottomTabs(
                            selected = selectedTab,
                            onSelect = { selectedTab = it },
                            onAdd = {
                                if (selectedTab == HomeTab.Journal) {
                                    entryPrompt = null
                                    entryId = 0L
                                } else {
                                    addCardOn = today.toEpochDay()
                                }
                            },
                        )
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
                            HomeTab.ZoomableTimeline -> Column {
                                HomeWeatherBar(
                                    weather = weather,
                                    date = view.centerDate,
                                    view = view.zoomView,
                                    onOpenHomes = { showHomes = true },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                                val barPadding = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                if (motion.heldByPhone && ownHomes.isNotEmpty()) {
                                    WeatherHeldBar(::playWeatherAnyway, { onMovingWeatherChange(false) }, barPadding)
                                }
                                if (compared != null) {
                                    CompareBar(
                                        left = selected.name,
                                        right = compared.name,
                                        onChange = { pickingCompare = true },
                                        onStop = { compareId = null },
                                        modifier = barPadding,
                                    )
                                }
                                if (!filter.isEmpty) {
                                    ActiveFilterBar(
                                        filter = filter,
                                        people = library.people,
                                        count = (shownCards + comparedCards.orEmpty()).count { it.occurrence == 0 },
                                        onEdit = { showFilter = true },
                                        onClear = { filter = CardFilter() },
                                        modifier = barPadding,
                                    )
                                }
                                Box(Modifier.fillMaxSize()) {
                                    TimelineCanvas(
                                        timeline = selected,
                                        cards = shownCards,
                                        showAll = !filter.isEmpty,
                                        otherCards = comparedCards,
                                        today = today,
                                        onAddAt = { date -> addCardOn = date.toEpochDay() },
                                        onCardTap = { card, from ->
                                            expandedFrom = from
                                            expandedCardId = card.id
                                        },
                                        state = view,
                                        motion = motion,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    // Floats just above the zoom bar, within reach of a thumb (F129).
                                    NowButton(
                                        onClick = {
                                            view.glideTo(
                                                center = today.toEpochDay().toDouble(),
                                                scale = TimelineScale.pixelsPerDay(ZoomView.Month, density),
                                            )
                                        },
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 12.dp),
                                    )
                                }
                            }
                            HomeTab.Memories -> MemoriesScreen(
                                cards = cards,
                                today = today,
                                onCardClick = ::openCard,
                                entries = library.journal,
                                onEntryClick = { entryId = it.id },
                                stories = stories,
                                playing = storyId == null && !storyCovered && !locked,
                                onOpenStory = { storyId = it.id },
                                onShuffleStories = { storySeed = Random.nextInt() },
                            )
                            HomeTab.Journal -> JournalScreen(
                                entries = library.journal,
                                today = today,
                                onOpen = { entryId = it.id },
                                onWrite = {
                                    entryPrompt = it
                                    entryId = 0L
                                },
                                onOpenMoods = { screen = Screen.Moods },
                            )
                            HomeTab.Search -> SearchScreen(
                                library = library,
                                timelines = timelines,
                                onOpenCard = ::openCard,
                                onOpenEntry = { entryId = it.id },
                                onSaveFilter = actions.onSaveFilter,
                                onDeleteFilter = actions.onDeleteFilter,
                            )
                        }
                    }
                }
            }
            }

            storyId?.let { id ->
                // Editing a card from here must not reshuffle what is being told.
                val told = remember(id) { stories }
                StoryViewer(
                    stories = remember(told, library.cards, library.journal) {
                        told.mapNotNull { it.updated(library.cards, library.journal) }
                    },
                    startId = id,
                    today = today,
                    covered = storyCovered || locked,
                    movingWeather = movingWeather,
                    onOpenCard = ::openCard,
                    onOpenEntry = { entryId = it.id },
                    onClose = { storyId = null },
                )
            }

            when (screen) {
                null -> Unit
                Screen.People -> PeopleScreen(
                    people = library.people,
                    cards = library.cards,
                    me = selected,
                    timelines = timelines,
                    onOpen = { personId = it.uid },
                    onSave = actions.onSavePerson,
                    onBack = { screen = null },
                )
                Screen.Profile -> ProfileScreen(
                    timeline = selected,
                    library = library,
                    actions = actions,
                    onOpenPerson = { personId = it.uid },
                    onOpenTree = { screen = Screen.FamilyTree },
                    onBack = { screen = null },
                )
                Screen.FamilyTree -> FamilyTreeScreen(
                    timeline = selected,
                    library = library,
                    onOpenPerson = { personId = it.uid },
                    onBack = { screen = Screen.Profile },
                )
                Screen.Sharing -> actions.shares?.let { shares ->
                    SharingScreen(
                        timeline = selected,
                        library = library,
                        shares = shares,
                        // Looked at again after anything that could have changed it.
                        waiting = remember(library.shareHistory, reviewing, receiving, working) { shares.waiting() },
                        onSavePerson = actions.onSavePerson,
                        onShareWith = { shareWith = it.uid },
                        onShareGroup = { shareWith = EVERYONE },
                        onReceiveNearby = if (actions.nearby != null) ({ receiving = true }) else null,
                        onOpenUri = ::openShareUri,
                        onOpenWaiting = { file -> openShare { it.open(file) } },
                        onOpenPerson = { personId = it.uid },
                        onBack = { screen = null },
                    )
                }
                Screen.Trash -> TrashScreen(
                    cards = library.deletedCards,
                    entries = library.deletedEntries,
                    onRestoreCard = actions.onRestoreCard,
                    onDeleteCard = actions.onDeleteCard,
                    onRestoreEntry = actions.onRestoreEntry,
                    onDeleteEntry = actions.onDeleteEntry,
                    onEmpty = actions.onEmptyTrash,
                    onBack = { screen = null },
                )
                Screen.YearReview -> YearReviewScreen(cards, library.journal, library.people, today, onBack = { screen = null })
                Screen.Moods -> MoodYearScreen(library.journal, today, onBack = { screen = null })
                Screen.AutoBackup -> AutoBackupScreen(onBack = { screen = null })
                Screen.AppLock -> {
                    val lock = remember(context) { AppLockStore(context) }
                    AppLockSettings(lock, onChange = actions.onLockChanged, onBack = { screen = null })
                }
            }
            library.people.firstOrNull { it.uid == personId }?.let { person ->
                PersonScreen(
                    person = person,
                    me = selected,
                    library = library,
                    timelines = timelines,
                    onOpenCard = ::openCard,
                    onShowOnTimeline = {
                        val tagged = storyWith(person, library.cards)
                        // Their own timeline can hold moments that nobody is tagged on here.
                        filter = if (tagged.isEmpty()) CardFilter() else CardFilter(people = setOf(person.uid))
                        val story = tagged.ifEmpty { sharedStory(selected, person, library.cards, library.people, timelines) }
                        (story.firstOrNull { it.timelineId == selected.id } ?: story.firstOrNull())?.let(::showOnTimeline)
                    },
                    onOpenTimeline = {
                        onSelectTimeline(it.id)
                        personId = null
                        screen = Screen.Profile
                    },
                    onShare = if (actions.shares != null) ({ shareWith = person.uid }) else null,
                    onRelation = { actions.onRelation(selected.id, person.uid, it) },
                    onSave = actions.onSavePerson,
                    onDelete = {
                        personId = null
                        actions.onDeletePerson(person.uid)
                    },
                    onBack = { personId = null },
                )
            }
            actions.shares?.let { shares ->
                shareWith?.let { uid ->
                    val person = library.people.firstOrNull { it.uid == uid }
                    if (person != null || uid == EVERYONE) {
                        ShareScreen(
                            person = person,
                            open = selected,
                            timelines = timelines,
                            library = library,
                            today = today,
                            shares = shares,
                            nearby = actions.nearby,
                            locked = locked,
                            onSavePerson = actions.onSavePerson,
                            onBack = { shareWith = null },
                        )
                    }
                }
                reviewing?.let { share ->
                    ReviewShareScreen(
                        share = share,
                        shares = shares,
                        people = library.people,
                        onSavePerson = actions.onSavePerson,
                        onClose = { reviewing = null },
                    )
                }
            }
            entryId?.let { id ->
                val entry = if (id == 0L) {
                    remember { JournalEntry(date = today, prompt = entryPrompt) }
                } else {
                    library.journal.firstOrNull { it.id == id }
                }
                if (entry != null) {
                    key(id) {
                        JournalEditor(
                            initial = entry,
                            onSave = actions.onSaveEntry,
                            onDelete = {
                                actions.onTrashEntry(id)
                                toast(R.string.moved_to_trash)
                            },
                            onToCard = { from ->
                                scope.launch {
                                    draft = actions.onCardDraft(from, selected.id)
                                    addCardOn = from.date.toEpochDay()
                                }
                            },
                            onClose = { entryId = null },
                        )
                    }
                }
            }

            expandedCard?.let { card ->
                key(card.id) {
                    CardSheet(
                        card = card,
                        from = expandedFrom,
                        onDismiss = { expandedCardId = null },
                        onAddHere = {
                            addCardOn = card.anchorDate.toEpochDay()
                            expandedCardId = null
                        },
                        onEdit = {
                            editingCardId = card.id
                            expandedCardId = null
                        },
                        onWeather = if (onTimeline && view.zoomView == ZoomView.Day && card.canHaveWeather) {
                            { onUpdateCard(card.copy(weather = it)) }
                        } else {
                            null
                        },
                        linked = remember(card, library.cards) { linkedCards(card, library.cards) },
                        people = library.people.filter { it.uid in card.people },
                        onOpenCard = ::openCard,
                        onOpenPerson = {
                            expandedCardId = null
                            personId = it.uid
                        },
                        onShowOnTimeline = { showOnTimeline(card) },
                        me = timelines.firstOrNull { it.id == card.timelineId },
                        sender = library.people.firstOrNull { it.profileId != null && it.profileId == card.origin }?.name,
                        onSide = { side ->
                            val others = card.sides.filter { it.profileId != side.profileId }
                            onUpdateCard(card.copy(sides = if (side.isEmpty) others else others + side))
                        },
                        onFavourite = { onUpdateCard(card.copy(favourite = it)) },
                        onDelete = {
                            expandedCardId = null
                            actions.onTrashCard(card.id)
                            toast(R.string.moved_to_trash)
                        },
                    )
                }
            }
        }

        if (showFilter) {
            FilterSheet(
                filter = filter,
                onChange = { filter = it },
                cards = cards + comparedCards.orEmpty().filter { it.occurrence == 0 },
                people = library.people,
                saved = library.savedFilters,
                onSave = actions.onSaveFilter,
                onDelete = actions.onDeleteFilter,
                onDismiss = { showFilter = false },
            )
        }

        if (showBackground) {
            BackgroundSheet(
                timelineId = selected.id,
                plan = plan,
                photos = backgroundPhotos,
                date = view.centerDate,
                actions = backgroundActions,
                onDismiss = { showBackground = false },
            )
        }

        if (showHomes) {
            HomesSheet(
                timeline = selected,
                homes = ownHomes,
                date = view.centerDate,
                onSave = onSaveHome,
                onDelete = onDeleteHome,
                onDismiss = { showHomes = false },
            )
        }
    }
    }

    if (showAddTimeline) {
        AddTimelineDialog(
            today = today,
            onDismiss = { showAddTimeline = false },
            onConfirm = { name, start, kind ->
                onAddTimeline(name, start, kind)
                showAddTimeline = false
            },
        )
    }

    addCardOn?.let { epochDay ->
        AddCardDialog(
            timelineId = selected.id,
            initialDate = LocalDate.ofEpochDay(epochDay),
            draft = draft,
            allCards = library.cards,
            people = library.people,
            onAddPerson = actions.onSavePerson,
            onDismiss = {
                addCardOn = null
                draft = null
            },
            onConfirm = { card ->
                onAddCard(card)
                addCardOn = null
                draft = null
            },
        )
    }

    library.cards.firstOrNull { it.id == editingCardId }?.let { card ->
        AddCardDialog(
            timelineId = card.timelineId,
            initialDate = card.anchorDate,
            existing = card,
            allCards = library.cards,
            people = library.people,
            onAddPerson = actions.onSavePerson,
            onDismiss = { editingCardId = null },
            onConfirm = { updated ->
                onUpdateCard(updated)
                editingCardId = null
            },
        )
    }

    if (pickingCompare) {
        CompareDialog(
            current = selected,
            others = timelines.filter { it.id != selected.id },
            chosen = compared?.id,
            onDismiss = { pickingCompare = false },
            onPick = {
                compareId = it
                pickingCompare = false
                screen = null
                selectedTab = HomeTab.ZoomableTimeline
            },
        )
    }

    if (showExportChooser) {
        ExportDialog(
            currentName = selected.name,
            onDismiss = { showExportChooser = false },
            onExport = { all, password ->
                pendingExportIds = if (all) null else listOf(selected.id)
                pendingPassword = password
                showExportChooser = false
                val name = if (all) "timeline-all" else "timeline-${selected.name}"
                if (password == null) zipLauncher.launch("$name.zip") else protectedLauncher.launch("$name.timeline")
            },
        )
    }

    protectedFile?.takeIf { !locked }?.let { (uri, wrong) ->
        ImportPasswordDialog(wrong, onDismiss = { protectedFile = null }, onOpen = { openBundle(uri, it) })
    }

    importing?.takeIf { !locked }?.let { bundle ->
        ImportPreviewDialog(
            file = bundle.file,
            hasConflict = bundle.file.timelines.any { inFile -> timelines.any { it.id == inFile.id } },
            onDismiss = { importing = null },
            onImport = { conflict ->
                importing = null
                scope.launch {
                    working = true
                    val result = try { actions.onImport(bundle, conflict) } finally { working = false }
                    when (result) {
                        ImportResult.Done -> toast(R.string.import_done)
                        ImportResult.DoneWithoutPhotos -> toast(R.string.bg_missing_import, Toast.LENGTH_LONG)
                        ImportResult.Failed -> toast(R.string.import_not_done, Toast.LENGTH_LONG)
                    }
                }
            },
        )
    }

    if (working && !locked) WorkingDialog()

    if (receiving && !locked) {
        actions.nearby?.let { nearby ->
            NearbyDialog(
                nearby = nearby,
                me = selected,
                share = null,
                onReceived = {
                    receiving = false
                    showShare(it)
                },
                onDismiss = { receiving = false },
            )
        }
    }
}

/** Picks the timeline to put next to the open one (F124). */
@Composable
private fun CompareDialog(
    current: Timeline,
    others: List<Timeline>,
    chosen: String?,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compare_pick, current.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (others.isEmpty()) Text(stringResource(R.string.compare_none))
                others.forEach { other ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected = other.id == chosen, role = Role.RadioButton) { onPick(other.id) }
                            .heightIn(min = 56.dp),
                    ) {
                        RadioButton(selected = other.id == chosen, onClick = null)
                        Text(other.name, Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Preview(name = "Light")
@Composable
private fun LightPreview() {
    val india = IndiaTimeline.timeline()
    TimelineTheme(dark = false) {
        HomeScreen(listOf(india), india, IndiaTimeline.cards(), {}, { _, _, _ -> }, {}, {}, Library(), LibraryActions(), ThemeMode.Light, {})
    }
}

@Preview(name = "Dark")
@Composable
private fun DarkPreview() {
    val india = IndiaTimeline.timeline()
    TimelineTheme(dark = true) {
        HomeScreen(listOf(india), india, IndiaTimeline.cards(), {}, { _, _, _ -> }, {}, {}, Library(), LibraryActions(), ThemeMode.Dark, {})
    }
}
