package com.gaadichahiye.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun GcTruckIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, h * 0.25f),
            size = Size(w * 0.50f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.06f),
            style = stroke
        )
        val cab = Path().apply {
            moveTo(w * 0.58f, h * 0.36f)
            lineTo(w * 0.78f, h * 0.36f)
            lineTo(w * 0.92f, h * 0.52f)
            lineTo(w * 0.92f, h * 0.67f)
            lineTo(w * 0.58f, h * 0.67f)
            close()
        }
        drawPath(cab, color = tint, style = stroke)
        drawCircle(color = tint, radius = w * 0.09f, center = Offset(w * 0.28f, h * 0.74f), style = stroke)
        drawCircle(color = tint, radius = w * 0.09f, center = Offset(w * 0.76f, h * 0.74f), style = stroke)
    }
}

@Composable
fun GcSearchIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = w * 0.28f, center = Offset(w * 0.43f, w * 0.43f), style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.64f, w * 0.64f),
            end = Offset(w * 0.87f, w * 0.87f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun GcMapIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.24f)
            lineTo(w * 0.37f, h * 0.14f)
            lineTo(w * 0.63f, h * 0.26f)
            lineTo(w * 0.90f, h * 0.16f)
            lineTo(w * 0.90f, h * 0.76f)
            lineTo(w * 0.63f, h * 0.86f)
            lineTo(w * 0.37f, h * 0.74f)
            lineTo(w * 0.10f, h * 0.84f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
        drawLine(tint, Offset(w * 0.37f, h * 0.14f), Offset(w * 0.37f, h * 0.74f), strokeWidth = w * 0.07f)
        drawLine(tint, Offset(w * 0.63f, h * 0.26f), Offset(w * 0.63f, h * 0.86f), strokeWidth = w * 0.07f)
    }
}

@Composable
fun GcListIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = h * 0.11f
        listOf(0.24f, 0.50f, 0.76f).forEach { y ->
            drawCircle(tint, radius = h * 0.06f, center = Offset(w * 0.15f, h * y))
            drawLine(tint, Offset(w * 0.30f, h * y), Offset(w * 0.88f, h * y), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun GcPinIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.92f)
            cubicTo(w * 0.22f, h * 0.62f, w * 0.16f, h * 0.44f, w * 0.16f, h * 0.36f)
            cubicTo(w * 0.16f, h * 0.18f, w * 0.31f, h * 0.08f, w * 0.50f, h * 0.08f)
            cubicTo(w * 0.69f, h * 0.08f, w * 0.84f, h * 0.18f, w * 0.84f, h * 0.36f)
            cubicTo(w * 0.84f, h * 0.44f, w * 0.78f, h * 0.62f, w * 0.50f, h * 0.92f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
        drawCircle(tint, radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.36f))
    }
}

@Composable
fun GcGpsIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val c = Offset(w / 2f, w / 2f)
        drawCircle(tint, radius = w * 0.26f, center = c, style = Stroke(width = w * 0.09f))
        drawCircle(tint, radius = w * 0.09f, center = c)
        drawLine(tint, Offset(w * 0.50f, w * 0.06f), Offset(w * 0.50f, w * 0.20f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, w * 0.80f), Offset(w * 0.50f, w * 0.94f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.06f, w * 0.50f), Offset(w * 0.20f, w * 0.50f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.80f, w * 0.50f), Offset(w * 0.94f, w * 0.50f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    }
}

@Composable
fun GcPhoneIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.16f)
            lineTo(w * 0.40f, h * 0.16f)
            lineTo(w * 0.45f, h * 0.35f)
            lineTo(w * 0.34f, h * 0.43f)
            quadraticTo(w * 0.45f, h * 0.62f, w * 0.59f, h * 0.68f)
            lineTo(w * 0.67f, h * 0.56f)
            lineTo(w * 0.85f, h * 0.62f)
            lineTo(w * 0.85f, h * 0.78f)
            quadraticTo(w * 0.85f, h * 0.86f, w * 0.74f, h * 0.85f)
            quadraticTo(w * 0.22f, h * 0.78f, w * 0.16f, h * 0.28f)
            quadraticTo(w * 0.15f, h * 0.16f, w * 0.24f, h * 0.16f)
            close()
        }
        drawPath(path, color = tint)
    }
}

