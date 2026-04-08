package com.cocon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cocon.data.model.Stroke as StrokeModel
import com.cocon.ui.viewmodel.CanvasTool
import com.cocon.ui.viewmodel.CanvasViewModel

@Composable
fun DrawingCanvas(
    viewModel: CanvasViewModel,
    onTextTap: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = viewModel.strokes
    val currentStroke = viewModel.currentStroke.value
    val messages = viewModel.messages

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .pointerInput(viewModel.selectedTool.value) {
                    if (viewModel.selectedTool.value == CanvasTool.TEXT) {
                        detectTapGestures { offset ->
                            onTextTap(offset.x, offset.y)
                        }
                    } else {
                        detectDragGestures(
                            onDragStart = { offset ->
                                viewModel.startStroke(offset.x, offset.y)
                            },
                            onDrag = { change, _ ->
                                viewModel.updateStroke(change.position.x, change.position.y)
                            },
                            onDragEnd = {
                                viewModel.endStroke()
                            }
                        )
                    }
                }
        ) {
            strokes.forEach { stroke ->
                drawStroke(stroke)
            }
            currentStroke?.let {
                drawStroke(it)
            }
        }

        // Draw Messages (Sticky Notes)
        messages.forEach { message ->
            Surface(
                modifier = Modifier
                    .offset(
                        x = (message.x / 3).dp, // Simple coordinate scaling for demo
                        y = (message.y / 3).dp
                    )
                    .width(IntrinsicSize.Max)
                    .padding(4.dp),
                color = Color(0xFFFFF9C4), // Yellow sticky note color
                shape = RoundedCornerShape(4.dp),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(8.dp),
                    fontSize = 14.sp,
                    color = Color.Black
                )
            }
        }
    }
}

private fun DrawScope.drawStroke(stroke: StrokeModel) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        moveTo(stroke.points[0].x, stroke.points[0].y)
        for (i in 1 until stroke.points.size) {
            lineTo(stroke.points[i].x, stroke.points[i].y)
        }
    }
    drawPath(
        path = path,
        color = Color(stroke.color),
        style = DrawStroke(
            width = stroke.width,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
