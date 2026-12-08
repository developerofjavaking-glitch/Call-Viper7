package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.ChatMessage
import com.example.domain.ConversationItem
import com.example.domain.DisappearingOptions
import com.example.domain.MessageType
import com.example.domain.formatDisappearingLabel
import com.example.media.VoiceNoteManager
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DeliveryTicks
import com.example.ui.components.formatBubbleTime
import com.example.ui.components.formatCallDuration
import com.example.ui.theme.LocalChatColors
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.io.File

private val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    conversation: ConversationItem,
    messages: List<ChatMessage>,
    replyingTo: ChatMessage?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onSendPhoto: (Uri, String) -> Unit,
    onSendVoice: (String, Int) -> Unit,
    onSetReply: (ChatMessage?) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onToggleStar: (ChatMessage) -> Unit,
    onDeleteForEveryone: (ChatMessage) -> Unit,
    onDeleteForMe: (ChatMessage) -> Unit,
    onClearChat: () -> Unit,
    onSetDisappearing: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onStartCall: (Boolean) -> Unit,
    onOpenEncryptionInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chatColors = LocalChatColors.current
    val listState = rememberLazyListState()
    val voiceManager = remember(context) { VoiceNoteManager(context) }

    var draft by remember(conversation.id) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var inspectMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoCaption by remember { mutableStateOf("") }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1_000L)
                recordingSeconds++
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            pendingPhotoCaption = ""
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecording = voiceManager.startRecording()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        TopAppBar(
            navigationIcon = {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            },
            title = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenEncryptionInfo),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContactAvatar(
                        name = conversation.title,
                        colorArgb = conversation.avatarColorArgb,
                        avatarUri = conversation.avatarUri,
                        isGroup = conversation.isGroup,
                        isSelfVault = conversation.isSelfVault,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = conversation.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (conversation.securityVerified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Verified",
                                    tint = chatColors.verifiedBadge,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        val subtitle = when {
                            conversation.disappearingSeconds > 0L ->
                                "Disappearing • ${formatDisappearingLabel(conversation.disappearingSeconds)}"
                            conversation.isGroup && conversation.memberNames.isNotEmpty() ->
                                conversation.memberNames.joinToString(", ")
                            conversation.isSelfVault -> "Message yourself • AES-256-GCM"
                            else -> "End-to-end encrypted"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = { onStartCall(true) },
                    modifier = Modifier.testTag("chat_video_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.cd_video_call)
                    )
                }
                IconButton(
                    onClick = { onStartCall(false) },
                    modifier = Modifier.testTag("chat_audio_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = stringResource(R.string.cd_audio_call)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("chat_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.verify_security_code)) },
                            leadingIcon = { Icon(Icons.Filled.EnhancedEncryption, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenEncryptionInfo()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Disappearing messages") },
                            leadingIcon = { Icon(Icons.Filled.Timer, null) },
                            onClick = {
                                menuExpanded = false
                                showDisappearingDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (conversation.muted) "Unmute notifications" else "Mute notifications") },
                            onClick = {
                                menuExpanded = false
                                onToggleMute()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Clear chat") },
                            onClick = {
                                menuExpanded = false
                                showClearConfirm = true
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper_1796733220039),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(chatColors.wallpaperOverlay)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "e2ee_header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = chatColors.systemBannerBg,
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .clickable(onClick = onOpenEncryptionInfo)
                                .testTag("e2ee_banner_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = chatColors.systemBannerContent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.e2ee_banner),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chatColors.systemBannerContent,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    if (msg.type == MessageType.SYSTEM) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            ) {
                                Text(
                                    text = msg.plaintext,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        MessageBubbleRow(
                            message = msg,
                            isGroup = conversation.isGroup,
                            isPlayingAudio = playingAudioPath != null && playingAudioPath == msg.mediaUri,
                            onTogglePlayAudio = { path ->
                                voiceManager.togglePlayback(path) { active ->
                                    playingAudioPath = active
                                }
                            },
                            onLongClick = { selectedMessage = msg }
                        )
                    }
                }
            }
        }

        // Composer section
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(visible = replyingTo != null) {
                    replyingTo?.let { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (target.fromMe) "You" else target.senderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when {
                                        target.type == MessageType.IMAGE && target.plaintext.isBlank() -> "Photo"
                                        target.type == MessageType.VOICE -> "Voice note (${target.audioDurationSec}s)"
                                        else -> target.plaintext
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onSetReply(null) }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                            }
                        }
                    }
                }

                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Recording ${formatCallDuration(recordingSeconds)}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                voiceManager.stopRecording(discard = true)
                                isRecording = false
                            }
                        ) {
                            Text("Cancel")
                        }
                        Surface(
                            onClick = {
                                val result = voiceManager.stopRecording(discard = false)
                                isRecording = false
                                if (result != null) {
                                    onSendVoice(result.first, result.second)
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Send voice note",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.cd_attach_photo),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text(stringResource(R.string.type_message_hint)) },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_composer_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val hasText = draft.trim().isNotEmpty()
                        Surface(
                            onClick = {
                                if (hasText) {
                                    onSendText(draft)
                                    draft = ""
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        isRecording = voiceManager.startRecording()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(if (hasText) "send_message_button" else "record_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                                    contentDescription = stringResource(
                                        if (hasText) R.string.cd_send_message else R.string.cd_record_voice
                                    ),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Long-Press Action Sheet
    selectedMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                if (!msg.deletedForEveryone) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        QuickReactions.forEach { emoji ->
                            val isSelected = msg.reaction == emoji
                            Surface(
                                onClick = {
                                    onReact(msg, emoji)
                                    selectedMessage = null
                                },
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Filled.Reply,
                        label = stringResource(R.string.action_reply),
                        onClick = {
                            onSetReply(msg)
                            selectedMessage = null
                        }
                    )
                    if (msg.plaintext.isNotBlank() && msg.type == MessageType.TEXT) {
                        SheetActionRow(
                            icon = Icons.Filled.ContentCopy,
                            label = stringResource(R.string.action_copy),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Call-Viper message", msg.plaintext))
                                selectedMessage = null
                            }
                        )
                    }
                    SheetActionRow(
                        icon = if (msg.starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                        label = stringResource(if (msg.starred) R.string.action_unstar else R.string.action_star),
                        onClick = {
                            onToggleStar(msg)
                            selectedMessage = null
                        }
                    )
                    SheetActionRow(
                        icon = Icons.Filled.EnhancedEncryption,
                        label = stringResource(R.string.action_inspect_cipher),
                        onClick = {
                            inspectMessage = msg
                            selectedMessage = null
                        }
                    )
                    if (msg.fromMe) {
                        SheetActionRow(
                            icon = Icons.Filled.DeleteForever,
                            label = stringResource(R.string.delete_for_everyone),
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                onDeleteForEveryone(msg)
                                selectedMessage = null
                            }
                        )
                    }
                }
                SheetActionRow(
                    icon = Icons.Filled.Delete,
                    label = stringResource(R.string.delete_for_me),
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        onDeleteForMe(msg)
                        selectedMessage = null
                    }
                )
            }
        }
    }

    // AES-256-GCM Ciphertext Inspector
    inspectMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { inspectMessage = null },
            icon = { Icon(Icons.Filled.EnhancedEncryption, contentDescription = null) },
            title = { Text("AES-256-GCM Payload") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Stored encrypted inside local SQLite via ECDH P-256 shared secret derivation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Initialization Vector (12-byte IV)", style = MaterialTheme.typography.labelMedium)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = msg.rawIv.ifBlank { "(wiped)" },
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text("Ciphertext + GCM Auth Tag (Base64)", style = MaterialTheme.typography.labelMedium)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = msg.rawCiphertext.ifBlank { "(wiped)" },
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectMessage = null }) { Text("Done") }
            }
        )
    }

    // Disappearing messages picker
    if (showDisappearingDialog) {
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            title = { Text("Disappearing messages") },
            text = {
                Column {
                    Text(
                        text = "New encrypted messages in this chat will automatically expire after the selected timer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DisappearingOptions.forEach { (seconds, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetDisappearing(seconds)
                                    showDisappearingDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = conversation.disappearingSeconds == seconds,
                                onClick = {
                                    onSetDisappearing(seconds)
                                    showDisappearingDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDisappearingDialog = false }) { Text("Close") }
            }
        )
    }

    // Pending Photo Caption Dialog
    pendingPhotoUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Send encrypted photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = pendingPhotoCaption,
                        onValueChange = { pendingPhotoCaption = it },
                        placeholder = { Text("Add a caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSendPhoto(uri, pendingPhotoCaption)
                        pendingPhotoUri = null
                    },
                    modifier = Modifier.testTag("confirm_send_photo_button")
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all messages?") },
            text = { Text("All messages in \"${conversation.title}\" will be deleted from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearChat()
                        showClearConfirm = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    isGroup: Boolean,
    isPlayingAudio: Boolean,
    onTogglePlayAudio: (String) -> Unit,
    onLongClick: () -> Unit
) {
    val chatColors = LocalChatColors.current
    val bubbleBg = if (message.fromMe) chatColors.outgoingBubble else chatColors.incomingBubble
    val contentColor = if (message.fromMe) chatColors.onOutgoingBubble else chatColors.onIncomingBubble
    val shape = RoundedCornerShape(
        topStart = if (message.fromMe) 18.dp else 4.dp,
        topEnd = if (message.fromMe) 4.dp else 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 18.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleBg,
            shape = shape,
            shadowElevation = 0.8.dp,
            modifier = Modifier
                .widthIn(min = 84.dp, max = 310.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongClick
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                if (isGroup && !message.fromMe && !message.deletedForEveryone) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (!message.deletedForEveryone && message.replyPreview != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replySenderName ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = message.replyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when {
                    message.deletedForEveryone -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = contentColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.message_deleted_everyone),
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = contentColor.copy(alpha = 0.65f)
                            )
                        }
                    }
                    message.type == MessageType.IMAGE && !message.mediaUri.isNullOrBlank() -> {
                        AsyncImage(
                            model = File(message.mediaUri),
                            contentDescription = "Encrypted photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (message.plaintext.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message.plaintext,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor
                            )
                        }
                    }
                    message.type == MessageType.VOICE && !message.mediaUri.isNullOrBlank() -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Surface(
                                onClick = { onTogglePlayAudio(message.mediaUri) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlayingAudio) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlayingAudio) "Pause voice note" else "Play voice note",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                val bars = remember(message.id) {
                                    listOf(8, 16, 12, 22, 18, 10, 24, 14, 20, 11, 17, 13, 9, 19, 12, 8)
                                }
                                bars.forEach { h ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(h.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (isPlayingAudio) MaterialTheme.colorScheme.primary
                                                else contentColor.copy(alpha = 0.45f)
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatCallDuration(message.audioDurationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.78f)
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = message.plaintext,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.expiresAt != null && !message.deletedForEveryone) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Disappearing",
                            tint = contentColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    if (message.starred && !message.deletedForEveryone) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = formatBubbleTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = contentColor.copy(alpha = 0.62f)
                    )
                    if (message.fromMe && !message.deletedForEveryone) {
                        DeliveryTicks(status = message.status, size = 14.dp)
                    }
                }
            }
        }

        if (!message.reaction.isNullOrBlank() && !message.deletedForEveryone) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp)
            ) {
                Text(
                    text = message.reaction,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}
