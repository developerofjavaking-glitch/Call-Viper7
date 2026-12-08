package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.MessageDeliveryStatus
import com.example.ui.theme.AvatarColorPalette
import com.example.ui.theme.LocalChatColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ContactAvatar(
    name: String,
    colorArgb: Long,
    avatarUri: String? = null,
    isGroup: Boolean = false,
    isSelfVault: Boolean = false,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val baseColor = Color(colorArgb)
    val lighterColor = baseColor.copy(alpha = 0.78f)
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(baseColor, lighterColor))),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUri.isNullOrBlank() && File(avatarUri).exists()) {
            AsyncImage(
                model = File(avatarUri),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isSelfVault) {
            Icon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = name,
                tint = Color.White,
                modifier = Modifier.size(size * 0.46f)
            )
        } else if (isGroup) {
            Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = name,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusRingAvatar(
    name: String,
    colorArgb: Long,
    avatarUri: String? = null,
    segmentCount: Int,
    unseenCount: Int,
    size: Dp = 58.dp,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatColors.current
    val unseenColor = chatColors.statusRingUnseen
    val seenColor = chatColors.statusRingSeen

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (segmentCount > 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.8.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
                val gapDeg = if (segmentCount == 1) 0f else 7f
                val sweep = (360f - gapDeg * segmentCount) / segmentCount
                for (i in 0 until segmentCount) {
                    val startAngle = -90f + i * (sweep + gapDeg) + gapDeg / 2f
                    val color = if (i < unseenCount) unseenColor else seenColor
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
        }
        ContactAvatar(
            name = name,
            colorArgb = colorArgb,
            avatarUri = avatarUri,
            size = if (segmentCount > 0) size - 9.dp else size
        )
    }
}

@Composable
fun DeliveryTicks(
    status: MessageDeliveryStatus,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp
) {
    val chatColors = LocalChatColors.current
    val icon = when (status) {
        MessageDeliveryStatus.SENT -> Icons.Filled.Check
        MessageDeliveryStatus.DELIVERED, MessageDeliveryStatus.READ -> Icons.Filled.DoneAll
    }
    val tint = when (status) {
        MessageDeliveryStatus.READ -> chatColors.readTick
        else -> chatColors.deliveredTick
    }
    Icon(
        imageVector = icon,
        contentDescription = status.name.lowercase(),
        tint = tint,
        modifier = modifier.size(size)
    )
}

@Composable
fun LocalModeBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.local_mode_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.local_mode_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_local_banner_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun NewConversationDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, phoneOrHandle: String, about: String, colorArgb: Long, isGroup: Boolean, members: List<String>) -> Unit
) {
    var isGroup by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var phoneOrHandle by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var membersRaw by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(AvatarColorPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isGroup) stringResource(R.string.new_group) else stringResource(R.string.new_chat),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isGroup,
                        onClick = { isGroup = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("segment_direct_chat")
                    ) {
                        Text("Direct")
                    }
                    SegmentedButton(
                        selected = isGroup,
                        onClick = { isGroup = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("segment_group_chat")
                    ) {
                        Text("Group")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isGroup) "Group name" else "Contact name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_chat_name_input")
                )

                if (isGroup) {
                    OutlinedTextField(
                        value = membersRaw,
                        onValueChange = { membersRaw = it },
                        label = { Text("Members (comma-separated)") },
                        placeholder = { Text("e.g. Maya, Liam, Noah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = phoneOrHandle,
                        onValueChange = { phoneOrHandle = it },
                        label = { Text("Phone or handle (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = about,
                    onValueChange = { about = it },
                    label = { Text(if (isGroup) "Description (optional)" else "About (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Avatar color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(AvatarColorPalette) { argb ->
                        val selected = selectedColor == argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = argb },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val members = membersRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onCreate(title, phoneOrHandle, about, selectedColor, isGroup, members)
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_new_chat_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

fun formatChatTimestamp(epochMs: Long): String {
    val cal = Calendar.getInstance()
    val todayDay = cal.get(Calendar.DAY_OF_YEAR)
    val todayYear = cal.get(Calendar.YEAR)
    cal.timeInMillis = epochMs
    val msgDay = cal.get(Calendar.DAY_OF_YEAR)
    val msgYear = cal.get(Calendar.YEAR)

    return when {
        todayYear == msgYear && todayDay == msgDay -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
        }
        todayYear == msgYear && todayDay - msgDay == 1 -> "Yesterday"
        todayYear == msgYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
        else -> SimpleDateFormat("M/d/yy", Locale.getDefault()).format(Date(epochMs))
    }
}

fun formatBubbleTime(epochMs: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
}

fun formatRelativeStatusTime(epochMs: Long): String {
    val diffMin = ((System.currentTimeMillis() - epochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1L -> "Just now"
        diffMin < 60L -> "${diffMin}m ago"
        diffMin < 24L * 60L -> "${diffMin / 60L}h ago"
        else -> "Yesterday"
    }
}

fun formatCallDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return if (mins >= 60) {
        val hrs = mins / 60
        val remMins = mins % 60
        "%d:%02d:%02d".format(hrs, remMins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}
