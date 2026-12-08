package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.crypto.CryptoManager
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserProfilePrefs
import com.example.data.repository.CipherChatRepository
import com.example.domain.ActiveCallState
import com.example.domain.CallDirection
import com.example.domain.CallLogItem
import com.example.domain.ChatFilter
import com.example.domain.ChatMessage
import com.example.domain.ConversationItem
import com.example.domain.MainTab
import com.example.domain.MessageType
import com.example.domain.StarredMessageItem
import com.example.domain.StatusItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: CipherChatRepository,
    private val preferences: UserPreferences
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.CHATS)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _selectedConversationId = MutableStateFlow<Long?>(null)
    val selectedConversationId: StateFlow<Long?> = _selectedConversationId.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showStarred = MutableStateFlow(false)
    val showStarred: StateFlow<Boolean> = _showStarred.asStateFlow()

    private val _activeStatusList = MutableStateFlow<List<StatusItem>?>(null)
    val activeStatusList: StateFlow<List<StatusItem>?> = _activeStatusList.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallState?>(null)
    val activeCall: StateFlow<ActiveCallState?> = _activeCall.asStateFlow()

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var callTimerJob: Job? = null

    val userPrefs: StateFlow<UserProfilePrefs> = preferences.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserProfilePrefs())

    val allConversations: StateFlow<List<ConversationItem>> = repository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredConversations: StateFlow<List<ConversationItem>> = combine(
        allConversations,
        _searchQuery,
        _chatFilter
    ) { list, query, filter ->
        val q = query.trim().lowercase()
        list.filter { item ->
            val matchesFilter = when (filter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> item.unreadCount > 0
                ChatFilter.PINNED -> item.pinned
                ChatFilter.GROUPS -> item.isGroup
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.lastMessagePreview.lowercase().contains(q) ||
                item.phoneOrHandle.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalUnreadCount: StateFlow<Int> = allConversations
        .combine(flowOf(Unit)) { list, _ -> list.sumOf { it.unreadCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val activeConversation: StateFlow<ConversationItem?> = _selectedConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.observeConversation(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeMessages: StateFlow<List<ChatMessage>> = _selectedConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val starredMessages: StateFlow<List<StarredMessageItem>> = repository.observeStarredMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val statuses: StateFlow<List<StatusItem>> = repository.observeStatuses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callLogs: StateFlow<List<CallLogItem>> = repository.observeCallLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            preferences.ensureIdentityKey()
            repository.initializeIfNeeded()
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun openConversation(id: Long) {
        _selectedConversationId.value = id
        _replyingTo.value = null
        _showSettings.value = false
        _showStarred.value = false
        viewModelScope.launch {
            repository.markConversationRead(id)
        }
    }

    fun closeConversation() {
        _selectedConversationId.value = null
        _replyingTo.value = null
    }

    fun openSettings() {
        _showSettings.value = true
        _showStarred.value = false
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun openStarred() {
        _showStarred.value = true
    }

    fun closeStarred() {
        _showStarred.value = false
    }

    fun setReplyingTo(message: ChatMessage?) {
        _replyingTo.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun showNotice(msg: String) {
        _snackbarMessage.value = msg
    }

    fun createConversation(
        title: String,
        phoneOrHandle: String,
        about: String,
        avatarColorArgb: Long,
        isGroup: Boolean,
        members: List<String> = emptyList()
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.createConversation(
                title = title,
                phoneOrHandle = phoneOrHandle,
                about = about,
                avatarColorArgb = avatarColorArgb,
                isGroup = isGroup,
                members = members,
                defaultDisappearingSec = userPrefs.value.defaultDisappearingSec
            )
            openConversation(id)
            showNotice(if (isGroup) "Encrypted group created" else "Encrypted chat created")
        }
    }

    fun sendTextMessage(text: String) {
        val convId = _selectedConversationId.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val reply = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = convId,
                text = trimmed,
                senderName = userPrefs.value.displayName,
                fromMe = true,
                type = MessageType.TEXT,
                replyTo = reply,
                readReceiptsEnabled = userPrefs.value.readReceipts
            )
        }
    }

    fun sendPhotoMessage(sourceUri: Uri, caption: String = "") {
        val convId = _selectedConversationId.value ?: return
        val reply = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            val savedPath = repository.copyMediaToInternal(sourceUri, "chat")
            if (savedPath == null) {
                showNotice("Could not attach selected image")
                return@launch
            }
            repository.sendMessage(
                conversationId = convId,
                text = caption.trim(),
                senderName = userPrefs.value.displayName,
                fromMe = true,
                type = MessageType.IMAGE,
                mediaUri = savedPath,
                replyTo = reply,
                readReceiptsEnabled = userPrefs.value.readReceipts
            )
        }
    }

    fun sendVoiceMessage(filePath: String, durationSec: Int) {
        val convId = _selectedConversationId.value ?: return
        val reply = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = convId,
                text = "Voice note (${durationSec}s)",
                senderName = userPrefs.value.displayName,
                fromMe = true,
                type = MessageType.VOICE,
                mediaUri = filePath,
                audioDurationSec = durationSec,
                replyTo = reply,
                readReceiptsEnabled = userPrefs.value.readReceipts
            )
        }
    }

    fun deleteMessageForEveryone(message: ChatMessage) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(message.conversationId, message.id)
            showNotice("Message deleted for everyone")
        }
    }

    fun deleteMessageForMe(message: ChatMessage) {
        viewModelScope.launch {
            repository.deleteMessageForMe(message.conversationId, message.id)
            showNotice("Message removed from this device")
        }
    }

    fun clearConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.clearConversationMessages(conversationId)
            showNotice("Chat cleared")
        }
    }

    fun reactToMessage(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            val next = if (message.reaction == emoji) null else emoji
            repository.setReaction(message.id, next)
        }
    }

    fun toggleStar(message: ChatMessage) {
        viewModelScope.launch {
            repository.toggleStar(message.id, message.starred)
            showNotice(if (message.starred) "Removed from starred" else "Message starred")
        }
    }

    fun togglePin(conv: ConversationItem) {
        viewModelScope.launch { repository.togglePin(conv.id, conv.pinned) }
    }

    fun toggleMute(conv: ConversationItem) {
        viewModelScope.launch { repository.toggleMute(conv.id, conv.muted) }
    }

    fun toggleUnread(conv: ConversationItem) {
        viewModelScope.launch { repository.toggleUnread(conv.id, conv.unreadCount) }
    }

    fun deleteConversation(conv: ConversationItem) {
        viewModelScope.launch {
            if (_selectedConversationId.value == conv.id) {
                _selectedConversationId.value = null
            }
            repository.deleteConversation(conv.id)
            showNotice("Chat deleted")
        }
    }

    fun setDisappearingTimer(conversationId: Long, seconds: Long) {
        viewModelScope.launch {
            repository.setDisappearingTimer(conversationId, seconds)
        }
    }

    fun setSecurityVerified(conversationId: Long, verified: Boolean) {
        viewModelScope.launch {
            repository.toggleSecurityVerified(conversationId, verified)
            showNotice(if (verified) "Security code marked verified" else "Verification cleared")
        }
    }

    fun rotateConversationKeys(conversationId: Long) {
        viewModelScope.launch {
            repository.rotateConversationKeys(conversationId)
            showNotice("New ECDH P-256 session keys generated")
        }
    }

    // Status actions
    fun postTextStatus(caption: String, startArgb: Long, endArgb: Long) {
        if (caption.isBlank()) return
        viewModelScope.launch {
            repository.postStatus(
                authorName = userPrefs.value.displayName,
                caption = caption,
                backgroundStartArgb = startArgb,
                backgroundEndArgb = endArgb,
                imageUri = null
            )
            showNotice("Status update posted (24h)")
        }
    }

    fun postPhotoStatus(uri: Uri, caption: String) {
        viewModelScope.launch {
            val path = repository.copyMediaToInternal(uri, "status")
            if (path == null) {
                showNotice("Could not load photo")
                return@launch
            }
            repository.postStatus(
                authorName = userPrefs.value.displayName,
                caption = caption,
                backgroundStartArgb = 0xFF0A120FL,
                backgroundEndArgb = 0xFF0B4F3AL,
                imageUri = path
            )
            showNotice("Photo status posted (24h)")
        }
    }

    fun openStatusViewer(items: List<StatusItem>) {
        if (items.isNotEmpty()) {
            _activeStatusList.value = items
        }
    }

    fun closeStatusViewer() {
        _activeStatusList.value = null
    }

    fun markStatusViewed(statusId: Long) {
        viewModelScope.launch { repository.markStatusViewed(statusId) }
    }

    fun deleteStatus(statusId: Long) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
            val remaining = _activeStatusList.value?.filterNot { it.id == statusId }
            _activeStatusList.value = if (remaining.isNullOrEmpty()) null else remaining
            showNotice("Status deleted")
        }
    }

    fun replyToStatus(status: StatusItem, replyText: String) {
        val trimmed = replyText.trim()
        if (trimmed.isEmpty()) return
        val targetConvId = status.conversationId ?: allConversations.value.firstOrNull { it.isSelfVault }?.id
        if (targetConvId == null) return
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = targetConvId,
                text = "Replied to status: \"$trimmed\"",
                senderName = userPrefs.value.displayName,
                fromMe = true,
                type = MessageType.TEXT,
                readReceiptsEnabled = userPrefs.value.readReceipts
            )
            showNotice("Encrypted reply saved to chat")
        }
    }

    // Call actions
    fun startCall(conversation: ConversationItem, isVideo: Boolean) {
        val code = CryptoManager.generateSafetyNumber(
            conversation.myPublicKey,
            conversation.peerPublicKey
        ).take(2).joinToString(" ")
        beginCall(
            ActiveCallState(
                conversationId = conversation.id,
                contactName = conversation.title,
                avatarColorArgb = conversation.avatarColorArgb,
                avatarUri = conversation.avatarUri,
                isVideo = isVideo,
                isSpeakerOn = isVideo,
                isCameraEnabled = isVideo,
                safetyShortCode = code
            )
        )
    }

    fun startCallFromLog(log: CallLogItem, isVideo: Boolean) {
        val conv = log.conversationId?.let { id -> allConversations.value.firstOrNull { it.id == id } }
        if (conv != null) {
            startCall(conv, isVideo)
        } else {
            beginCall(
                ActiveCallState(
                    conversationId = log.conversationId,
                    contactName = log.contactName,
                    avatarColorArgb = log.avatarColorArgb,
                    avatarUri = log.avatarUri,
                    isVideo = isVideo,
                    isSpeakerOn = isVideo,
                    isCameraEnabled = isVideo,
                    safetyShortCode = "AES-256"
                )
            )
        }
    }

    private fun beginCall(state: ActiveCallState) {
        callTimerJob?.cancel()
        _activeCall.value = state
        callTimerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                _activeCall.update { current ->
                    current?.copy(elapsedSeconds = current.elapsedSeconds + 1)
                }
            }
        }
    }

    fun toggleCallMute() {
        _activeCall.update { it?.copy(isMuted = !it.isMuted) }
    }

    fun toggleCallSpeaker() {
        _activeCall.update { it?.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun toggleCallCamera() {
        _activeCall.update {
            if (it == null) null
            else if (!it.isVideo) it.copy(isVideo = true, isCameraEnabled = true, isSpeakerOn = true)
            else it.copy(isCameraEnabled = !it.isCameraEnabled)
        }
    }

    fun flipCallCamera() {
        _activeCall.update { it?.copy(isFrontCamera = !it.isFrontCamera) }
    }

    fun endCall() {
        callTimerJob?.cancel()
        callTimerJob = null
        val finished = _activeCall.value ?: return
        _activeCall.value = null
        viewModelScope.launch {
            repository.logCall(
                conversationId = finished.conversationId,
                contactName = finished.contactName,
                avatarColorArgb = finished.avatarColorArgb,
                avatarUri = finished.avatarUri,
                isVideo = finished.isVideo,
                direction = CallDirection.OUTGOING,
                durationSeconds = finished.elapsedSeconds
            )
        }
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch { repository.deleteCallLog(id) }
    }

    fun clearCallLogs() {
        viewModelScope.launch {
            repository.clearCallLogs()
            showNotice("Call log cleared")
        }
    }

    // Preferences
    fun updateProfile(name: String, about: String, phoneLabel: String, newAvatarUri: Uri?) {
        viewModelScope.launch {
            val savedAvatar = newAvatarUri?.let { repository.copyMediaToInternal(it, "avatar") }
            preferences.updateProfile(name, about, phoneLabel, savedAvatar)
            showNotice("Profile updated")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setReadReceipts(enabled: Boolean) {
        viewModelScope.launch { preferences.setReadReceipts(enabled) }
    }

    fun setDefaultDisappearing(seconds: Long) {
        viewModelScope.launch { preferences.setDefaultDisappearing(seconds) }
    }

    fun rotateIdentityKey() {
        viewModelScope.launch {
            preferences.rotateIdentityKey()
            showNotice("Identity key rotated")
        }
    }

    fun dismissLocalBanner() {
        viewModelScope.launch { preferences.dismissLocalBanner() }
    }

    override fun onCleared() {
        super.onCleared()
        callTimerJob?.cancel()
    }

    companion object {
        fun factory(
            repository: CipherChatRepository,
            preferences: UserPreferences
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(repository, preferences) as T
            }
        }
    }
}
