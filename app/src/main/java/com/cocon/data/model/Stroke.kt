package com.cocon.data.model

data class Stroke(
    val points: List<Point> = emptyList(),
    val color: Int = 0xFF000000.toInt(),
    val width: Float = 5f,
    val timestamp: Long = System.currentTimeMillis()
)
