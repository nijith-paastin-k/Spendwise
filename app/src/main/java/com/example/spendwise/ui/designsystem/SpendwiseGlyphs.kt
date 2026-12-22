package com.example.spendwise.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import com.example.spendwise.ui.theme.SpendwiseDimensions

object SpendwiseGlyphs {
    val analysis: ImageVector by lazy {
        Builder(
            name = "Analysis",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(4f, 19f)
            lineTo(4f, 12f)
            lineTo(8f, 12f)
            lineTo(8f, 19f)
            close()
            moveTo(10f, 19f)
            lineTo(10f, 5f)
            lineTo(14f, 5f)
            lineTo(14f, 19f)
            close()
            moveTo(16f, 19f)
            lineTo(16f, 9f)
            lineTo(20f, 9f)
            lineTo(20f, 19f)
            close()
        }.build()
    }

    val errorCircle: ImageVector by lazy {
        Builder(
            name = "ErrorCircle",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveTo(6.48f, 22f, 12f, 22f)
            reflectiveCurveTo(22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f)
            close()
            moveTo(13f, 13f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            horizontalLineTo(13f)
            verticalLineTo(13f)
            close()
            moveTo(13f, 17f)
            horizontalLineTo(11f)
            verticalLineTo(15f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            close()
        }.build()
    }

    val fileDoc: ImageVector by lazy {
        Builder(
            name = "FileDoc",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(14f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(8f)
            close()
            moveTo(13f, 9f)
            verticalLineTo(3.5f)
            lineTo(18.5f, 9f)
            close()
            moveTo(8f, 13f)
            horizontalLineTo(16f)
            verticalLineTo(14.6f)
            horizontalLineTo(8f)
            close()
            moveTo(8f, 16.5f)
            horizontalLineTo(13.5f)
            verticalLineTo(18.1f)
            horizontalLineTo(8f)
            close()
        }.build()
    }

    val cloud: ImageVector by lazy {
        Builder(
            name = "Cloud",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
            curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f)
            curveTo(0f, 17.31f, 2.69f, 20f, 6f, 20f)
            horizontalLineTo(19f)
            curveTo(21.76f, 20f, 24f, 17.76f, 24f, 15f)
            curveTo(24f, 12.36f, 21.95f, 10.22f, 19.35f, 10.04f)
            close()
        }.build()
    }

    val link: ImageVector by lazy {
        Builder(
            name = "Link",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(3.9f, 12f)
            curveTo(3.9f, 10.29f, 5.29f, 8.9f, 7f, 8.9f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            horizontalLineTo(7f)
            curveTo(4.24f, 7f, 2f, 9.24f, 2f, 12f)
            reflectiveCurveTo(4.24f, 17f, 7f, 17f)
            horizontalLineTo(11f)
            verticalLineTo(15.1f)
            horizontalLineTo(7f)
            curveTo(5.29f, 15.1f, 3.9f, 13.71f, 3.9f, 12f)
            close()
            moveTo(8f, 13f)
            horizontalLineTo(16f)
            verticalLineTo(11f)
            horizontalLineTo(8f)
            close()
            moveTo(17f, 7f)
            horizontalLineTo(13f)
            verticalLineTo(8.9f)
            horizontalLineTo(17f)
            curveTo(18.71f, 8.9f, 20.1f, 10.29f, 20.1f, 12f)
            reflectiveCurveTo(18.71f, 15.1f, 17f, 15.1f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            horizontalLineTo(17f)
            curveTo(19.76f, 17f, 22f, 14.76f, 22f, 12f)
            reflectiveCurveTo(19.76f, 7f, 17f, 7f)
            close()
        }.build()
    }

    val shieldLock: ImageVector by lazy {
        Builder(
            name = "ShieldLock",
            defaultWidth = SpendwiseDimensions.icon,
            defaultHeight = SpendwiseDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            lineTo(4f, 5.5f)
            verticalLineTo(11.1f)
            curveTo(4f, 16.2f, 7.41f, 20.89f, 12f, 22f)
            curveTo(16.59f, 20.89f, 20f, 16.2f, 20f, 11.1f)
            verticalLineTo(5.5f)
            close()
            moveTo(12f, 8.2f)
            curveTo(13.2f, 8.2f, 14.2f, 9.2f, 14.2f, 10.4f)
            verticalLineTo(11.5f)
            horizontalLineTo(14.8f)
            curveTo(15.2f, 11.5f, 15.5f, 11.8f, 15.5f, 12.2f)
            verticalLineTo(15.6f)
            curveTo(15.5f, 16f, 15.2f, 16.3f, 14.8f, 16.3f)
            horizontalLineTo(9.2f)
            curveTo(8.8f, 16.3f, 8.5f, 16f, 8.5f, 15.6f)
            verticalLineTo(12.2f)
            curveTo(8.5f, 11.8f, 8.8f, 11.5f, 9.2f, 11.5f)
            horizontalLineTo(9.8f)
            verticalLineTo(10.4f)
            curveTo(9.8f, 9.2f, 10.8f, 8.2f, 12f, 8.2f)
            close()
            moveTo(12f, 9.7f)
            curveTo(11.6f, 9.7f, 11.3f, 10f, 11.3f, 10.4f)
            verticalLineTo(11.5f)
            horizontalLineTo(12.7f)
            verticalLineTo(10.4f)
            curveTo(12.7f, 10f, 12.4f, 9.7f, 12f, 9.7f)
            close()
        }.build()
    }
}

@Composable
fun VisibilityGlyph(
    visible: Boolean,
    modifier: Modifier = Modifier,
    tint: Color
) {
    Canvas(modifier = modifier.size(SpendwiseDimensions.icon)) {
        val scale = size.width / 24f
        val eye = Path().apply {
            moveTo(2.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 3f * scale, 21.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 21f * scale, 2.5f * scale, 12f * scale)
        }
        drawPath(
            path = eye,
            color = tint,
            style = Stroke(width = SpendwiseDimensions.eyeStroke.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = tint,
            radius = 3f * scale,
            center = androidx.compose.ui.geometry.Offset(12f * scale, 12f * scale),
            style = Stroke(width = SpendwiseDimensions.eyeStroke.toPx())
        )
        if (!visible) {
            drawLine(
                color = tint,
                start = androidx.compose.ui.geometry.Offset(4f * scale, 20f * scale),
                end = androidx.compose.ui.geometry.Offset(20f * scale, 4f * scale),
                strokeWidth = SpendwiseDimensions.eyeStroke.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
