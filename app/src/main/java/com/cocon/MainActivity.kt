package com.cocon

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cocon.ui.components.DrawingCanvas
import com.cocon.ui.screen.SessionScreen
import com.cocon.ui.viewmodel.CanvasTool
import com.cocon.ui.viewmodel.CanvasViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                val viewModel: CanvasViewModel = viewModel()
                val user by viewModel.currentUser.collectAsState()
                val sessionId by viewModel.sessionId
                val context = LocalContext.current
                var isLoading by remember { mutableStateOf(false) }

                val launcher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    try {
                        val account = task.getResult(ApiException::class.java)!!
                        val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                        FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnCompleteListener { authResult ->
                                isLoading = false
                                if (authResult.isSuccessful) {
                                    viewModel.updateCurrentUser(authResult.result.user)
                                } else {
                                    Toast.makeText(context, "Auth Failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                    } catch (e: Exception) {
                        isLoading = false
                        Toast.makeText(context, "Google Sign In Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }

                if (sessionId == null) {
                    SessionScreen(
                        user = user,
                        isLoading = isLoading,
                        onGoogleSignIn = {
                            isLoading = true
                            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestIdToken(getString(R.string.default_web_client_id))
                                .requestEmail()
                                .build()
                            val googleSignInClient = GoogleSignIn.getClient(this, gso)
                            launcher.launch(googleSignInClient.signInIntent)
                        },
                        onCreateSession = {
                            val newId = UUID.randomUUID().toString().take(6).uppercase()
                            viewModel.joinSession(newId)
                        },
                        onJoinSession = { id ->
                            viewModel.joinSession(id)
                        }
                    )
                } else {
                    MainCanvasScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainCanvasScreen(viewModel: CanvasViewModel) {
    var showTextDialog by remember { mutableStateOf(false) }
    var textPosition by remember { mutableStateOf(Pair(0f, 0f)) }
    var noteText by remember { mutableStateOf("") }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Sticky Note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Write something...") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (noteText.isNotBlank()) {
                        viewModel.addMessage(noteText, textPosition.first, textPosition.second)
                        noteText = ""
                        showTextDialog = false
                    }
                }) {
                    Text("Add")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("CoCon", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.clearCanvas() }) {
                        Icon(Icons.Default.ClearAll, contentDescription = "Clear All")
                    }
                    IconButton(onClick = { viewModel.leaveSession() }) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Leave Session")
                    }
                }
            )
        },
        bottomBar = {
            Column {
                CanvasToolbar(viewModel)
                PartnerStatusBar(viewModel.sessionId.value ?: "")
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            DrawingCanvas(
                viewModel = viewModel,
                onTextTap = { x, y ->
                    textPosition = Pair(x, y)
                    showTextDialog = true
                }
            )
        }
    }
}

@Composable
fun CanvasToolbar(viewModel: CanvasViewModel) {
    var showColorWheel by remember { mutableStateOf(false) }

    if (showColorWheel) {
        ColorWheelDialog(
            initialColor = viewModel.selectedColor.value,
            onColorSelected = { 
                viewModel.setColor(it)
                showColorWheel = false
            },
            onDismiss = { showColorWheel = false }
        )
    }

    Surface(
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        Color.Red, Color.Magenta, Color.Blue, Color.Cyan, 
                                        Color.Green, Color.Yellow, Color.Red
                                    )
                                )
                            )
                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { showColorWheel = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(viewModel.selectedColor.value)
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Text(
                        text = "Pick Color",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToolButton(
                        icon = Icons.Default.Undo,
                        isSelected = false,
                        enabled = viewModel.canUndo,
                        onClick = { viewModel.undo() }
                    )
                    ToolButton(
                        icon = Icons.Default.Redo,
                        isSelected = false,
                        enabled = viewModel.canRedo,
                        onClick = { viewModel.redo() }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    ToolButton(
                        icon = Icons.Default.Edit,
                        isSelected = viewModel.selectedTool.value == CanvasTool.PENCIL,
                        onClick = { viewModel.setTool(CanvasTool.PENCIL) }
                    )
                    ToolButton(
                        icon = Icons.Default.TextFields,
                        isSelected = viewModel.selectedTool.value == CanvasTool.TEXT,
                        onClick = { viewModel.setTool(CanvasTool.TEXT) }
                    )
                    ToolButton(
                        icon = Icons.Default.AutoFixHigh,
                        isSelected = viewModel.selectedTool.value == CanvasTool.ERASER,
                        onClick = { viewModel.setTool(CanvasTool.ERASER) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Size", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = viewModel.selectedWidth.value,
                    onValueChange = { viewModel.setWidth(it) },
                    valueRange = 1f..50f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ColorWheelDialog(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    var currentColor by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { onColorSelected(currentColor) }) {
                Text("Select")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = { Text("Pick a Color") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                ColorWheel(
                    modifier = Modifier
                        .size(200.dp)
                        .padding(16.dp),
                    onColorChange = { currentColor = it }
                )
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(currentColor)
                        .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                )
            }
        }
    )
}

@Composable
fun ColorWheel(
    modifier: Modifier = Modifier,
    onColorChange: (Color) -> Unit
) {
    var position by remember { mutableStateOf(Offset.Zero) }
    
    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val offset = change.position - center
                    val radius = size.width / 2f
                    val dist = sqrt(offset.x * offset.x + offset.y * offset.y)
                    
                    if (dist <= radius) {
                        position = change.position
                        val angle = atan2(offset.y, offset.x) * (180f / PI.toFloat())
                        val hue = (angle + 360f) % 360f
                        val saturation = dist / radius
                        onColorChange(Color.hsv(hue, saturation, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val distOffset = offset - center
                    val radius = size.width / 2f
                    val dist = sqrt(distOffset.x * distOffset.x + distOffset.y * distOffset.y)
                    
                    if (dist <= radius) {
                        position = offset
                        val angle = atan2(distOffset.y, distOffset.x) * (180f / PI.toFloat())
                        val hue = (angle + 360f) % 360f
                        val saturation = dist / radius
                        onColorChange(Color.hsv(hue, saturation, 1f))
                    }
                }
            }
    ) {
        val radius = size.width / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color.Red, Color.Magenta, Color.Blue, Color.Cyan,
                    Color.Green, Color.Yellow, Color.Red
                ),
                center = center
            ),
            radius = radius
        )
        
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius
        )

        if (position != Offset.Zero) {
            drawCircle(
                color = Color.Black,
                radius = 8.dp.toPx(),
                center = position,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 7.dp.toPx(),
                center = position,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
        }
    }
}

@Composable
fun ToolButton(icon: ImageVector, isSelected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            disabledContainerColor = Color.Transparent
        )
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else if (enabled) Color.Gray else Color.LightGray
        )
    }
}

@Composable
fun PartnerStatusBar(sessionId: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4CAF50))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ID: $sessionId",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Partner Online",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Live Sync Active",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}
