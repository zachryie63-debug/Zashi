package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallRecord
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.UiState
import com.example.ui.components.ZashiAvatar
import com.example.ui.components.ZashiEmptyState
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiErrorRed
import com.example.ui.theme.ZashiOnlineGreen
import com.example.util.MediaHelper
import kotlinx.coroutines.delay

@Composable
fun CallsScreen(
    currentUserId: String,
    callsState: UiState<List<CallRecord>>,
    onCallBack: (peerUid: String, peerName: String, peerPhoto: String?, callType: CallType) -> Unit,
    onDeleteCall: (String) -> Unit,
    onOpenFriends: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "Calls",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Audio & video history",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Honest note about WebRTC live media transport
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Call signaling & history sync in real time via Cloud Firestore. Live voice/video media streaming requires a WebRTC TURN server for production calls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        when (callsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(callsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (callsState.data.isEmpty()) {
                    ZashiEmptyState(
                        title = "No recent calls",
                        subtitle = "Start an audio or video call from any friend profile or chat header.",
                        actionLabel = "Go to Friends",
                        onAction = onOpenFriends
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(callsState.data, key = { it.id }) { call ->
                            val outgoing = call.callerId == currentUserId
                            val peerUid = if (outgoing) call.calleeId else call.callerId
                            val peerName = if (outgoing) call.calleeName else call.callerName
                            val peerPhoto = if (outgoing) call.calleePhoto else call.callerPhoto
                            val isMissed = !outgoing && call.statusEnum in listOf(CallStatus.MISSED, CallStatus.DECLINED)

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ZashiAvatar(name = peerName, photoUrl = peerPhoto, size = 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = peerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isMissed) ZashiErrorRed else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = when {
                                                    isMissed -> Icons.AutoMirrored.Rounded.CallMissed
                                                    outgoing -> Icons.AutoMirrored.Rounded.CallMade
                                                    else -> Icons.AutoMirrored.Rounded.CallReceived
                                                },
                                                contentDescription = null,
                                                tint = when {
                                                    isMissed -> ZashiErrorRed
                                                    outgoing -> ZashiCyanAccent
                                                    else -> ZashiOnlineGreen
                                                },
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            val durationLabel = if (call.durationSeconds > 0) " • ${MediaHelper.formatSeconds(call.durationSeconds)}" else ""
                                            Text(
                                                text = "${call.typeEnum.name.lowercase().replaceFirstChar { it.uppercase() }} • ${MediaHelper.formatChatTime(call.createdAt)}$durationLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onCallBack(peerUid, peerName, peerPhoto, call.typeEnum) }
                                    ) {
                                        Icon(
                                            imageVector = if (call.typeEnum == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                            contentDescription = "Call back $peerName",
                                            tint = ZashiBluePrimary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCall(call.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete call record",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    call: CallRecord,
    currentUserId: String,
    onAnswer: () -> Unit,
    onEnd: (durationSeconds: Long, declined: Boolean) -> Unit
) {
    val isOutgoing = call.callerId == currentUserId
    val peerName = if (isOutgoing) call.calleeName else call.callerName
    val peerPhoto = if (isOutgoing) call.calleePhoto else call.callerPhoto
    val isVideo = call.typeEnum == CallType.VIDEO
    val isConnected = call.statusEnum == CallStatus.CONNECTED

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOn by remember { mutableStateOf(isVideo) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isConnected) {
        if (isConnected) {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "callPulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.32f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "ringScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF061126), Color(0xFF03060C))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(28.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(36.dp))
            Surface(
                color = ZashiBluePrimary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isVideo) "ZASHI VIDEO CALL" else "ZASHI AUDIO CALL",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZashiCyanAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(42.dp))
            Box(contentAlignment = Alignment.Center) {
                if (!isConnected) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(ZashiBluePrimary.copy(alpha = 0.16f))
                    )
                }
                ZashiAvatar(name = peerName, photoUrl = peerPhoto, size = 124.dp, online = isConnected)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    isConnected -> MediaHelper.formatSeconds(elapsedSec)
                    isOutgoing -> "Calling via ZASHI..."
                    else -> "Incoming ${call.typeEnum.name.lowercase()} call..."
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (isConnected) ZashiOnlineGreen else Color.White.copy(alpha = 0.72f)
            )
        }

        // Bottom controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isConnected || isOutgoing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallControlCircle(
                        icon = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = if (muted) "Unmute" else "Mute",
                        active = muted,
                        onClick = { muted = !muted }
                    )
                    CallControlCircle(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        label = "Speaker",
                        active = speakerOn,
                        onClick = { speakerOn = !speakerOn }
                    )
                    if (isVideo) {
                        CallControlCircle(
                            icon = if (cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            label = "Camera",
                            active = !cameraOn,
                            onClick = { cameraOn = !cameraOn }
                        )
                    }
                }
                Spacer(Modifier.height(34.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(38.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isOutgoing && !isConnected) {
                    Surface(
                        onClick = onAnswer,
                        shape = CircleShape,
                        color = ZashiOnlineGreen,
                        modifier = Modifier
                            .size(70.dp)
                            .testTag("answer_call_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Call, contentDescription = "Answer call", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                Surface(
                    onClick = { onEnd(elapsedSec, !isOutgoing && !isConnected) },
                    shape = CircleShape,
                    color = ZashiErrorRed,
                    modifier = Modifier
                        .size(70.dp)
                        .testTag("end_call_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color.White else Color.White.copy(alpha = 0.14f),
            modifier = Modifier.size(58.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF0A101C) else Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}
