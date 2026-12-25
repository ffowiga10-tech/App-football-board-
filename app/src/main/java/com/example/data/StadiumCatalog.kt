package com.example.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.BrassGold

data class StadiumSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    @DrawableRes val backdropResId: Int,
    val coinCost: Int,
    val adUnlocksRequired: Int?, // null = coins only
    val previewAccent: Color,
    val palette: BoardPalette
)

object StadiumCatalog {
    const val STARTER_ID = "classic_club"

    val all: List<StadiumSpec> = listOf(
        StadiumSpec(
            id = STARTER_ID,
            name = "Classic Club",
            subtitle = "Maple cabinet & glossy red rails",
            backdropResId = R.drawable.img_table_backdrop_1798200633872,
            coinCost = 0,
            adUnlocksRequired = null,
            previewAccent = Color(0xFFD9262B),
            palette = BoardTheme.CLASSIC.toPalette()
        ),
        StadiumSpec(
            id = "sunset_rooftop",
            name = "Sunset Rooftop",
            subtitle = "Golden skyline & warm amber turf",
            backdropResId = R.drawable.img_stadium_rooftop_1798212199717,
            coinCost = 3,
            adUnlocksRequired = 2,
            previewAccent = Color(0xFFE07A3A),
            palette = BoardPalette(
                turfLight = Color(0xFF398C47),
                turfDark = Color(0xFF2B7339),
                turfApron = Color(0xFF1D4F27),
                chalkLine = Color(0xFFFFF4DE),
                frameTop = Color(0xFFC2582B),
                frameTopHighlight = Color(0xFFF08A54),
                frameSideLeft = Color(0xFF944423),
                frameSideRight = Color(0xFF6B2F17),
                frameSideFront = Color(0xFFAD552E),
                frameInnerWall = Color(0xFF8C4626),
                cornerBrass = Color(0xFFF6C66A),
                legColor = Color(0xFF2B221D),
                netColor = Color(0xE0FFF4DE),
                postColor = Color(0xFFFFF7E8),
                homePrimary = Color(0xFFE03E36),
                homeLight = Color(0xFFFF726B),
                homeDark = Color(0xFF8C1C17),
                awayPrimary = Color(0xFF1E64A8),
                awayLight = Color(0xFF539BE0),
                awayDark = Color(0xFF0E3861),
                accentGold = Color(0xFFFFC857),
                showLegs = true,
                isFoosballClassic = true
            )
        ),
        StadiumSpec(
            id = "night_floodlight",
            name = "Night Floodlight",
            subtitle = "Packed arena & cobalt steel trim",
            backdropResId = R.drawable.img_stadium_night_1798212198589,
            coinCost = 6,
            adUnlocksRequired = 4,
            previewAccent = Color(0xFF3A8DFF),
            palette = BoardPalette(
                turfLight = Color(0xFF1F7D56),
                turfDark = Color(0xFF166142),
                turfApron = Color(0xFF0E402B),
                chalkLine = Color(0xFFEAF7FF),
                frameTop = Color(0xFF1F4B85),
                frameTopHighlight = Color(0xFF4F93E8),
                frameSideLeft = Color(0xFF1C2D42),
                frameSideRight = Color(0xFF121D2B),
                frameSideFront = Color(0xFF22364F),
                frameInnerWall = Color(0xFF1B334D),
                cornerBrass = Color(0xFFD9E6F2),
                legColor = Color(0xFF111720),
                netColor = Color(0xE0E6F3FF),
                postColor = Color(0xFFF2F8FF),
                homePrimary = Color(0xFFE63946),
                homeLight = Color(0xFFFF6B76),
                homeDark = Color(0xFF911822),
                awayPrimary = Color(0xFF2B88F0),
                awayLight = Color(0xFF6BB2FF),
                awayDark = Color(0xFF124580),
                accentGold = Color(0xFF7FD4FF),
                showLegs = true,
                isFoosballClassic = true
            )
        ),
        StadiumSpec(
            id = "marble_championship",
            name = "Marble Hall",
            subtitle = "Grand ivory marble & royal brass",
            backdropResId = R.drawable.img_stadium_marble_1798212200174,
            coinCost = 10,
            adUnlocksRequired = null,
            previewAccent = BrassGold,
            palette = BoardPalette(
                turfLight = Color(0xFF2D8F59),
                turfDark = Color(0xFF227347),
                turfApron = Color(0xFF175232),
                chalkLine = Color(0xFFFFFAF0),
                frameTop = Color(0xFFD9CCB8),
                frameTopHighlight = Color(0xFFF5EFE4),
                frameSideLeft = Color(0xFFC2B299),
                frameSideRight = Color(0xFF9E8E76),
                frameSideFront = Color(0xFFD1C3AD),
                frameInnerWall = Color(0xFFB5A48A),
                cornerBrass = Color(0xFFE6BE60),
                legColor = Color(0xFF332D24),
                netColor = Color(0xE5FFF9ED),
                postColor = Color(0xFFFFFDF7),
                homePrimary = Color(0xFFC82832),
                homeLight = Color(0xFFED5861),
                homeDark = Color(0xFF7D1118),
                awayPrimary = Color(0xFF1C4E96),
                awayLight = Color(0xFF4A7EC7),
                awayDark = Color(0xFF0E2C59),
                accentGold = Color(0xFFF2C864),
                showLegs = true,
                isFoosballClassic = true
            )
        ),
        StadiumSpec(
            id = "neon_cyber",
            name = "Neon Cyber Pitch",
            subtitle = "Electric cyan & magenta arena",
            backdropResId = R.drawable.img_stadium_neon_1798212200146,
            coinCost = 15,
            adUnlocksRequired = null,
            previewAccent = Color(0xFF22E6FF),
            palette = BoardPalette(
                turfLight = Color(0xFF123E4B),
                turfDark = Color(0xFF0C2D38),
                turfApron = Color(0xFF081F26),
                chalkLine = Color(0xFF5CF2FF),
                frameTop = Color(0xFF1B1629),
                frameTopHighlight = Color(0xFFFF4ED6),
                frameSideLeft = Color(0xFF141824),
                frameSideRight = Color(0xFF0D101A),
                frameSideFront = Color(0xFF181C2B),
                frameInnerWall = Color(0xFF1A2A3B),
                cornerBrass = Color(0xFF34F0FF),
                legColor = Color(0xFF090B12),
                netColor = Color(0xCC6AF7FF),
                postColor = Color(0xFFE5FEFF),
                homePrimary = Color(0xFFFF369B),
                homeLight = Color(0xFFFF7EC0),
                homeDark = Color(0xFF9C1258),
                awayPrimary = Color(0xFF18C8F5),
                awayLight = Color(0xFF6FE2FF),
                awayDark = Color(0xFF0B6F8C),
                accentGold = Color(0xFF3FF6FF),
                showLegs = true,
                isFoosballClassic = true
            )
        )
    )

    val validIds: Set<String> = all.map { it.id }.toSet()

    fun byId(id: String?): StadiumSpec =
        all.firstOrNull { it.id == id } ?: all.first()

    fun resolvePalette(stadiumId: String?, selectedTheme: BoardTheme): BoardPalette {
        val spec = byId(stadiumId)
        return if (spec.id == STARTER_ID) selectedTheme.toPalette() else spec.palette
    }
}
