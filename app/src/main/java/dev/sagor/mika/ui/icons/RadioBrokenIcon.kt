package dev.sagor.mika.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object RadioBrokenIcons {
    val Radio: ImageVector by lazy {
        ImageVector.Builder(
            name = "MikaBrokenRadio",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 14.05f)
                verticalLineTo(17f)
                curveTo(2f, 20f, 4f, 22f, 7f, 22f)
                horizontalLineTo(17f)
                curveTo(20f, 22f, 22f, 20f, 22f, 17f)
                verticalLineTo(10f)
                curveTo(22f, 7f, 20f, 5f, 17f, 5f)
                horizontalLineTo(7f)
                curveTo(4f, 5f, 2f, 7f, 2f, 10f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 5f)
                lineTo(15f, 2f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8.5f, 11f)
                curveTo(9.88f, 11f, 11f, 12.12f, 11f, 13.5f)
                curveTo(11f, 14.88f, 9.88f, 16f, 8.5f, 16f)
                curveTo(7.12f, 16f, 6f, 14.88f, 6f, 13.5f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14.5f, 11f)
                horizontalLineTo(18.5f)
                moveTo(14.5f, 15f)
                horizontalLineTo(16.5f)
            }
        }.build()
    }

    val Signal: ImageVector by lazy {
        ImageVector.Builder(
            name = "MikaBrokenSignal",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 14f)
                verticalLineTo(21f)
                moveTo(8.8f, 15.2f)
                curveTo(7.1f, 13.5f, 7.1f, 10.5f, 8.8f, 8.8f)
                moveTo(15.2f, 8.8f)
                curveTo(16.9f, 10.5f, 16.9f, 13.5f, 15.2f, 15.2f)
                moveTo(5.6f, 18.4f)
                curveTo(2.8f, 15.6f, 2.8f, 8.4f, 5.6f, 5.6f)
                moveTo(18.4f, 5.6f)
                curveTo(21.2f, 8.4f, 21.2f, 15.6f, 18.4f, 18.4f)
                moveTo(12f, 10.5f)
                curveTo(12.83f, 10.5f, 13.5f, 11.17f, 13.5f, 12f)
                curveTo(13.5f, 12.83f, 12.83f, 13.5f, 12f, 13.5f)
                curveTo(11.17f, 13.5f, 10.5f, 12.83f, 10.5f, 12f)
            }
        }.build()
    }
}
