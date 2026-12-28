package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserPrivateProfile
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiErrorRed
import com.example.ui.theme.ZashiOnlineGreen
import com.example.ui.theme.ZashiWarningAmber
import com.example.util.NotificationHelper

@Composable
fun SettingsScreen(
    profile: UserPrivateProfile?,
    compactBubbles: Boolean,
    onBack: () -> Unit,
    onToggleCompactBubbles: (Boolean) -> Unit,
    onUpdatePrivacy: (discoverable: Boolean, notifications: Boolean, readReceipts: Boolean, showOnline: Boolean) -> Unit,
    onDeleteAccountData: () -> Unit,
    onNotifyUser: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showMessageNotification(
                context,
                title = "ZASHI Notifications Enabled",
                body = "You'll receive real-time alerts when new messages arrive."
            )
        } else {
            onNotifyUser("Notification permission denied. Enable it in Android Settings.")
        }
    }

    val discoverable = profile?.discoverable ?: true
    val notifications = profile?.notificationsEnabled ?: true
    val readReceipts = profile?.readReceiptsEnabled ?: true
    val showOnline = profile?.showOnlineStatus ?: true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionTitle("Privacy & Presence")
            SettingsSwitchCard(
                title = "Discoverable in Search",
                subtitle = "Allow other ZASHI users to find you by name or @username",
                checked = discoverable,
                onCheckedChange = { onUpdatePrivacy(it, notifications, readReceipts, showOnline) }
            )
            SettingsSwitchCard(
                title = "Read Receipts",
                subtitle = "Show cyan double-checks when you've read messages",
                checked = readReceipts,
                onCheckedChange = { onUpdatePrivacy(discoverable, notifications, it, showOnline) }
            )
            SettingsSwitchCard(
                title = "Show Online Status",
                subtitle = "Broadcast when you are actively online in ZASHI",
                checked = showOnline,
                onCheckedChange = { onUpdatePrivacy(discoverable, notifications, readReceipts, it) }
            )

            Spacer(Modifier.height(4.dp))
            SettingsSectionTitle("Chats & Notifications")
            SettingsSwitchCard(
                title = "Compact Chat Bubbles",
                subtitle = "Tighter vertical spacing to view more messages at once",
                checked = compactBubbles,
                onCheckedChange = onToggleCompactBubbles
            )
            SettingsSwitchCard(
                title = "Message Alerts",
                subtitle = "Trigger Android notifications for incoming messages",
                checked = notifications,
                onCheckedChange = { onUpdatePrivacy(discoverable, it, readReceipts, showOnline) }
            )
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationHelper.canPostNotifications(context)
                    ) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        NotificationHelper.showMessageNotification(
                            context,
                            title = "ZASHI Test Alert",
                            body = "Local push notifications are active on this device."
                        )
                        onNotifyUser("Test notification sent!")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Send Test Notification")
            }

            Spacer(Modifier.height(4.dp))
            SettingsSectionTitle("Cloud & Firebase Capabilities")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CapabilityRow("Firebase Auth (Google Sign-In)", "Active", true)
                    CapabilityRow("Cloud Firestore Real-Time DB", "Active", true)
                    CapabilityRow("ZASHI AI Assistant (Gemini)", "Active", true)
                    CapabilityRow("Local Push Notifications", "Active", true)
                    CapabilityRow("Firebase Storage (Large Media)", "Enable in Console", false)
                    CapabilityRow("FCM Server Push (Background)", "Enable in Console", false)
                    CapabilityRow("Phone OTP / Email Auth", "Enable in Console", false)
                    CapabilityRow("WebRTC TURN (Live Audio/Video)", "External Server", false)
                }
            }

            Spacer(Modifier.height(4.dp))
            SettingsSectionTitle("Account Management")
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ZashiErrorRed.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, null, tint = ZashiErrorRed)
                Spacer(Modifier.width(8.dp))
                Text("Delete Profile Data", color = ZashiErrorRed)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete profile data?") },
            text = {
                Text("This permanently removes your ZASHI private profile and public directory listing from Cloud Firestore, then signs you out.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZashiErrorRed)
                ) {
                    Text("Delete & Sign Out", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = ZashiCyanAccent,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun CapabilityRow(label: String, status: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.CloudQueue,
            contentDescription = null,
            tint = if (active) ZashiOnlineGreen else ZashiWarningAmber,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) ZashiOnlineGreen else ZashiWarningAmber
        )
    }
}
