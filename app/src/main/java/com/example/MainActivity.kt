package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.CipherChatDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.CipherChatRepository
import com.example.domain.MainTab
import com.example.ui.MainViewModel
import com.example.ui.components.NewConversationDialog
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.EncryptionVerificationSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarredMessagesScreen
import com.example.ui.screens.StatusScreen
import com.example.ui.screens.StatusViewerOverlay
import com.example.ui.theme.CipherChatTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = CipherChatDatabase.getInstance(applicationContext)
        val repository = CipherChatRepository(applicationContext, db)
        val preferences = UserPreferences(applicationContext)

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.factory(repository, preferences)
            )
            val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()

            CipherChatTheme(themeMode = userPrefs.themeMode) {
                CipherChatApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun CipherChatApp(viewModel: MainViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val filteredConversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val allConversations by viewModel.allConversations.collectAsStateWithLifecycle()
    val unreadCount by viewModel.totalUnreadCount.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val showStarred by viewModel.showStarred.collectAsStateWithLifecycle()
    val activeStatusList by viewModel.activeStatusList.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var showNewChatDialog by remember { mutableStateOf(false) }
    var showEncryptionSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                showStarred -> {
                    StarredMessagesScreen(
                        items = starredMessages,
                        onBack = viewModel::closeStarred,
                        onOpenConversation = viewModel::openConversation,
                        onUnstar = { viewModel.toggleStar(it.message) }
                    )
                }
                showSettings -> {
                    SettingsScreen(
                        prefs = userPrefs,
                        starredCount = starredMessages.size,
                        onBack = viewModel::closeSettings,
                        onUpdateProfile = viewModel::updateProfile,
                        onThemeModeChange = viewModel::setThemeMode,
                        onReadReceiptsChange = viewModel::setReadReceipts,
                        onDefaultDisappearingChange = viewModel::setDefaultDisappearing,
                        onRotateIdentityKey = viewModel::rotateIdentityKey,
                        onOpenStarred = viewModel::openStarred
                    )
                }
                !isExpanded && activeConversation != null -> {
                    val conv = activeConversation!!
                    ChatThreadScreen(
                        conversation = conv,
                        messages = activeMessages,
                        replyingTo = replyingTo,
                        showBackButton = true,
                        onBack = viewModel::closeConversation,
                        onSendText = viewModel::sendTextMessage,
                        onSendPhoto = viewModel::sendPhotoMessage,
                        onSendVoice = viewModel::sendVoiceMessage,
                        onSetReply = viewModel::setReplyingTo,
                        onReact = viewModel::reactToMessage,
                        onToggleStar = viewModel::toggleStar,
                        onDeleteForEveryone = viewModel::deleteMessageForEveryone,
                        onDeleteForMe = viewModel::deleteMessageForMe,
                        onClearChat = { viewModel.clearConversation(conv.id) },
                        onSetDisappearing = { viewModel.setDisappearingTimer(conv.id, it) },
                        onToggleMute = { viewModel.toggleMute(conv) },
                        onStartCall = { isVideo -> viewModel.startCall(conv, isVideo) },
                        onOpenEncryptionInfo = { showEncryptionSheet = true }
                    )
                }
                else -> {
                    if (isExpanded) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    FloatingActionButton(
                                        onClick = { showNewChatDialog = true },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_new_chat")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddComment,
                                            contentDescription = stringResource(R.string.cd_new_chat)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { TabIcon(tab = tab, selected = selected, unreadCount = unreadCount) },
                                        label = { Text(tabLabel(tab)) }
                                    )
                                }
                            }
                            VerticalDivider()
                            Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                                MainTabContent(
                                    selectedTab = selectedTab,
                                    conversations = filteredConversations,
                                    allConversations = allConversations,
                                    selectedConversationId = activeConversation?.id,
                                    searchQuery = searchQuery,
                                    chatFilter = chatFilter,
                                    showLocalBanner = !userPrefs.localBannerDismissed,
                                    myName = userPrefs.displayName,
                                    myAvatarUri = userPrefs.avatarUri,
                                    statuses = statuses,
                                    callLogs = callLogs,
                                    viewModel = viewModel,
                                    onOpenNewChat = { showNewChatDialog = true }
                                )
                            }
                            VerticalDivider()
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                val conv = activeConversation
                                if (conv != null) {
                                    ChatThreadScreen(
                                        conversation = conv,
                                        messages = activeMessages,
                                        replyingTo = replyingTo,
                                        showBackButton = false,
                                        onBack = viewModel::closeConversation,
                                        onSendText = viewModel::sendTextMessage,
                                        onSendPhoto = viewModel::sendPhotoMessage,
                                        onSendVoice = viewModel::sendVoiceMessage,
                                        onSetReply = viewModel::setReplyingTo,
                                        onReact = viewModel::reactToMessage,
                                        onToggleStar = viewModel::toggleStar,
                                        onDeleteForEveryone = viewModel::deleteMessageForEveryone,
                                        onDeleteForMe = viewModel::deleteMessageForMe,
                                        onClearChat = { viewModel.clearConversation(conv.id) },
                                        onSetDisappearing = { viewModel.setDisappearingTimer(conv.id, it) },
                                        onToggleMute = { viewModel.toggleMute(conv) },
                                        onStartCall = { isVideo -> viewModel.startCall(conv, isVideo) },
                                        onOpenEncryptionInfo = { showEncryptionSheet = true }
                                    )
                                } else {
                                    ExpandedDetailPlaceholder()
                                }
                            }
                        }
                    } else {
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            floatingActionButton = {
                                if (selectedTab == MainTab.CHATS) {
                                    FloatingActionButton(
                                        onClick = { showNewChatDialog = true },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.testTag("fab_new_chat")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddComment,
                                            contentDescription = stringResource(R.string.cd_new_chat)
                                        )
                                    }
                                }
                            },
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                TabIcon(
                                                    tab = tab,
                                                    selected = selected,
                                                    unreadCount = unreadCount
                                                )
                                            },
                                            label = { Text(tabLabel(tab)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                MainTabContent(
                                    selectedTab = selectedTab,
                                    conversations = filteredConversations,
                                    allConversations = allConversations,
                                    selectedConversationId = activeConversation?.id,
                                    searchQuery = searchQuery,
                                    chatFilter = chatFilter,
                                    showLocalBanner = !userPrefs.localBannerDismissed,
                                    myName = userPrefs.displayName,
                                    myAvatarUri = userPrefs.avatarUri,
                                    statuses = statuses,
                                    callLogs = callLogs,
                                    viewModel = viewModel,
                                    onOpenNewChat = { showNewChatDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            // Full-screen Status Viewer Overlay
            AnimatedVisibility(
                visible = activeStatusList != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                activeStatusList?.let { items ->
                    StatusViewerOverlay(
                        items = items,
                        onMarkViewed = viewModel::markStatusViewed,
                        onDelete = viewModel::deleteStatus,
                        onReply = viewModel::replyToStatus,
                        onClose = viewModel::closeStatusViewer
                    )
                }
            }

            // Full-screen Active Audio / Video Call Overlay
            AnimatedVisibility(
                visible = activeCall != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                activeCall?.let { call ->
                    ActiveCallOverlay(
                        call = call,
                        onToggleMute = viewModel::toggleCallMute,
                        onToggleSpeaker = viewModel::toggleCallSpeaker,
                        onToggleCamera = viewModel::toggleCallCamera,
                        onFlipCamera = viewModel::flipCallCamera,
                        onEndCall = viewModel::endCall
                    )
                }
            }

            // Snackbar overlay when inside full-screen thread or settings
            if (isExpanded || activeConversation != null || showSettings || showStarred) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    SnackbarHost(snackbarHostState)
                }
            }
        }
    }

    if (showNewChatDialog) {
        NewConversationDialog(
            onDismiss = { showNewChatDialog = false },
            onCreate = { title, phone, about, color, isGroup, members ->
                viewModel.createConversation(title, phone, about, color, isGroup, members)
                showNewChatDialog = false
            }
        )
    }

    if (showEncryptionSheet) {
        activeConversation?.let { conv ->
            EncryptionVerificationSheet(
                conversation = conv,
                onToggleVerified = { verified -> viewModel.setSecurityVerified(conv.id, verified) },
                onRotateKeys = { viewModel.rotateConversationKeys(conv.id) },
                onDismiss = { showEncryptionSheet = false }
            )
        }
    }
}

