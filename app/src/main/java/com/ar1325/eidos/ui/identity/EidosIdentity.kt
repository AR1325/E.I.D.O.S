package com.ar1325.eidos.ui.identity

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val Mineral = Color(0xFF76B7AA)
private val SoftLine = Color(0xFF54756F)
private val QuietNode = Color(0xFFA6B6B0)

/**
 * EIDOS identity mark: a compact branching structure whose points converge
 * into a quiet central node. Kept vector-native so it scales cleanly.
 */
@Composable
fun EidosMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        val root = p(.50f, .83f)
        val junction = p(.50f, .55f)
        val left = p(.27f, .37f)
        val right = p(.73f, .37f)
        val upper = p(.50f, .16f)
        val farLeft = p(.10f, .16f)
        val farRight = p(.90f, .16f)

        val branches = listOf(
            root to junction,
            junction to left,
            junction to right,
            junction to upper,
            left to farLeft,
            right to farRight,
            left to p(.18f, .68f),
            right to p(.82f, .68f),
            upper to p(.36f, .04f),
            upper to p(.64f, .04f)
        )
        branches.forEach { (a, b) ->
            drawLine(SoftLine, a, b, strokeWidth = size.minDimension * .045f, cap = StrokeCap.Round)
        }
        listOf(root, junction, left, right, upper, farLeft, farRight,
            p(.18f, .68f), p(.82f, .68f), p(.36f, .04f), p(.64f, .04f)
        ).forEachIndexed { index, point ->
            val radius = if (index == 1) size.minDimension * .085f else size.minDimension * .052f
            drawCircle(if (index == 1 || index == 0) Mineral else QuietNode, radius, point)
        }
        drawCircle(
            color = Mineral.copy(alpha = .18f),
            radius = size.minDimension * .15f,
            center = junction,
            style = Stroke(width = size.minDimension * .018f)
        )
    }
}

/**
 * A restrained, non-interactive knowledge-branch motif for the home surface.
 * It is an identity cue, not a fabricated visualization of stored memories.
 */
@Composable
fun EidosNetworkField(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth()) {
        val w = size.width
        val h = size.height
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        val paths = listOf(
            listOf(p(.50f, .92f), p(.50f, .66f), p(.38f, .43f), p(.22f, .25f)),
            listOf(p(.50f, .66f), p(.63f, .43f), p(.79f, .24f)),
            listOf(p(.38f, .43f), p(.31f, .18f), p(.17f, .08f)),
            listOf(p(.38f, .43f), p(.20f, .52f), p(.08f, .43f)),
            listOf(p(.63f, .43f), p(.69f, .16f), p(.84f, .06f)),
            listOf(p(.63f, .43f), p(.82f, .56f), p(.94f, .43f)),
            listOf(p(.50f, .66f), p(.50f, .30f), p(.50f, .08f)),
            listOf(p(.22f, .25f), p(.11f, .18f)),
            listOf(p(.79f, .24f), p(.91f, .15f))
        )
        paths.forEachIndexed { index, path ->
            path.zipWithNext().forEach { (a, b) ->
                drawLine(
                    color = SoftLine.copy(alpha = if (index % 3 == 0) .78f else .52f),
                    start = a,
                    end = b,
                    strokeWidth = 1.35.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        val nodes = listOf(
            p(.50f, .92f), p(.50f, .66f), p(.38f, .43f), p(.63f, .43f),
            p(.22f, .25f), p(.79f, .24f), p(.17f, .08f), p(.08f, .43f),
            p(.84f, .06f), p(.94f, .43f), p(.50f, .08f), p(.11f, .18f), p(.91f, .15f)
        )
        nodes.forEachIndexed { index, point ->
            val radius = if (index == 1) 4.2.dp.toPx() else if (index < 4) 3.dp.toPx() else 2.2.dp.toPx()
            drawCircle(
                color = if (index == 1 || index == 0) Mineral else QuietNode.copy(alpha = .88f),
                radius = radius,
                center = point
            )
        }
        drawCircle(
            color = Mineral.copy(alpha = .13f),
            radius = 13.dp.toPx(),
            center = p(.50f, .66f),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
