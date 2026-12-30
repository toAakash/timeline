package io.github.toaakash.timeline

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.lock.shouldLock
import io.github.toaakash.timeline.ui.BackgroundActions
import io.github.toaakash.timeline.ui.HomeScreen
import io.github.toaakash.timeline.ui.LaunchRequest
import io.github.toaakash.timeline.ui.LibraryActions
import io.github.toaakash.timeline.ui.LockScreen
import io.github.toaakash.timeline.ui.MovingWeatherStore
import io.github.toaakash.timeline.ui.ThemeModeStore
import io.github.toaakash.timeline.ui.TimelineTheme
import io.github.toaakash.timeline.ui.isDark
import io.github.toaakash.timeline.widget.MemoryWidget
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var lock: AppLockStore

    /** Whether the app was unlocked since it started. Until then its screens don't exist. */
    private var opened by mutableStateOf(false)
    private var locked by mutableStateOf(false)
    private var hiddenAt: Long? = null
    private var request by mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lock = AppLockStore(this)
        hideFromRecents()
        // A rotation stays unlocked. A process that was gone for a while does not.
        hiddenAt = savedInstanceState?.getLong(HIDDEN_AT)?.takeIf { it > 0L }
        val stillOpen = savedInstanceState?.getBoolean(UNLOCKED) == true &&
            hiddenAt?.let { SystemClock.elapsedRealtime() >= it } != false &&
            !shouldLock(hiddenAt, SystemClock.elapsedRealtime())
        opened = !lock.isOn || stillOpen
        // The intent is still there after a rotation, but it has been acted on.
        if (savedInstanceState == null) request = requestIn(intent)
        val themeModeStore = ThemeModeStore(this)
        val movingWeatherStore = MovingWeatherStore(this)
        setContent {
            var themeMode by remember { mutableStateOf(themeModeStore.load()) }
            var movingWeather by remember { mutableStateOf(movingWeatherStore.load()) }
            val viewModel: TimelineViewModel = viewModel(factory = TimelineViewModel.factory(applicationContext))
            val timelines by viewModel.timelines.collectAsStateWithLifecycle()
            val selected by viewModel.selected.collectAsStateWithLifecycle()
            val cards by viewModel.cards.collectAsStateWithLifecycle()
            val homes by viewModel.homes.collectAsStateWithLifecycle()
            val ranges by viewModel.backgroundRanges.collectAsStateWithLifecycle()
            val photos by viewModel.backgroundPhotos.collectAsStateWithLifecycle()

            val library by viewModel.library.collectAsStateWithLifecycle()

            TimelineTheme(themeMode.isDark()) {
                // Nothing of the app is drawn before the first unlock.
                if (!opened) {
                    LockScreen(lock, onUnlock = ::unlock)
                    return@TimelineTheme
                }
                val current = selected
                val loadedPhotos = photos
                if (current != null && loadedPhotos != null) {
                    HomeScreen(
                        timelines = timelines,
                        selected = current,
                        cards = cards,
                        onSelectTimeline = viewModel::selectTimeline,
                        onAddTimeline = { name, start, kind -> viewModel.addTimeline(name, start, kind) },
                        onAddCard = { card -> viewModel.addCard(card) },
                        onUpdateCard = { card -> viewModel.updateCard(card) },
                        library = library,
                        actions = remember(viewModel) { actionsOf(viewModel) },
                        themeMode = themeMode,
                        onThemeModeChange = {
                            themeMode = it
                            themeModeStore.save(it)
                        },
                        homes = homes,
                        onSaveHome = { viewModel.saveHome(it) },
                        onDeleteHome = { viewModel.deleteHome(it) },
                        backgroundRanges = ranges,
                        backgroundPhotos = loadedPhotos,
                        backgroundActions = BackgroundActions(
                            onMode = { viewModel.setBackgroundMode(current.id, it) },
                            onMain = { viewModel.setBackground(current.id, it) },
                            onSaveRange = { viewModel.saveBackgroundRange(it) },
                            onDeleteRange = { viewModel.deleteBackgroundRange(it) },
                            onPhotoAdded = { viewModel.addBackgroundPhoto(it) },
                            onPhotoRemoved = { viewModel.removeBackgroundPhoto(it) },
                        ),
                        movingWeather = movingWeather,
                        onMovingWeatherChange = {
                            movingWeather = it
                            movingWeatherStore.save(it)
                        },
                        onDarkBars = ::matchSystemBars,
                        request = request,
                        onRequestDone = { request = null },
                        locked = locked,
                    )
                }
                if (locked) {
                    // A window of its own, so that it also covers open dialogs. What was open stays as it was.
                    Dialog(
                        onDismissRequest = { moveTaskToBack(true) },
                        properties = DialogProperties(
                            dismissOnClickOutside = false,
                            usePlatformDefaultWidth = false,
                            decorFitsSystemWindows = false,
                        ),
                    ) { LockScreen(lock, onUnlock = ::unlock) }
                }
            }
        }
    }

    private fun actionsOf(viewModel: TimelineViewModel) = LibraryActions(
        shares = AppServices.get(applicationContext).shares,
        nearby = AppServices.get(applicationContext).nearby,
        onTrashCard = { viewModel.trashCard(it) },
        onRestoreCard = { viewModel.restoreCard(it) },
        onDeleteCard = { viewModel.deleteCard(it) },
        onSaveEntry = { viewModel.saveEntry(it) },
        onTrashEntry = { viewModel.trashEntry(it) },
        onRestoreEntry = { viewModel.restoreEntry(it) },
        onDeleteEntry = { viewModel.deleteEntry(it) },
        onEmptyTrash = { viewModel.emptyTrash() },
        onSaveProfile = { viewModel.saveProfile(it) },
        onRelation = { timelineId, person, relation -> viewModel.setRelation(timelineId, person, relation) },
        onSavePerson = { viewModel.savePerson(it) },
        onDeletePerson = { viewModel.deletePerson(it) },
        onSaveFilter = { viewModel.saveFilter(it) },
        onDeleteFilter = { viewModel.deleteFilter(it) },
        onCardDraft = viewModel::cardDraft,
        onExport = viewModel::export,
        onOpenBundle = viewModel::openBundle,
        onImport = viewModel::importBundle,
        onLockChanged = {
            hideFromRecents()
            lifecycleScope.launch { MemoryWidget.update(applicationContext) }
        },
    )

    private fun unlock() {
        opened = true
        locked = false
        hiddenAt = null
    }

    /** With the lock on, screenshots and the list of recent apps show nothing either (F109). */
    private fun hideFromRecents() {
        if (lock.isOn) window.addFlags(FLAG_SECURE) else window.clearFlags(FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        if (lock.isOn && shouldLock(hiddenAt, SystemClock.elapsedRealtime())) locked = true
        if (!locked) hiddenAt = null
    }

    override fun onStop() {
        super.onStop()
        // While it is locked, the time that already counts must not start over.
        if (!locked) hiddenAt = SystemClock.elapsedRealtime()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(UNLOCKED, opened && !locked)
        // Before Android 9 this runs ahead of onStop, when the time isn't noted yet.
        outState.putLong(HIDDEN_AT, hiddenAt ?: SystemClock.elapsedRealtime())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = requestIn(intent)
    }

    /** Keeps the status and navigation bar icons readable over the photo, or when the app overrides the phone's mode. */
    private fun matchSystemBars(dark: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
    )

    companion object {
        /** Shown behind the navigation buttons on versions that need it. */
        private val LIGHT_SCRIM = Color.argb(0xe6, 0xff, 0xff, 0xff)
        private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

        private const val UNLOCKED = "unlocked"
        private const val HIDDEN_AT = "hidden_at"
        private const val ACTION_ADD = "io.github.toaakash.timeline.ADD_CARD"
        private const val ACTION_OPEN = "io.github.toaakash.timeline.OPEN_CARD"
        private const val EXTRA_CARD = "card"
        private const val ACTION_PERSON = "io.github.toaakash.timeline.OPEN_PERSON"
        private const val EXTRA_PERSON = "person"

        fun open(context: Context): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        /** Opens the app on a new card, for the widget. */
        fun addCard(context: Context): Intent = open(context).setAction(ACTION_ADD)

        /** Opens the app on one card, for reminders and the widget. */
        fun openCard(context: Context, id: Long): Intent =
            // The address keeps the intents of two cards apart, because Android ignores extras there.
            open(context).setAction(ACTION_OPEN).setData("timeline:card/$id".toUri()).putExtra(EXTRA_CARD, id)

        /** Opens the app on what can be shared with a person, for the reminder to share. */
        fun openPerson(context: Context, uid: String): Intent =
            open(context).setAction(ACTION_PERSON).setData("timeline:person/$uid".toUri()).putExtra(EXTRA_PERSON, uid)

        private fun requestIn(intent: Intent?): LaunchRequest? = when (intent?.action) {
            ACTION_ADD -> LaunchRequest.AddCard
            ACTION_OPEN -> LaunchRequest.OpenCard(intent.getLongExtra(EXTRA_CARD, 0L))
            Intent.ACTION_VIEW -> intent.data?.let(LaunchRequest::OpenShare)
            ACTION_PERSON -> intent.getStringExtra(EXTRA_PERSON)?.let(LaunchRequest::SharePerson)
            else -> null
        }
    }
}
