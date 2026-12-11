package com.mcserverone.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Simple line icon of a RAM module (the Material set has no memory-stick glyph). */
internal val RamIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Ram", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
    ).path(
        fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(3f, 7f); lineTo(21f, 7f); lineTo(21f, 16f); lineTo(3f, 16f); close()
        moveTo(7f, 10.5f); lineTo(7f, 12.5f)
        moveTo(12f, 10.5f); lineTo(12f, 12.5f)
        moveTo(17f, 10.5f); lineTo(17f, 12.5f)
        moveTo(6f, 16f); lineTo(6f, 19f)
        moveTo(9.5f, 16f); lineTo(9.5f, 19f)
        moveTo(14.5f, 16f); lineTo(14.5f, 19f)
        moveTo(18f, 16f); lineTo(18f, 19f)
    }.build()
}
