package io.github.lakelight.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import io.github.lakelight.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

val Night = Color(0xFF2B2350)
val NightBar = Color(0xFF1D1738)
val Cream = Color(0xFFFFF6E6)
val Glow = Color(0xFFFFE7B8)
val Ember = Color(0xFFB8400F)

private class Shape(val data: String, val color: Long) {
    val path by lazy { PathParser().parsePathString(data).toPath() }
}

/** A goal's look. The art is original and drawn on a 350 x 120 sheet. */
enum class World(
    @StringRes val label: Int,
    /** The kinds of goal it suits, shown when choosing. */
    @StringRes val subject: Int,
    val background: Color,
    val card: Color,
    val ink: Color,
    val accent: Color,
    private val sky: Color,
    private val shapes: List<Shape>
) {
    WORKSHOP(
        R.string.w_workshop, R.string.w_workshop_for, Color(0xFFF6E7CF), Color(0xFFFFF8EC), Color(0xFF3A2418), Color(0xFFA4480F), Color(0xFFF0C27B),
        listOf(
            Shape("M0 88H350V120H0z", 0xFF8A5A33),
            Shape("M30 40H110V88H30z", 0xFF1F6F6B),
            Shape("M24 40L70 12L116 40z", 0xFFA4480F),
            Shape("M200 88V50h16v38zM230 88V30h16v58zM260 88V62h16v26z", 0xFF6B3F22),
            Shape("M282 34a22 22 0 1 0 44 0a22 22 0 1 0 -44 0", 0xFFFFE7B8)
        )
    ),
    GARDEN(
        R.string.w_garden, R.string.w_garden_for, Color(0xFFE3F1D3), Color(0xFFFBFFF4), Color(0xFF1F3A22), Color(0xFF2F7D3A), Color(0xFFBFE6E0),
        listOf(
            Shape("M0 84Q90 56 180 84T350 78V120H0z", 0xFF6FAE4A),
            Shape("M0 102Q100 82 200 102T350 98V120H0z", 0xFF3F8A3C),
            Shape("M60 92V50h8v42zM250 90V40h8v50z", 0xFF2C5E2E),
            Shape("M44 46a20 20 0 1 0 40 0a20 20 0 1 0 -40 0M230 38a24 24 0 1 0 48 0a24 24 0 1 0 -48 0", 0xFFE8705F),
            Shape("M56 46a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M244 38a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", 0xFFFFD66B)
        )
    ),
    SNOW_GLOBE(
        R.string.w_snow, R.string.w_snow_for, Color(0xFFDCEBF7), Color(0xFFF8FCFF), Color(0xFF152A4A), Color(0xFF1D4E9E), Color(0xFF27477E),
        listOf(
            Shape("M0 96Q90 66 190 94T350 88V120H0z", 0xFFEAF4FF),
            Shape("M70 92V60l26-22l26 22v32z", 0xFFC23B4A),
            Shape("M66 62L96 34l30 28l-6 4l-24-22l-24 22z", 0xFFFFFFFF),
            Shape("M230 96l24-62l24 62zM272 98l18-46l18 46z", 0xFF2E7D6B),
            Shape("M30 24h5v5h-5zM150 18h5v5h-5zM182 52h5v5h-5zM320 26h5v5h-5zM214 14h5v5h-5zM48 64h5v5h-5zM88 74h14v18H88z", 0xFFFFE9A8)
        )
    ),
    LIBRARY(
        R.string.w_library, R.string.w_library_for, Color(0xFFF1E4D4), Color(0xFFFFF9F0), Color(0xFF35221A), Color(0xFF8C2F39), Color(0xFF4A2E2A),
        listOf(
            Shape("M0 96H350V120H0z", 0xFF2E1C18),
            Shape("M20 96V34h12v62zM48 96V28h14v68zM108 96V44h10v52zM236 96V30h14v66zM296 96V40h12v56z", 0xFFC94F4F),
            Shape("M34 96V46h12v50zM80 96V38h12v58zM252 96V48h10v48zM312 96V28h16v68z", 0xFF3F8F8A),
            Shape("M64 96V52h14v44zM94 96V30h12v66zM264 96V36h14v60zM282 96V54h12v42z", 0xFFE3B04B),
            Shape("M146 96V70h58v26zM165 70c-14-24 5-44 10-50c5 6 24 26 10 50z", 0xFFFFE7B8)
        )
    ),
    ART_STUDIO(
        R.string.w_art, R.string.w_art_for, Color(0xFFF7E6F0), Color(0xFFFFF9FC), Color(0xFF3B1F3A), Color(0xFF93307A), Color(0xFFF3D9E8),
        listOf(
            Shape("M0 98H350V120H0z", 0xFFB98C6A),
            Shape("M60 98l30-82h8l30 82h-9l-25-68l-25 68z", 0xFF6B4630),
            Shape("M62 24h64v48H62z", 0xFFFFFFFF),
            Shape("M72 62q14-34 26-14t22-16v30H72zM230 60a22 22 0 1 0 44 0a22 22 0 1 0 -44 0", 0xFF4E86C6),
            Shape("M282 42a14 14 0 1 0 28 0a14 14 0 1 0 -28 0M204 36a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M290 80a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", 0xFFE8705F)
        )
    ),
    MUSIC_ROOM(
        R.string.w_music, R.string.w_music_for, Color(0xFFE9E2F8), Color(0xFFFBF9FF), Color(0xFF261A45), Color(0xFF5B3CA8), Color(0xFF3B2A66),
        listOf(
            Shape("M0 90H350V120H0z", 0xFF1F153A),
            Shape("M30 90h150v22H30z", 0xFFF7F3E8),
            Shape("M48 90h8v13h-8zM66 90h8v13h-8zM96 90h8v13h-8zM114 90h8v13h-8zM132 90h8v13h-8zM162 90h8v13h-8z", 0xFF1F153A),
            Shape("M228 70a12 9 0 1 0 24 0a12 9 0 1 0 -24 0M248 70V28h4v42zM276 56a12 9 0 1 0 24 0a12 9 0 1 0 -24 0M296 56V16h4v40z", 0xFFFFD66B),
            Shape("M248 28l52-14v10l-52 14zM120 40a8 6 0 1 0 16 0a8 6 0 1 0 -16 0M133 40V14h3v26z", 0xFFE8705F)
        )
    ),
    TRAIL(
        R.string.w_trail, R.string.w_trail_for, Color(0xFFE4EEE9), Color(0xFFF8FDFA), Color(0xFF14332B), Color(0xFF1B6B52), Color(0xFFA9D4EA),
        listOf(
            Shape("M0 100L90 30L160 100zM120 100L220 16L330 100z", 0xFF6D7F8C),
            Shape("M70 46L90 30l20 20l-12-5l-8 8l-8-8zM196 36l24-20l26 21l-14-4l-12 10l-10-9z", 0xFFFFFFFF),
            Shape("M0 96Q90 78 180 96T350 90V120H0z", 0xFF3F7D4E),
            Shape("M150 120q40-18 20-24t30-14l8 2q-36 10-14 16t-14 20z", 0xFFE8D2A0),
            Shape("M286 36a16 16 0 1 0 32 0a16 16 0 1 0 -32 0", 0xFFFFD66B)
        )
    ),
    KITCHEN(
        R.string.w_kitchen, R.string.w_kitchen_for, Color(0xFFFBEBDD), Color(0xFFFFFAF5), Color(0xFF45231A), Color(0xFFB23A1E), Color(0xFFF6CFA8),
        listOf(
            Shape("M0 90H350V120H0z", 0xFF9A6240),
            Shape("M44 90V58h76v32zM36 58h92v8H36zM72 58v-8h20v8z", 0xFFB23A1E),
            Shape("M66 42q-10-10 0-20t0-18h6q10 10 0 20t0 18zM92 42q-10-10 0-20t0-18h6q10 10 0 20t0 18z", 0xFFFFFFFF),
            Shape("M210 90a20 20 0 1 0 40 0zM262 90V50q8-12 16 0v40z", 0xFF2E7D6B),
            Shape("M215 74a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M232 72a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M298 76a14 14 0 1 0 28 0a14 14 0 1 0 -28 0", 0xFFF2A91E)
        )
    ),
    OBSERVATORY(
        R.string.w_observatory, R.string.w_observatory_for, Color(0xFFDFE3F4), Color(0xFFF8F9FF), Color(0xFF15183A), Color(0xFF33409A), Color(0xFF141A44),
        listOf(
            Shape("M0 100Q100 80 200 100T350 96V120H0z", 0xFF2C3566),
            Shape("M50 100V66a34 34 0 0 1 68 0v34z", 0xFFC9D1EA),
            Shape("M82 52l44-30l8 12l-44 30z", 0xFFE8705F),
            Shape("M250 40a20 20 0 1 0 40 0a20 20 0 1 0 -40 0M232 48q38 8 76-18l3 5q-38 28-79 19z", 0xFFF2C46B),
            Shape("M20 20h4v4h-4zM150 30h5v5h-5zM190 12h3v3h-3zM210 70h4v4h-4zM320 66h5v5h-5zM330 16h3v3h-3zM164 68h3v3h-3z", 0xFFFFF6D8)
        )
    ),
    DEEP_SEA(
        R.string.w_sea, R.string.w_sea_for, Color(0xFFDCF0F2), Color(0xFFF7FDFD), Color(0xFF0E3138), Color(0xFF0E6470), Color(0xFF12596B),
        listOf(
            Shape("M0 102Q60 88 130 104T350 96V120H0z", 0xFFE3C98E),
            Shape("M30 106q-14-30 2-44t0-34q22 18 6 36t4 42zM300 104q-12-24 2-36t0-28q20 16 6 30t2 34z", 0xFF2E9B76),
            Shape("M150 52q30-28 62 0q-32 28-62 0zM212 52l22-18v36z", 0xFFF29A4A),
            Shape("M165 48a4 4 0 1 0 8 0a4 4 0 1 0 -8 0", 0xFF0E3138),
            Shape("M80 40a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M96 22a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M260 26a5 5 0 1 0 10 0a5 5 0 1 0 -10 0", 0xFFBFEAF0)
        )
    ),
    VOYAGE(
        R.string.w_voyage, R.string.w_voyage_for, Color(0xFFE1EDF8), Color(0xFFF9FCFF), Color(0xFF132D45), Color(0xFF175E8C), Color(0xFFF7C9A0),
        listOf(
            Shape("M250 46a24 24 0 1 0 48 0a24 24 0 1 0 -48 0", 0xFFFFF0C2),
            Shape("M112 22l44 54h-44zM104 34L74 76h30z", 0xFFFFFFFF),
            Shape("M106 14h4v66h-4zM60 80h110l-18 20H78z", 0xFF7A3E2B),
            Shape("M0 90q22-10 44 0t44 0t44 0t44 0t44 0t44 0t44 0t46 0V120H0z", 0xFF2F77A8),
            Shape("M0 104q22-10 44 0t44 0t44 0t44 0t44 0t44 0t44 0t46 0V120H0z", 0xFF1D547E)
        )
    ),
    CLOCKWORK(
        R.string.w_clockwork, R.string.w_clockwork_for, Color(0xFFF3EAD3), Color(0xFFFFFBF0), Color(0xFF33270F), Color(0xFF7D5A0B), Color(0xFF4B3A24),
        listOf(
            Shape("M0 100H350V120H0z", 0xFF2F2416),
            Shape("M50 56a34 34 0 1 0 68 0a34 34 0 1 0 -68 0", 0xFFD8A941),
            Shape("M82 28h4v30l20 12l-2 4l-22-13z", 0xFF33270F),
            Shape("M226 100V88h24v12zM226 86V74h24v12zM226 72V60h24v12zM258 100V88h24v12zM258 86V74h24v12zM290 100V88h24v12z", 0xFFF2C75C),
            Shape("M150 34l8-3l1-9h10l1 9l8 3l7-6l7 7l-6 7l3 8l9 1v10l-9 1l-3 8l6 7l-7 7l-7-6l-8 3l-1 9h-10l-1-9l-8-3l-7 6l-7-7l6-7l-3-8l-9-1V51l9-1l3-8l-6-7l7-7zM155 56a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", 0xFFB5873A)
        )
    );

    /** Fills the space, cropping the sheet rather than stretching it. */
    @Composable
    fun Scene(modifier: Modifier) {
        Canvas(modifier.clipToBounds()) {
            drawRect(sky)
            val factor = maxOf(size.width / 350f, size.height / 120f)
            val left = (size.width - 350f * factor) / 2f
            val top = size.height - 120f * factor
            drawContext.transform.translate(left, top)
            scale(factor, factor, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                shapes.forEach { drawPath(it.path, Color(it.color)) }
            }
            drawContext.transform.translate(-left, -top)
        }
    }

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: WORKSHOP
    }
}
