package io.github.toaakash.timeline.timeline

import androidx.annotation.StringRes
import io.github.toaakash.timeline.R

/**
 * The preset colour themes a card can wear (F41). About eight options, each with a name so the
 * colour is never the only signal (F42, N14). The actual light/dark colours are resolved in the
 * UI layer, keeping this model free of any framework types.
 */
enum class CardColor(@param:StringRes val label: Int) {
    Default(R.string.color_default),
    Red(R.string.color_red),
    Orange(R.string.color_orange),
    Green(R.string.color_green),
    Teal(R.string.color_teal),
    Blue(R.string.color_blue),
    Purple(R.string.color_purple),
    Pink(R.string.color_pink),
}
