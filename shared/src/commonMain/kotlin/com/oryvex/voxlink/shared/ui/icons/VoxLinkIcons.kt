package com.oryvex.voxlink.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Clean inline geometric vector icons. Zero Unicode emojis, zero external font dependencies.
 */
object VoxLinkIcons {

    val Mic: ImageVector by lazy {
        strokeIcon("Mic") {
            // Capsule body
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                curveTo(10.34f, 3f, 9f, 4.34f, 9f, 6f)
                verticalLineTo(12f)
                curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
                curveTo(13.66f, 15f, 15f, 13.66f, 15f, 12f)
                verticalLineTo(6f)
                curveTo(15f, 4.34f, 13.66f, 3f, 12f, 3f)
                close()
                // Cradle arc
                moveTo(19f, 11f)
                verticalLineTo(12f)
                curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f)
                curveTo(8.13f, 19f, 5f, 15.87f, 5f, 12f)
                verticalLineTo(11f)
                // Stand
                moveTo(12f, 19f)
                verticalLineTo(22f)
                moveTo(8f, 22f)
                horizontalLineTo(16f)
            }
        }
    }

    val MicOff: ImageVector by lazy {
        strokeIcon("MicOff") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(9f, 9f)
                verticalLineTo(12f)
                curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
                curveTo(12.74f, 15f, 13.42f, 14.73f, 13.94f, 14.28f)
                moveTo(15f, 10.5f)
                verticalLineTo(6f)
                curveTo(15f, 4.34f, 13.66f, 3f, 12f, 3f)
                curveTo(10.69f, 3f, 9.57f, 3.84f, 9.16f, 5f)
                moveTo(19f, 11f)
                verticalLineTo(12f)
                curveTo(19f, 13.52f, 18.51f, 14.93f, 17.68f, 16.08f)
                moveTo(5f, 11f)
                verticalLineTo(12f)
                curveTo(5f, 15.87f, 8.13f, 19f, 12f, 19f)
                curveTo(13.45f, 19f, 14.8f, 18.56f, 15.92f, 17.8f)
                moveTo(12f, 19f)
                verticalLineTo(22f)
                moveTo(8f, 22f)
                horizontalLineTo(16f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        strokeIcon("Wifi") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2.5f, 8.5f)
                curveTo(7.8f, 3.8f, 16.2f, 3.8f, 21.5f, 8.5f)
                moveTo(5.8f, 12.2f)
                curveTo(9.3f, 9.1f, 14.7f, 9.1f, 18.2f, 12.2f)
                moveTo(9.2f, 15.8f)
                curveTo(10.8f, 14.4f, 13.2f, 14.4f, 14.8f, 15.8f)
                moveTo(12f, 19.5f)
                lineTo(12.01f, 19.5f)
            }
        }
    }

    val Usb: ImageVector by lazy {
        strokeIcon("Usb") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                verticalLineTo(19f)
                moveTo(12f, 3f)
                lineTo(9.5f, 6f)
                horizontalLineTo(14.5f)
                close()
                moveTo(12f, 15f)
                lineTo(7f, 11.5f)
                verticalLineTo(9f)
                moveTo(12f, 13f)
                lineTo(17f, 10f)
                verticalLineTo(8f)
                moveTo(6f, 8f)
                horizontalLineTo(8f)
                verticalLineTo(10f)
                horizontalLineTo(6f)
                close()
                moveTo(16f, 6.5f)
                horizontalLineTo(18f)
                verticalLineTo(8.5f)
                horizontalLineTo(16f)
                close()
                moveTo(10.5f, 19.5f)
                curveTo(10.5f, 20.33f, 11.17f, 21f, 12f, 21f)
                curveTo(12.83f, 21f, 13.5f, 20.33f, 13.5f, 19.5f)
                curveTo(13.5f, 18.67f, 12.83f, 18f, 12f, 18f)
                curveTo(11.17f, 18f, 10.5f, 18.67f, 10.5f, 19.5f)
                close()
            }
        }
    }

    val Speaker: ImageVector by lazy {
        strokeIcon("Speaker") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 5f)
                lineTo(6f, 9f)
                horizontalLineTo(3f)
                verticalLineTo(15f)
                horizontalLineTo(6f)
                lineTo(11f, 19f)
                close()
                moveTo(15.5f, 8.5f)
                curveTo(17.2f, 10.2f, 17.2f, 13.8f, 15.5f, 15.5f)
                moveTo(18.5f, 6f)
                curveTo(21.5f, 9f, 21.5f, 15f, 18.5f, 18f)
            }
        }
    }

    val Sliders: ImageVector by lazy {
        strokeIcon("Sliders") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                moveTo(4f, 12f)
                horizontalLineTo(20f)
                moveTo(4f, 18f)
                horizontalLineTo(20f)
                moveTo(9f, 4f)
                verticalLineTo(8f)
                moveTo(15f, 10f)
                verticalLineTo(14f)
                moveTo(8f, 16f)
                verticalLineTo(20f)
            }
        }
    }

    val Activity: ImageVector by lazy {
        strokeIcon("Activity") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 12f)
                horizontalLineTo(6f)
                lineTo(9f, 4f)
                lineTo(15f, 20f)
                lineTo(18f, 12f)
                horizontalLineTo(22f)
            }
        }
    }

    val Power: ImageVector by lazy {
        strokeIcon("Power") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                verticalLineTo(11f)
                moveTo(17.3f, 6.7f)
                curveTo(20.2f, 9.6f, 20.2f, 14.4f, 17.3f, 17.3f)
                curveTo(14.4f, 20.2f, 9.6f, 20.2f, 6.7f, 17.3f)
                curveTo(3.8f, 14.4f, 3.8f, 9.6f, 6.7f, 6.7f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 11f)
                curveTo(19.5f, 6.6f, 15.8f, 3.5f, 11.4f, 3.8f)
                curveTo(7.4f, 4.1f, 4.3f, 7.2f, 4f, 11.2f)
                curveTo(3.6f, 15.7f, 7.1f, 19.6f, 11.6f, 20f)
                curveTo(15f, 20.2f, 18.1f, 18.3f, 19.5f, 15.4f)
                moveTo(20f, 4f)
                verticalLineTo(11f)
                horizontalLineTo(13f)
            }
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
                curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f)
                close()
                moveTo(12f, 16f)
                verticalLineTo(12f)
                moveTo(12f, 8.2f)
                lineTo(12.01f, 8.2f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                horizontalLineTo(19f)
                verticalLineTo(19f)
                horizontalLineTo(9f)
                close()
                moveTo(5f, 15f)
                horizontalLineTo(4f)
                verticalLineTo(4f)
                horizontalLineTo(15f)
                verticalLineTo(5f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    private fun strokeIcon(
        name: String,
        build: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(build).build()
}
