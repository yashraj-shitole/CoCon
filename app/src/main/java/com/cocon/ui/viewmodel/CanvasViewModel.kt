package com.cocon.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cocon.data.model.Message
import com.cocon.data.model.Point
import com.cocon.data.model.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.cocon.data.repository.CanvasRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Stack
import java.util.UUID

enum class CanvasTool {
    PENCIL, ERASER, TEXT
}

class CanvasViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CanvasRepository()
    private val sharedPrefs = application.getSharedPreferences("cocon_prefs", Context.MODE_PRIVATE)
    
    private val _strokes = mutableStateListOf<Stroke>()
    val strokes: List<Stroke> = _strokes

    private val _messages = mutableStateListOf<Message>()
    val messages: List<Message> = _messages

    private val redoStrokes = Stack<Stroke>()

    private val _currentStroke = mutableStateOf<Stroke?>(null)
    val currentStroke: State<Stroke?> = _currentStroke

    private val _selectedColor = mutableStateOf(Color.Black)
    val selectedColor: State<Color> = _selectedColor

    private val _selectedWidth = mutableStateOf(5f)
    val selectedWidth: State<Float> = _selectedWidth

    private val _selectedTool = mutableStateOf(CanvasTool.PENCIL)
    val selectedTool: State<CanvasTool> = _selectedTool

    private val _sessionId = mutableStateOf<String?>(null)
    val sessionId: State<String?> = _sessionId

    private val _currentUser = MutableStateFlow<FirebaseUser?>(FirebaseAuth.getInstance().currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser

    init {
        // Load persisted session
        val persistedId = sharedPrefs.getString("session_id", null)
        if (persistedId != null) {
            joinSession(persistedId)
        }
    }

    fun updateCurrentUser(user: FirebaseUser?) {
        _currentUser.value = user
    }

    fun joinSession(id: String) {
        _sessionId.value = id
        sharedPrefs.edit().putString("session_id", id).apply()
        repository.setSessionId(id)
        observeStrokes()
        observeMessages()
    }

    fun leaveSession() {
        _sessionId.value = null
        sharedPrefs.edit().remove("session_id").apply()
        _strokes.clear()
        _messages.clear()
    }

    private fun observeStrokes() {
        viewModelScope.launch {
            repository.observeStrokes().collectLatest { remoteStrokes ->
                if (_strokes.toList() != remoteStrokes) {
                    _strokes.clear()
                    _strokes.addAll(remoteStrokes)
                }
            }
        }
    }

    private fun observeMessages() {
        viewModelScope.launch {
            repository.observeMessages().collectLatest { remoteMessages ->
                if (_messages.toList() != remoteMessages) {
                    _messages.clear()
                    _messages.addAll(remoteMessages)
                }
            }
        }
    }

    fun addMessage(text: String, x: Float, y: Float) {
        val newMessage = Message(
            id = UUID.randomUUID().toString(),
            text = text,
            x = x,
            y = y
        )
        _messages.add(newMessage)
        repository.sendMessage(newMessage)
    }

    fun startStroke(x: Float, y: Float) {
        if (_selectedTool.value == CanvasTool.TEXT) return
        
        val color = if (_selectedTool.value == CanvasTool.ERASER) Color.White else _selectedColor.value
        _currentStroke.value = Stroke(
            points = listOf(Point(x, y)),
            color = color.toArgb(),
            width = _selectedWidth.value
        )
    }

    fun updateStroke(x: Float, y: Float) {
        _currentStroke.value?.let { stroke ->
            val newPoints = stroke.points + Point(x, y)
            _currentStroke.value = stroke.copy(points = newPoints)
        }
    }

    fun endStroke() {
        _currentStroke.value?.let { stroke ->
            if (!_strokes.contains(stroke)) {
                _strokes.add(stroke)
            }
            repository.sendStroke(stroke)
            redoStrokes.clear()
        }
        _currentStroke.value = null
    }

    fun undo() {
        if (_strokes.isNotEmpty()) {
            val last = _strokes.removeAt(_strokes.size - 1)
            redoStrokes.push(last)
        }
    }

    fun redo() {
        if (redoStrokes.isNotEmpty()) {
            val stroke = redoStrokes.pop()
            _strokes.add(stroke)
            repository.sendStroke(stroke)
        }
    }

    fun clearCanvas() {
        _strokes.clear()
        _messages.clear()
        repository.clearCanvas()
        redoStrokes.clear()
        _currentStroke.value = null
    }

    fun setColor(color: Color) {
        _selectedColor.value = color
        if (_selectedTool.value == CanvasTool.ERASER || _selectedTool.value == CanvasTool.TEXT) {
            _selectedTool.value = CanvasTool.PENCIL
        }
    }

    fun setWidth(width: Float) {
        _selectedWidth.value = width
    }

    fun setTool(tool: CanvasTool) {
        _selectedTool.value = tool
    }
    
    val canUndo: Boolean get() = _strokes.isNotEmpty()
    val canRedo: Boolean get() = redoStrokes.isNotEmpty()
}