@Composable
fun GcMessageIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            cubicTo(w * 0.76f, h * 0.12f, w * 0.90f, h * 0.28f, w * 0.90f, h * 0.48f)
            cubicTo(w * 0.90f, h * 0.68f, w * 0.74f, h * 0.82f, w * 0.50f, h * 0.82f)
            lineTo(w * 0.33f, h * 0.82f)
            lineTo(w * 0.14f, h * 0.90f)
            lineTo(w * 0.21f, h * 0.71f)
            cubicTo(w * 0.13f, h * 0.64f, w * 0.10f, h * 0.56f, w * 0.10f, h * 0.48f)
            cubicTo(w * 0.10f, h * 0.28f, w * 0.25f, h * 0.12f, w * 0.50f, h * 0.12f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun GcRouteIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.24f, h * 0.26f), style = Stroke(w * 0.08f))
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.76f, h * 0.74f))
        val path = Path().apply {
            moveTo(w * 0.34f, h * 0.26f)
            lineTo(w * 0.66f, h * 0.26f)
            cubicTo(w * 0.84f, h * 0.26f, w * 0.84f, h * 0.50f, w * 0.62f, h * 0.50f)
            lineTo(w * 0.38f, h * 0.50f)
            cubicTo(w * 0.18f, h * 0.50f, w * 0.18f, h * 0.74f, w * 0.40f, h * 0.74f)
            lineTo(w * 0.64f, h * 0.74f)
        }
        drawPath(path, tint, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round))
    }
}

@Composable
fun GcProfileIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.19f, center = Offset(w * 0.50f, h * 0.32f), style = stroke)
        val body = Path().apply {
            moveTo(w * 0.16f, h * 0.86f)
            quadraticTo(w * 0.16f, h * 0.58f, w * 0.50f, h * 0.58f)
            quadraticTo(w * 0.84f, h * 0.58f, w * 0.84f, h * 0.86f)
        }
        drawPath(body, tint, style = stroke)
    }
}

@Composable
fun GcAddIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        drawLine(tint, Offset(w * 0.50f, w * 0.18f), Offset(w * 0.50f, w * 0.82f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, w * 0.50f), Offset(w * 0.82f, w * 0.50f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
    }
}

@Composable
fun GcCloseIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        drawLine(tint, Offset(w * 0.22f, w * 0.22f), Offset(w * 0.78f, w * 0.78f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.78f, w * 0.22f), Offset(w * 0.22f, w * 0.78f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
    }
}

@Composable
fun GcRefreshIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, w * 0.16f),
            size = Size(w * 0.68f, w * 0.68f),
            style = stroke
        )
        val arrow = Path().apply {
            moveTo(w * 0.66f, w * 0.12f)
            lineTo(w * 0.82f, w * 0.24f)
            lineTo(w * 0.64f, w * 0.34f)
        }
        drawPath(arrow, tint, style = stroke)
    }
}

@Composable
fun GcFilterIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.10f
        drawLine(tint, Offset(w * 0.12f, h * 0.24f), Offset(w * 0.88f, h * 0.24f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.76f), Offset(w * 0.62f, h * 0.76f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun GcEditIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.62f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.32f)
            lineTo(w * 0.38f, h * 0.78f)
            close()
        }
        drawPath(p, tint, style = stroke)
    }
}

@Composable
fun GcDeleteIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.15f), Offset(w * 0.62f, h * 0.15f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.26f)
            lineTo(w * 0.31f, h * 0.86f)
            lineTo(w * 0.69f, h * 0.86f)
            lineTo(w * 0.74f, h * 0.26f)
        }
        drawPath(body, tint, style = stroke)
    }
}

@Composable
fun GcPhotoIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            tint,
            topLeft = Offset(w * 0.12f, h * 0.20f),
            size = Size(w * 0.76f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = w * 0.08f)
        )
        drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.34f, h * 0.39f))
        val mtn = Path().apply {
            moveTo(w * 0.18f, h * 0.72f)
            lineTo(w * 0.42f, h * 0.48f)
            lineTo(w * 0.58f, h * 0.63f)
            lineTo(w * 0.71f, h * 0.50f)
            lineTo(w * 0.84f, h * 0.72f)
        }
        drawPath(mtn, tint, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GcShieldIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.86f, h * 0.24f)
            lineTo(w * 0.86f, h * 0.50f)
            cubicTo(w * 0.86f, h * 0.72f, w * 0.70f, h * 0.84f, w * 0.50f, h * 0.92f)
            cubicTo(w * 0.30f, h * 0.84f, w * 0.14f, h * 0.72f, w * 0.14f, h * 0.50f)
            lineTo(w * 0.14f, h * 0.24f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = w * 0.085f, join = StrokeJoin.Round))
        val check = Path().apply {
            moveTo(w * 0.35f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.62f)
            lineTo(w * 0.68f, h * 0.39f)
        }
        drawPath(check, tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GcClockIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        drawCircle(tint, radius = w * 0.38f, center = Offset(w / 2f, w / 2f), style = Stroke(w * 0.09f))
        drawLine(tint, Offset(w * 0.50f, w * 0.28f), Offset(w * 0.50f, w * 0.52f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, w * 0.52f), Offset(w * 0.67f, w * 0.60f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    }
}
