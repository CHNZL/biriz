package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BirizNotification
import com.example.data.model.NotificationType
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommGradientDialogHeader
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizTurquoise
import com.example.util.CommunicationPersistenceHelper

@Composable
fun NotificationCenterDialog(
    notifications: List<BirizNotification>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onNotificationClick: (BirizNotification) -> Unit,
    onMarkAllAsRead: () -> Unit
) {
    val unreadCount = notifications.count { !it.isRead }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp)
                .testTag("dialog_notification_center")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Bildirim Merkezi",
                    subtitle = if (notifications.isEmpty()) "Tümü güncel" else "${notifications.size} bildirim",
                    badgeText = if (unreadCount > 0) "$unreadCount Yeni" else null,
                    icon = Icons.Default.Notifications,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (notifications.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsNone,
                                        contentDescription = null,
                                        tint = BirizTurquoise,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Yeni bildirim yok",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(notifications) { notif ->
                                NotificationRowItem(
                                    notification = notif,
                                    isDarkTheme = isDarkTheme,
                                    onClick = {
                                        onNotificationClick(notif)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    if (unreadCount > 0) {
                        CommGradientActionButton(
                            text = "Tümünü Okundu Say",
                            icon = Icons.Default.CheckCircle,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            onClick = onMarkAllAsRead,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRowItem(
    notification: BirizNotification,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val (icon, accentColor) = when (notification.type) {
        NotificationType.ANNOUNCEMENT -> Icons.Default.Campaign to Color(0xFFF59E0B)
        NotificationType.MESSAGE -> Icons.Default.Chat to Color(0xFF10B981)
        NotificationType.PARENT_REGISTRATION -> Icons.Default.PersonAdd to BirizTurquoise
        NotificationType.APP_UPDATE -> Icons.Default.SystemUpdate to Color(0xFF6366F1)
        NotificationType.STAR_REWARD -> Icons.Default.Star to Color(0xFFD97706)
        NotificationType.LIBRARY -> Icons.Default.MenuBook to Color(0xFF7C3AED)
        NotificationType.TOURNAMENT -> Icons.Default.EmojiEvents to Color(0xFFE11D48)
        NotificationType.SCHEDULE -> Icons.Default.Schedule to Color(0xFF0284C7)
        NotificationType.SEATING -> Icons.Default.EventSeat to Color(0xFF0D9488)
        NotificationType.GROUP -> Icons.Default.Groups to Color(0xFF9333EA)
    }

    val containerBg = if (notification.isRead) {
        CommDesignTokens.subtleSurface(isDarkTheme)
    } else {
        if (isDarkTheme) Color(0xFF132744) else Color(0xFFF0F9FF)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(
            1.dp,
            if (!notification.isRead) accentColor.copy(alpha = 0.45f) else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (!notification.isRead) accentColor else accentColor.copy(alpha = 0.35f))
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.13f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notification.title,
                            fontSize = 12.5.sp,
                            fontWeight = if (!notification.isRead) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = CommDesignTokens.primaryText(isDarkTheme),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = CommunicationPersistenceHelper.formatTime(notification.timestamp),
                            fontSize = 10.sp,
                            color = CommDesignTokens.mutedText(isDarkTheme)
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = notification.message,
                        fontSize = 11.5.sp,
                        color = CommDesignTokens.secondaryText(isDarkTheme),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }

                if (!notification.isRead) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BirizAmber)
                    )
                }
            }
        }
    }
}
