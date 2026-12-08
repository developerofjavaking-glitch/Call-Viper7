package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.crypto.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cipherchat_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserProfilePrefs(
    val displayName: String = "You",
    val about: String = "Available • Protected with AES-256-GCM",
    val phoneLabel: String = "Local device profile",
    val avatarUri: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val readReceipts: Boolean = true,
    val defaultDisappearingSec: Long = 0L,
    val identityPublicKey: String = "",
    val localBannerDismissed: Boolean = false
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ABOUT = stringPreferencesKey("about")
        val PHONE_LABEL = stringPreferencesKey("phone_label")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        val DEFAULT_DISAPPEARING = longPreferencesKey("default_disappearing_sec")
        val IDENTITY_PUBLIC_KEY = stringPreferencesKey("identity_public_key")
        val IDENTITY_PRIVATE_KEY = stringPreferencesKey("identity_private_key")
        val LOCAL_BANNER_DISMISSED = booleanPreferencesKey("local_banner_dismissed")
    }

    val prefsFlow: Flow<UserProfilePrefs> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM
        UserProfilePrefs(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "You",
            about = prefs[Keys.ABOUT] ?: "Available • Protected with AES-256-GCM",
            phoneLabel = prefs[Keys.PHONE_LABEL] ?: "Local device profile",
            avatarUri = prefs[Keys.AVATAR_URI],
            themeMode = mode,
            readReceipts = prefs[Keys.READ_RECEIPTS] ?: true,
            defaultDisappearingSec = prefs[Keys.DEFAULT_DISAPPEARING] ?: 0L,
            identityPublicKey = prefs[Keys.IDENTITY_PUBLIC_KEY] ?: "",
            localBannerDismissed = prefs[Keys.LOCAL_BANNER_DISMISSED] ?: false
        )
    }

    suspend fun ensureIdentityKey() {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.IDENTITY_PUBLIC_KEY].isNullOrBlank()) {
                val pair = CryptoManager.generateEcKeyPair()
                prefs[Keys.IDENTITY_PUBLIC_KEY] = pair.publicKeyBase64
                prefs[Keys.IDENTITY_PRIVATE_KEY] = pair.privateKeyBase64
            }
        }
    }

    suspend fun rotateIdentityKey() {
        val pair = CryptoManager.generateEcKeyPair()
        context.dataStore.edit { prefs ->
            prefs[Keys.IDENTITY_PUBLIC_KEY] = pair.publicKeyBase64
            prefs[Keys.IDENTITY_PRIVATE_KEY] = pair.privateKeyBase64
        }
    }

    suspend fun updateProfile(name: String, about: String, phoneLabel: String, avatarUri: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "You" }
            prefs[Keys.ABOUT] = about.trim().ifEmpty { "Available" }
            prefs[Keys.PHONE_LABEL] = phoneLabel.trim().ifEmpty { "Local device profile" }
            if (avatarUri != null) {
                prefs[Keys.AVATAR_URI] = avatarUri
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setReadReceipts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.READ_RECEIPTS] = enabled }
    }

    suspend fun setDefaultDisappearing(seconds: Long) {
        context.dataStore.edit { it[Keys.DEFAULT_DISAPPEARING] = seconds }
    }

    suspend fun dismissLocalBanner() {
        context.dataStore.edit { it[Keys.LOCAL_BANNER_DISMISSED] = true }
    }
}
