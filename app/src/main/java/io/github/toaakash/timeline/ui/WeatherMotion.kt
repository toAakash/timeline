package io.github.toaakash.timeline.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.toaakash.timeline.timeline.WeatherLevels
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * The weather's clock and its current strength. Changing weather eases each effect in or out (F64).
 * Drawing code reads [seconds], so each frame redraws the effects without recomposing the screen.
 */
@Stable
class WeatherMotion {
    var seconds by mutableFloatStateOf(0f)
        private set
    var levels: WeatherLevels = WeatherLevels.None
        private set

    /** False while weather is switched off or paused, when nothing should be drawn (N17–N19). */
    var running by mutableStateOf(false)
        internal set

    fun step(elapsed: Float, target: WeatherLevels) {
        val dt = elapsed.coerceIn(0f, MAX_STEP)
        val ease = 1f - exp(-dt * EASE_PER_SECOND)
        levels = levels.towards(target, ease)
        seconds += dt
    }

    /** Whether the weather stands still only because the phone's animations are off (N18). */
    var heldByPhone by mutableStateOf(false)
        internal set

    internal fun stop() {
        running = false
        levels = WeatherLevels.None
    }

    private companion object {
        const val MAX_STEP = 0.05f
        const val EASE_PER_SECOND = 2.2f
    }
}

internal fun WeatherLevels.towards(target: WeatherLevels, amount: Float): WeatherLevels {
    if (this == target) return this
    fun ease(from: Float, to: Float): Float =
        if (abs(to - from) < 0.005f) to else from + (to - from) * amount
    return WeatherLevels(
        rain = ease(rain, target.rain),
        snow = ease(snow, target.snow),
        petals = ease(petals, target.petals),
        leaves = ease(leaves, target.leaves),
        fog = ease(fog, target.fog),
        clouds = ease(clouds, target.clouds),
        dust = ease(dust, target.dust),
        sun = ease(sun, target.sun),
        lightning = ease(lightning, target.lightning),
        wind = ease(wind, target.wind),
    )
}

/**
 * Runs the weather towards [target]. It stops while the app is not in front and when the user turned
 * moving weather off. It also stops when the phone's animations are off, unless the user chose to play it
 * [anyway]. Battery saver only makes it draw fewer frames (N17–N19).
 */
@Composable
fun rememberWeatherMotion(target: WeatherLevels, enabled: Boolean, anyway: Boolean = false): WeatherMotion {
    val motion = remember { WeatherMotion() }
    val animationsOff = rememberAnimationsOff()
    val held = animationsOff && !anyway
    val allowed = enabled && !held
    val saving by rememberUpdatedState(rememberBatterySaver())
    SideEffect { motion.heldByPhone = enabled && held }
    val latest by rememberUpdatedState(target)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(allowed, lifecycle) {
        if (!allowed) {
            motion.stop()
            return@LaunchedEffect
        }
        motion.running = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (true) {
                if (latest == WeatherLevels.None && motion.levels == WeatherLevels.None) {
                    // Nothing to draw, so let the screen rest until there is.
                    snapshotFlow { latest }.first { it != WeatherLevels.None }
                    last = 0L
                }
                withFrameNanos { now ->
                    motion.step(if (last == 0L) 0f else (now - last) / 1e9f, latest)
                    last = now
                }
                if (saving) delay(SAVER_PAUSE_MILLIS)
            }
        }
    }
    return motion
}

/** Time off between frames in battery saver, for about 30 frames a second. */
private const val SAVER_PAUSE_MILLIS = 20L

/** Whether the phone's "remove animations" setting is on (N18). */
@Composable
internal fun rememberAnimationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var off by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                off = read()
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return off
}

@Composable
private fun rememberBatterySaver(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var saving by remember { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                saving = power?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saving
}

/** Keeps the user's choice to show moving weather (N19). */
class MovingWeatherStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Boolean = preferences.getBoolean(KEY, true)

    fun save(on: Boolean) = preferences.edit { putBoolean(KEY, on) }

    /** Whether weather plays even when the phone's animations are off. */
    fun loadAnyway(): Boolean = preferences.getBoolean(ANYWAY, false)

    fun saveAnyway(on: Boolean) = preferences.edit { putBoolean(ANYWAY, on) }

    private companion object {
        const val KEY = "moving_weather"
        const val ANYWAY = "moving_weather_anyway"
    }
}
