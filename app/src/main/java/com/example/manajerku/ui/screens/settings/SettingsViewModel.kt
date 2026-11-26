package com.example.manajerku.ui.screens.settings

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.manajerku.data.model.UserProfile
import com.example.manajerku.data.repository.AuthRepository
import com.example.manajerku.data.repository.BackupRepository
import com.example.manajerku.utils.Resource
import com.example.manajerku.utils.ThemeManager
import com.example.manajerku.utils.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isDarkTheme: Boolean = false,
    val isNotificationsEnabled: Boolean = true,
    val lastBackupTime: Long = 0L,
    val isAutoBackupEnabled: Boolean = false,
    val isDriveConnected: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val PREF_SETTINGS = "manajerku_user_settings"
    private val KEY_NOTIFICATIONS = "pref_notifications"

    val currentUser: StateFlow<UserProfile?> = authRepository.authState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = authRepository.getCurrentUser()
        )

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun loadSettings(context: Context) {
        val pref = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
        val mode = ThemeManager.themeMode.value
        val notif = pref.getBoolean(KEY_NOTIFICATIONS, true)
        val lastTime = backupRepository.getLastBackupTime(context)
        val autoBackup = backupRepository.isAutoBackupEnabled(context)

        _uiState.value = _uiState.value.copy(
            themeMode = mode,
            isDarkTheme = ThemeManager.isDark(mode, false),
            isNotificationsEnabled = notif,
            lastBackupTime = lastTime,
            isAutoBackupEnabled = autoBackup
        )
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        ThemeManager.setThemeMode(context, mode)
        _uiState.value = _uiState.value.copy(
            themeMode = mode,
            isDarkTheme = ThemeManager.isDark(mode, false)
        )
    }

    fun setDarkTheme(context: Context, isDark: Boolean) {
        setThemeMode(context, if (isDark) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        val pref = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
        pref.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _uiState.value = _uiState.value.copy(isNotificationsEnabled = enabled)
    }

    fun setAutoBackup(context: Context, enabled: Boolean) {
        backupRepository.setAutoBackupEnabled(context, enabled)
        _uiState.value = _uiState.value.copy(isAutoBackupEnabled = enabled)
    }

    fun performManualExport(context: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val jsonRes = backupRepository.exportDataToJson()) {
                is Resource.Success -> {
                    when (val fileRes = backupRepository.saveBackupToFile(context, jsonRes.data)) {
                        is Resource.Success -> {
                            val now = System.currentTimeMillis()
                            backupRepository.setLastBackupTime(context, now)
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                lastBackupTime = now,
                                successMessage = "File cadangan JSON berhasil dibuat: ${fileRes.data.name}"
                            )

                            // Open Share dialog
                            shareBackupFile(context, fileRes.data)
                        }
                        is Resource.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                errorMessage = fileRes.message
                            )
                        }
                        is Resource.Loading -> {}
                    }
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = jsonRes.message
                    )
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun performRestoreFromJson(jsonString: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val res = backupRepository.importDataFromJson(jsonString)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = res.data
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = res.message
                    )
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            successMessage = null
        )
    }

    private fun shareBackupFile(context: Context, file: java.io.File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Simpan / Bagikan Cadangan Manajerku"))
        } catch (_: Exception) {
            // Sharing dialog is optional
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val backupRepository: BackupRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                return SettingsViewModel(authRepository, backupRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
