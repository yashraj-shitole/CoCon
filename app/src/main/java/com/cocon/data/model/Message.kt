package com.cocon.data.model

data class Message(
    val id: String = "",
    val text: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
)