@Composable
private fun MainTabContent(
    selectedTab: MainTab,
    conversations: List<com.example.domain.ConversationItem>,
    allConversations: List<com.example.domain.ConversationItem>,
    selectedConversationId: Long?,
    searchQuery: String,
    chatFilter: com.example.domain.ChatFilter,
    showLocalBanner: Boolean,
    myName: String,
    myAvatarUri: String?,
    statuses: List<com.example.domain.StatusItem>,
    callLogs: List<com.example.domain.CallLogItem>,
    viewModel: MainViewModel,
    onOpenNewChat: () -> Unit
) {
    when (selectedTab) {
        MainTab.CHATS -> ChatsListScreen(
            conversations = conversations,
            selectedConversationId = selectedConversationId,
            searchQuery = searchQuery,
            activeFilter = chatFilter,
            showLocalBanner = showLocalBanner,
            onSearchChange = viewModel::updateSearchQuery,
            onFilterChange = viewModel::selectFilter,
            onDismissLocalBanner = viewModel::dismissLocalBanner,
            onOpenConversation = viewModel::openConversation,
            onTogglePin = viewModel::togglePin,
            onToggleMute = viewModel::toggleMute,
            onToggleUnread = viewModel::toggleUnread,
            onDeleteConversation = viewModel::deleteConversation,
            onStartCall = viewModel::startCall,
            onOpenSettings = viewModel::openSettings,
            onOpenStarred = viewModel::openStarred,
            onOpenNewChat = onOpenNewChat
        )
        MainTab.UPDATES -> StatusScreen(
            myName = myName,
            myAvatarUri = myAvatarUri,
            statuses = statuses,
            onPostTextStatus = viewModel::postTextStatus,
            onPostPhotoStatus = viewModel::postPhotoStatus,
            onViewStatuses = viewModel::openStatusViewer,
            onDeleteStatus = viewModel::deleteStatus
        )
        MainTab.CALLS -> CallsScreen(
            callLogs = callLogs,
            conversations = allConversations,
            onStartCall = viewModel::startCall,
            onCallbackLog = viewModel::startCallFromLog,
            onDeleteLog = viewModel::deleteCallLog,
            onClearLogs = viewModel::clearCallLogs
        )
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean, unreadCount: Int) {
    when (tab) {
        MainTab.CHATS -> {
            BadgedBox(
                badge = {
                    if (unreadCount > 0) {
                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                            Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat,
                    contentDescription = tabLabel(tab)
                )
            }
        }
        MainTab.UPDATES -> Icon(
            imageVector = if (selected) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
            contentDescription = tabLabel(tab)
        )
        MainTab.CALLS -> Icon(
            imageVector = if (selected) Icons.Filled.Call else Icons.Outlined.Call,
            contentDescription = tabLabel(tab)
        )
    }
}

@Composable
private fun tabLabel(tab: MainTab): String = when (tab) {
    MainTab.CHATS -> stringResource(R.string.tab_chats)
    MainTab.UPDATES -> stringResource(R.string.tab_updates)
    MainTab.CALLS -> stringResource(R.string.tab_calls)
}

@Composable
private fun ExpandedDetailPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.img_e2ee_hero_1796733218891),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(280.dp)
                    .height(158.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Call-Viper",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Select a conversation to view end-to-end encrypted messages, share media, or start a call.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Protected with ECDH P-256 & AES-256-GCM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
