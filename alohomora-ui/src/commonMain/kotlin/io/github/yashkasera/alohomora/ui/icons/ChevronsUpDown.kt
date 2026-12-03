package io.github.yashkasera.alohomora.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("UnusedReceiverParameter")
val Icons.ChevronsUpDown: ImageVector
    get() {
        if (_chevronsUpDown != null) return _chevronsUpDown!!

        _chevronsUpDown = ImageVector.Builder(
            name = "chevronsUpDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 15f)
                lineToRelative(5f, 5f)
                lineToRelative(5f, -5f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 9f)
                lineToRelative(5f, -5f)
                lineToRelative(5f, 5f)
            }
        }.build()

        return _chevronsUpDown!!
    }

@Suppress("ObjectPropertyName")
private var _chevronsUpDown: ImageVector? = null
