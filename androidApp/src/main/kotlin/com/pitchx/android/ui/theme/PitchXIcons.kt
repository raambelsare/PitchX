package com.pitchx.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object PitchXIcons {
    private val strokeFill = SolidColor(Color.Black)

    val Home: ImageVector by lazy {
        ImageVector.Builder("Home", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(10f, 20f); verticalLineTo(14f); horizontalLineTo(14f); verticalLineTo(20f)
                horizontalLineTo(19f); verticalLineTo(12f); horizontalLineTo(22f); lineTo(12f, 3f)
                lineTo(2f, 12f); horizontalLineTo(5f); verticalLineTo(20f); close()
            }
        }.build()
    }

    val CricketMatch: ImageVector by lazy {
        ImageVector.Builder("CricketMatch", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill, pathFillType = PathFillType.EvenOdd) {
                // Bold filled stadium silhouette (x=2..22, y=4..20, rx=3) matching sportscourt.fill
                moveTo(5f, 4f); horizontalLineTo(19f)
                curveTo(20.66f, 4f, 22f, 5.34f, 22f, 7f); verticalLineTo(17f)
                curveTo(22f, 18.66f, 20.66f, 20f, 19f, 20f); horizontalLineTo(5f)
                curveTo(3.34f, 20f, 2f, 18.66f, 2f, 17f); verticalLineTo(7f)
                curveTo(2f, 5.34f, 3.34f, 4f, 5f, 4f); close()
                // Top & bottom center divider cutouts (disjoint from center ring)
                moveTo(11.35f, 4.7f); horizontalLineTo(12.65f); verticalLineTo(9.1f); horizontalLineTo(11.35f); close()
                moveTo(11.35f, 14.9f); horizontalLineTo(12.65f); verticalLineTo(19.3f); horizontalLineTo(11.35f); close()
                // Center ring cutout + inner center line bar
                moveTo(15.0f, 12f); arcTo(3.0f, 3.0f, 0f, true, true, 9.0f, 12f); arcTo(3.0f, 3.0f, 0f, true, true, 15.0f, 12f); close()
                moveTo(13.7f, 12f); arcTo(1.7f, 1.7f, 0f, true, true, 10.3f, 12f); arcTo(1.7f, 1.7f, 0f, true, true, 13.7f, 12f); close()
                moveTo(11.35f, 10.4f); horizontalLineTo(12.65f); verticalLineTo(13.6f); horizontalLineTo(11.35f); close()
                // Left pitch-end crease cutout
                moveTo(2.4f, 8.2f); horizontalLineTo(5.6f); verticalLineTo(15.8f); horizontalLineTo(2.4f)
                verticalLineTo(14.6f); horizontalLineTo(4.4f); verticalLineTo(9.4f); horizontalLineTo(2.4f); close()
                // Right pitch-end crease cutout
                moveTo(21.6f, 8.2f); horizontalLineTo(18.4f); verticalLineTo(15.8f); horizontalLineTo(21.6f)
                verticalLineTo(14.6f); horizontalLineTo(19.6f); verticalLineTo(9.4f); horizontalLineTo(21.6f); close()
            }
        }.build()
    }

    val Trophy: ImageVector by lazy {
        ImageVector.Builder("Trophy", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(19f, 5f); horizontalLineTo(17f); verticalLineTo(3f); horizontalLineTo(7f)
                verticalLineTo(5f); horizontalLineTo(5f); curveTo(3.9f, 5f, 3f, 5.9f, 3f, 7f)
                verticalLineTo(8f); curveTo(3f, 10.55f, 4.92f, 12.63f, 7.39f, 12.94f)
                curveTo(8.02f, 14.44f, 9.37f, 15.57f, 11f, 15.9f); verticalLineTo(19f)
                horizontalLineTo(7f); verticalLineTo(21f); horizontalLineTo(17f); verticalLineTo(19f)
                horizontalLineTo(13f); verticalLineTo(15.9f); curveTo(14.63f, 15.57f, 15.98f, 14.44f, 16.61f, 12.94f)
                curveTo(19.08f, 12.63f, 21f, 10.55f, 21f, 8f); verticalLineTo(7f)
                curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f); close()
                moveTo(5f, 8f); verticalLineTo(7f); horizontalLineTo(7f); verticalLineTo(10.82f)
                curveTo(5.84f, 10.4f, 5f, 9.3f, 5f, 8f); close()
                moveTo(19f, 8f); curveTo(19f, 9.3f, 18.16f, 10.4f, 17f, 10.82f)
                verticalLineTo(7f); horizontalLineTo(19f); verticalLineTo(8f); close()
            }
        }.build()
    }

    val Players: ImageVector by lazy {
        ImageVector.Builder("Players", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(16f, 11f); curveTo(17.66f, 11f, 18.99f, 9.66f, 18.99f, 8f)
                curveTo(18.99f, 6.34f, 17.66f, 5f, 16f, 5f); curveTo(14.34f, 5f, 13f, 6.34f, 13f, 8f)
                curveTo(13f, 9.66f, 14.34f, 11f, 16f, 11f); close()
                moveTo(8f, 11f); curveTo(9.66f, 11f, 10.99f, 9.66f, 10.99f, 8f)
                curveTo(10.99f, 6.34f, 9.66f, 5f, 8f, 5f); curveTo(6.34f, 5f, 5f, 6.34f, 5f, 8f)
                curveTo(5f, 9.66f, 6.34f, 11f, 8f, 11f); close()
                moveTo(8f, 13f); curveTo(5.67f, 13f, 1f, 14.17f, 1f, 16.5f)
                verticalLineTo(19f); horizontalLineTo(15f); verticalLineTo(16.5f)
                curveTo(15f, 14.17f, 10.33f, 13f, 8f, 13f); close()
                moveTo(16f, 13f); curveTo(15.71f, 13f, 15.38f, 13.02f, 15.03f, 13.05f)
                curveTo(16.19f, 13.89f, 17f, 15.02f, 17f, 16.5f); verticalLineTo(19f)
                horizontalLineTo(23f); verticalLineTo(16.5f); curveTo(23f, 14.17f, 18.33f, 13f, 16f, 13f); close()
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder("Play", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(8f, 5f); verticalLineTo(19f); lineTo(19f, 12f); close()
            }
        }.build()
    }

    val Sync: ImageVector by lazy {
        ImageVector.Builder("Sync", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(12f, 4f); verticalLineTo(1f); lineTo(8f, 5f); lineTo(12f, 9f); verticalLineTo(6f)
                curveTo(15.31f, 6f, 18f, 8.69f, 18f, 12f); curveTo(18f, 13.01f, 17.75f, 13.97f, 17.3f, 14.8f)
                lineTo(18.76f, 16.26f); curveTo(19.54f, 15.03f, 20f, 13.57f, 20f, 12f)
                curveTo(20f, 7.58f, 16.42f, 4f, 12f, 4f); close()
                moveTo(12f, 18f); curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 10.99f, 6.25f, 10.03f, 6.7f, 9.2f); lineTo(5.24f, 7.74f)
                curveTo(4.46f, 8.97f, 4f, 10.43f, 4f, 12f); curveTo(4f, 16.42f, 7.58f, 20f, 12f, 20f)
                verticalLineTo(23f); lineTo(16f, 19f); lineTo(12f, 15f); verticalLineTo(18f); close()
            }
        }.build()
    }

    val ArrowUpRight: ImageVector by lazy {
        ImageVector.Builder("ArrowUpRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = strokeFill, strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 17f); lineTo(17f, 7f)
                moveTo(9f, 7f); horizontalLineTo(17f); verticalLineTo(15f)
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder("ChevronRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = strokeFill, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }.build()
    }

    val AccountCircle: ImageVector by lazy {
        ImageVector.Builder("AccountCircle", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill, pathFillType = PathFillType.EvenOdd) {
                moveTo(22f, 12f); arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f); close()
                moveTo(15.2f, 8.8f); arcTo(3.2f, 3.2f, 0f, true, true, 8.8f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 15.2f, 8.8f); close()
                moveTo(12f, 13.4f); curveTo(9.0f, 13.4f, 6.6f, 14.9f, 5.9f, 17.5f)
                curveTo(7.4f, 19.4f, 9.6f, 20.5f, 12f, 20.5f)
                curveTo(14.4f, 20.5f, 16.6f, 19.4f, 18.1f, 17.5f)
                curveTo(17.4f, 14.9f, 15.0f, 13.4f, 12f, 13.4f); close()
            }
        }.build()
    }

    val Account: ImageVector by lazy {
        ImageVector.Builder("Account", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill) {
                moveTo(12f, 12f); curveTo(14.21f, 12f, 16f, 10.21f, 16f, 8f)
                curveTo(16f, 5.79f, 14.21f, 4f, 12f, 4f); curveTo(9.79f, 4f, 8f, 5.79f, 8f, 8f)
                curveTo(8f, 10.21f, 9.79f, 12f, 12f, 12f); close()
                moveTo(12f, 14f); curveTo(9.33f, 14f, 4f, 15.34f, 4f, 18f)
                verticalLineTo(20f); horizontalLineTo(20f); verticalLineTo(18f)
                curveTo(20f, 15.34f, 14.67f, 14f, 12f, 14f); close()
            }
        }.build()
    }

    val Eye: ImageVector by lazy {
        ImageVector.Builder("Eye", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill, pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 5f); curveTo(6.5f, 5f, 2.3f, 8.3f, 1.1f, 12f)
                curveTo(2.3f, 15.7f, 6.5f, 19f, 12f, 19f)
                curveTo(17.5f, 19f, 21.7f, 15.7f, 22.9f, 12f)
                curveTo(21.7f, 8.3f, 17.5f, 5f, 12f, 5f); close()
                moveTo(16.2f, 12f); arcTo(4.2f, 4.2f, 0f, true, true, 7.8f, 12f)
                arcTo(4.2f, 4.2f, 0f, true, true, 16.2f, 12f); close()
                moveTo(14.0f, 12f); arcTo(2.0f, 2.0f, 0f, true, true, 10.0f, 12f)
                arcTo(2.0f, 2.0f, 0f, true, true, 14.0f, 12f); close()
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder("Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = strokeFill, pathFillType = PathFillType.EvenOdd) {
                moveTo(10.4f, 2.5f); horizontalLineTo(13.6f); lineTo(14.2f, 5.1f)
                lineTo(16.2f, 5.9f); lineTo(18.5f, 4.5f); lineTo(20.7f, 6.7f)
                lineTo(19.3f, 9f); lineTo(20.1f, 11f); lineTo(22.5f, 11.6f)
                verticalLineTo(14.8f); lineTo(20.1f, 15.4f); lineTo(19.3f, 17.4f)
                lineTo(20.7f, 19.7f); lineTo(18.5f, 21.9f); lineTo(16.2f, 20.5f)
                lineTo(14.2f, 21.3f); lineTo(13.6f, 23.5f); horizontalLineTo(10.4f)
                lineTo(9.8f, 21.3f); lineTo(7.8f, 20.5f); lineTo(5.5f, 21.9f)
                lineTo(3.3f, 19.7f); lineTo(4.7f, 17.4f); lineTo(3.9f, 15.4f)
                lineTo(1.5f, 14.8f); verticalLineTo(11.6f); lineTo(3.9f, 11f)
                lineTo(4.7f, 9f); lineTo(3.3f, 6.7f); lineTo(5.5f, 4.5f)
                lineTo(7.8f, 5.9f); lineTo(9.8f, 5.1f); close()
                moveTo(15.2f, 13.2f); arcTo(3.2f, 3.2f, 0f, true, true, 8.8f, 13.2f)
                arcTo(3.2f, 3.2f, 0f, true, true, 15.2f, 13.2f); close()
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("Share", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = strokeFill, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); verticalLineTo(15f)
                moveTo(7.5f, 7.5f); lineTo(12f, 3f); lineTo(16.5f, 7.5f)
                moveTo(5f, 14f); verticalLineTo(19f); horizontalLineTo(19f); verticalLineTo(14f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder("Search", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = strokeFill, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
                moveTo(15.5f, 10.5f); arcTo(5f, 5f, 0f, true, true, 5.5f, 10.5f)
                arcTo(5f, 5f, 0f, true, true, 15.5f, 10.5f); close()
                moveTo(14.5f, 14.5f); lineTo(20f, 20f)
            }
        }.build()
    }
}
