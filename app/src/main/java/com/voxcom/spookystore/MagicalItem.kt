package com.voxcom.spookystore

/**
 * Definition of every object on the shelf. It holds no drawing code, so emoji can later be
 * replaced with custom artwork (for example by adding a drawable id) without touching game logic.
 *
 * @param copies how many of this item are on the shelf; all copies together must total 25.
 * @param fallbackEmoji used on devices whose font has no glyph for [emoji].
 * @param tint ARGB colour of the cell behind the item, to help tell kinds apart.
 */
enum class MagicalItem(
    val emoji: String,
    val copies: Int,
    val tint: Long,
    val fallbackEmoji: String = emoji,
) {
    // The test tube only exists from Android 9, so older phones show the alembic instead.
    POTION("\uD83E\uDDEA", 2, 0xFFCDE7D8, fallbackEmoji = "\u2697\uFE0F"),
    MUSHROOM("\uD83C\uDF44", 3, 0xFFF3CFC6),
    CRYSTAL("\uD83D\uDC8E", 4, 0xFFC9DFF2),
    SKULL("\uD83D\uDC80", 2, 0xFFD9D3DF),
    CANDLE("\uD83D\uDD6F\uFE0F", 3, 0xFFF6E3A8),
    SPELLBOOK("\uD83D\uDCD6", 4, 0xFFD9BFA3),
    FROG("\uD83D\uDC38", 3, 0xFFF1C9E0),
    HERB("\uD83C\uDF3F", 4, 0xFFE4E9B8),
}
