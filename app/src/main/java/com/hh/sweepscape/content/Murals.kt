package com.hh.sweepscape.content

import androidx.compose.ui.graphics.Color

data class Palette(val horizon:Color,val ink:Color,val trim:Color,val light:Color)
val Realm.colors get()=when(this) {
    Realm.ASTRAL -> Palette(Color(0xFFB6CADD),Color(0xFF23304B),Color(0xFF427CA3),Color(0xFFFFE29C))
    Realm.VILLA -> Palette(Color(0xFFFFDEBC),Color(0xFF714A3B),Color(0xFFB68760),Color(0xFFFFEBBB))
    Realm.NEON -> Palette(Color(0xFFFF407D),Color(0xFF170E34),Color(0xFFAB3AFF),Color(0xFF40FFEB))
    Realm.GROVE -> Palette(Color(0xFFFFECB7),Color(0xFF173E39),Color(0xFF789748),Color(0xFFFFDF95))
}
