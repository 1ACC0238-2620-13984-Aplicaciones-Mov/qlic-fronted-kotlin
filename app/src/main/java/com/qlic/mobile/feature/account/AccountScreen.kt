package com.qlic.mobile.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.FeatureError
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicTextField
import com.qlic.mobile.feature.auth.domain.AccountPermission

data class AccountUiState(
    val fullName: String,
    val email: String,
    val accountId: String,
)

@Composable
fun AccountScreen(
    state: AccountUiState,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel? = null,
) {
    val profileState = if (viewModel != null) {
        val managedState by viewModel.state.collectAsStateWithLifecycle()
        managedState
    } else null
    val profile = profileState?.profile
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen-account")
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.account_title), style = MaterialTheme.typography.headlineMedium)
        if (viewModel == null) {
            Text(stringResource(R.string.account_read_only_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (profileState?.isLoading == true) CircularProgressIndicator()
        if (profileState?.draft != null && viewModel != null) {
            ProfileEditor(profileState, viewModel)
        } else {
            profileState?.error?.let {
                FeatureError(
                    message = stringResource(it.messageResource()),
                    onRetry = { viewModel?.retry() },
                    tag = "profile-error",
                )
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AccountField(R.string.account_full_name, profile?.fullName ?: state.fullName, "account-name")
                    AccountField(R.string.account_email, profile?.email ?: state.email, "account-email")
                    AccountField(R.string.account_identifier, profile?.accountId ?: state.accountId, "account-id")
                    if (profile != null) {
                        AccountField(R.string.account_premises_name, profile.accountName, "account-premises")
                        AccountField(R.string.account_phone, profile.phone.orEmpty(), "account-phone")
                        AccountField(
                            R.string.account_permission,
                            stringResource(profile.permission.labelResource()),
                            "account-permission",
                        )
                    }
                }
            }
            if (viewModel != null && profile != null) {
                TextButton(onClick = viewModel::edit, modifier = Modifier.testTag("profile-edit")) {
                    Text(stringResource(R.string.account_edit_profile))
                }
            }
        }
        if (profileState?.saved == true) Text(stringResource(R.string.account_profile_saved))
        QlicButton(
            text = stringResource(R.string.account_sign_out),
            onClick = onSignOut,
            modifier = Modifier.testTag("account-sign-out"),
        )
    }
}

@Composable
private fun ProfileEditor(state: ProfileUiState, viewModel: AccountViewModel) {
    val draft = state.draft ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QlicTextField(
                value = draft.fullName,
                onValueChange = viewModel::onNameChanged,
                label = stringResource(R.string.account_full_name),
            )
            QlicTextField(
                value = draft.phone.orEmpty(),
                onValueChange = viewModel::onPhoneChanged,
                label = stringResource(R.string.account_phone),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            if (state.profile?.permission == AccountPermission.Owner) {
                QlicTextField(
                    value = draft.accountName.orEmpty(),
                    onValueChange = viewModel::onAccountNameChanged,
                    label = stringResource(R.string.account_premises_name),
                )
            }
            state.error?.let {
                Text(stringResource(it.messageResource()), color = MaterialTheme.colorScheme.error)
            }
            QlicButton(
                text = stringResource(if (state.isSaving) R.string.common_saving else R.string.account_save_profile),
                onClick = viewModel::save,
                enabled = !state.isSaving,
            )
            TextButton(onClick = viewModel::cancelEdit, enabled = !state.isSaving) {
                Text(stringResource(R.string.account_cancel))
            }
        }
    }
}

private fun AccountPermission.labelResource() = when (this) {
    AccountPermission.Owner -> R.string.account_permission_owner
    AccountPermission.Operator -> R.string.sharing_permission_operator
    AccountPermission.Viewer -> R.string.sharing_permission_viewer
    AccountPermission.Unknown -> R.string.account_value_unavailable
}

private fun ProfileError.messageResource() = when (this) {
    ProfileError.InvalidInput -> R.string.account_profile_invalid
    ProfileError.Network -> R.string.auth_error_network
    ProfileError.Unauthorized -> R.string.sharing_error_session
    ProfileError.Forbidden -> R.string.sharing_error_forbidden
    ProfileError.Unavailable -> R.string.account_profile_unavailable
}

@Composable
private fun AccountField(label: Int, value: String, tag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
        Text(
            value.ifBlank { stringResource(R.string.account_value_unavailable) },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag(tag),
        )
    }
}
