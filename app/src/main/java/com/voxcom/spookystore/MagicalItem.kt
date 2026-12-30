package com.voxcom.spookystore

/**
 * Definition of every object on the shelf.
 *
 * @param copies how many of this item are on the shelf; all copies together must total 25.
 * @param tint ARGB colour of the cell behind the item, to help tell kinds apart.
 * @param images artwork for this kind; copies on the shelf take turns using them.
 */
enum class MagicalItem(val copies: Int, val tint: Long, val images: IntArray) {
    POTION(2, 0xFFCDE7D8, intArrayOf(R.drawable.p1, R.drawable.p2)),
    MUSHROOM(3, 0xFFF3CFC6, intArrayOf(R.drawable.m1, R.drawable.m2, R.drawable.m3, R.drawable.m4)),
    CRYSTAL(4, 0xFFC9DFF2, intArrayOf(R.drawable.cr1, R.drawable.cr2, R.drawable.cr3, R.drawable.cr4)),
    SKULL(2, 0xFFD9D3DF, intArrayOf(R.drawable.s1, R.drawable.s2)),
    CANDLE(3, 0xFFF6E3A8, intArrayOf(R.drawable.cd1, R.drawable.cd2, R.drawable.cd3)),
    SPELLBOOK(4, 0xFFD9BFA3, intArrayOf(R.drawable.b1, R.drawable.b2, R.drawable.b3, R.drawable.b4)),
    FROG(3, 0xFFF1C9E0, intArrayOf(R.drawable.f1, R.drawable.f2, R.drawable.f3)),
    HERB(4, 0xFFE4E9B8, intArrayOf(R.drawable.l1, R.drawable.l2, R.drawable.l3)),
}