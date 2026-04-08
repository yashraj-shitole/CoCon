package com.cocon.data.repository

import com.cocon.data.model.Message
import com.cocon.data.model.Stroke
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class CanvasRepository {
    private val database = Firebase.database("https://cocon-yashraj-default-rtdb.asia-southeast1.firebasedatabase.app").reference
    private var sessionId: String? = null

    fun setSessionId(id: String) {
        sessionId = id
    }

    fun sendStroke(stroke: Stroke) {
        sessionId?.let { id ->
            database.child("sessions").child(id).child("strokes").push().setValue(stroke)
        }
    }

    fun observeStrokes(): Flow<List<Stroke>> = callbackFlow {
        val id = sessionId ?: return@callbackFlow
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val strokes = mutableListOf<Stroke>()
                snapshot.children.forEach { child ->
                    child.getValue(Stroke::class.java)?.let { strokes.add(it) }
                }
                trySend(strokes)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        database.child("sessions").child(id).child("strokes").addValueEventListener(listener)
        awaitClose {
            database.child("sessions").child(id).child("strokes").removeEventListener(listener)
        }
    }

    fun sendMessage(message: Message) {
        sessionId?.let { id ->
            database.child("sessions").child(id).child("messages").push().setValue(message)
        }
    }

    fun observeMessages(): Flow<List<Message>> = callbackFlow {
        val id = sessionId ?: return@callbackFlow
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val messages = mutableListOf<Message>()
                snapshot.children.forEach { child ->
                    child.getValue(Message::class.java)?.let { messages.add(it) }
                }
                trySend(messages)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        database.child("sessions").child(id).child("messages").addValueEventListener(listener)
        awaitClose {
            database.child("sessions").child(id).child("messages").removeEventListener(listener)
        }
    }

    fun clearCanvas() {
        sessionId?.let { id ->
            database.child("sessions").child(id).child("strokes").removeValue()
            database.child("sessions").child(id).child("messages").removeValue()
        }
    }
}
