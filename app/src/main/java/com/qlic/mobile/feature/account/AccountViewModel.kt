package com.qlic.mobile.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.auth.domain.AccountPermission
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProfileError { InvalidInput, Network, Unauthorized, Forbidden, Unavailable }

data class ProfileUiState(
    val profile: AccountProfile? = null,
    val draft: ProfileUpdate? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val error: ProfileError? = null,
)

class AccountViewModel(
    private val repository: AccountRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ProfileUiState())
    val state = mutableState.asStateFlow()

    init {
        load()
    }

    fun retry() {
        if (!mutableState.value.isLoading && !mutableState.value.isSaving) load()
    }

    fun edit() {
        mutableState.update { state ->
            val profile = state.profile ?: return@update state
            state.copy(
                draft = ProfileUpdate(profile.fullName, profile.phone, profile.accountName),
                saved = false,
                error = null,
            )
        }
    }

    fun cancelEdit() {
        mutableState.update { if (it.isSaving) it else it.copy(draft = null, error = null) }
    }

    fun onNameChanged(name: String) = changeDraft { copy(fullName = name) }

    fun onPhoneChanged(phone: String) = changeDraft { copy(phone = phone) }

    fun onAccountNameChanged(name: String) = changeDraft { copy(accountName = name) }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        val profile = current.profile ?: return
        if (current.isSaving) return

        val request = ProfileUpdate(
            fullName = draft.fullName.trim(),
            phone = draft.phone?.trim()?.takeIf { it.isNotEmpty() },
            accountName = draft.accountName?.trim()
                ?.takeIf { profile.permission == AccountPermission.Owner && it != profile.accountName },
        )
        if (request.fullName.isBlank() || request.fullName.length > 120 ||
            (request.phone?.length ?: 0) > 20 ||
            request.accountName?.let { it.isBlank() || it.length > 120 } == true
        ) {
            mutableState.update { it.copy(error = ProfileError.InvalidInput) }
            return
        }

        mutableState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch(dispatcher) {
            val result = repository.updateProfile(request)
            mutableState.update {
                if (result is ApiResult.Success) {
                    it.copy(profile = result.value, draft = null, isSaving = false, saved = true)
                } else {
                    it.copy(isSaving = false, error = result.toProfileError())
                }
            }
        }
    }

    private fun load() {
        mutableState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch(dispatcher) {
            val result = repository.getProfile()
            mutableState.update {
                if (result is ApiResult.Success) {
                    it.copy(profile = result.value, isLoading = false)
                } else {
                    it.copy(isLoading = false, error = result.toProfileError())
                }
            }
        }
    }

    private fun changeDraft(change: ProfileUpdate.() -> ProfileUpdate) {
        mutableState.update { state ->
            if (state.isSaving) state else state.copy(draft = state.draft?.change(), error = null)
        }
    }
}

private fun ApiResult<*>.toProfileError(): ProfileError = when (this) {
    ApiResult.NetworkError -> ProfileError.Network
    ApiResult.Unauthorized -> ProfileError.Unauthorized
    is ApiResult.Failure -> when (statusCode) {
        400 -> ProfileError.InvalidInput
        403 -> ProfileError.Forbidden
        else -> ProfileError.Unavailable
    }
    else -> ProfileError.Unavailable
}
