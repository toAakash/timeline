package io.github.toaakash.timeline.timeline

/** The cards linked with [card]. A link works both ways, whichever of the two holds it (F75). */
fun linkedCards(card: Card, all: List<Card>): List<Card> =
    all.filter { it.uid.isNotEmpty() && it.id != card.id && (it.uid in card.links || card.uid in it.links) }
        .sortedBy { it.start.date }

/**
 * The other cards that must change for [card] to end up linked with exactly the cards in its own
 * list: those that hold a link to it which the user has taken off.
 */
fun cardsToUnlink(card: Card, all: List<Card>): List<Card> =
    all.filter { it.id != card.id && card.uid in it.links && it.uid !in card.links }
        .map { it.copy(links = it.links - card.uid) }
