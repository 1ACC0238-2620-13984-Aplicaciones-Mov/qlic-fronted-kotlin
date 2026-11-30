package com.qlic.mobile.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicBrand
import com.qlic.mobile.core.designsystem.QlicTextField
import com.qlic.mobile.feature.auth.domain.AuthError
import com.qlic.mobile.core.localization.AppLanguage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun AuthScreen(
    state: AuthUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onNameChanged: (String) -> Unit,
    onTermsChanged: (Boolean) -> Unit,
    onPasswordConfirmationChanged: (String) -> Unit = {},
    onResetTokenChanged: (String) -> Unit = {},
    onBeginPasswordReset: () -> Unit = {},
    onSubmit: () -> Unit,
    onModeChanged: (AuthMode) -> Unit,
    selectedLanguage: AppLanguage = AppLanguage.English,
    onLanguageSelected: (AppLanguage) -> Unit = {},
    onShowTerms: () -> Unit = {},
    onDismissTerms: () -> Unit = {},
    onBackToWelcome: (() -> Unit)? = null,
) {
    val isSignUp = state.mode == AuthMode.SignUp
    val isReset = state.mode == AuthMode.ResetRequest || state.mode == AuthMode.ResetConfirm
    val focusManager = LocalFocusManager.current
    var passwordVisible by remember(state.mode) { mutableStateOf(false) }
    val submit: () -> Unit = {
        focusManager.clearFocus()
        if (!state.isLoading) onSubmit()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (onBackToWelcome == null) Arrangement.End else Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBackToWelcome != null) {
                    TextButton(onClick = onBackToWelcome, modifier = Modifier.testTag("auth-back")) {
                        Text(stringResource(R.string.auth_back_to_welcome))
                    }
                }
                QlicLanguagePicker(selectedLanguage, onLanguageSelected)
            }
            QlicBrand()
            OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(if (isSignUp) R.string.auth_create_title else if (isReset) R.string.auth_reset_title else R.string.auth_welcome),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        stringResource(if (isSignUp) R.string.auth_create_description else if (isReset) R.string.auth_reset_description else R.string.auth_access_description),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.error?.let { error ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(error.stringResource()), modifier = Modifier.padding(12.dp))
                        }
                    }
                    if (isSignUp) {
                        QlicTextField(
                            value = state.fullName,
                            onValueChange = onNameChanged,
                            label = stringResource(R.string.auth_full_name),
                            modifier = Modifier.testTag("auth-name"),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                    }
                    QlicTextField(
                        value = state.email,
                        onValueChange = onEmailChanged,
                        label = stringResource(R.string.auth_email),
                        modifier = Modifier.testTag("auth-email"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    )
                    if (state.mode == AuthMode.ResetConfirm) {
                        QlicTextField(
                            value = state.resetToken,
                            onValueChange = onResetTokenChanged,
                            label = stringResource(R.string.auth_reset_token),
                            modifier = Modifier.testTag("auth-reset-token"),
                        )
                    }
                    if (state.mode != AuthMode.ResetRequest) QlicTextField(
                        value = state.password,
                        onValueChange = onPasswordChanged,
                        label = stringResource(R.string.auth_password),
                        modifier = Modifier.testTag("auth-password"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (isSignUp) focusManager.clearFocus() else submit() }),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    painterResource(if (passwordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.auth_hide_password else R.string.auth_show_password,
                                    ),
                                )
                            }
                        },
                    )
                    if (isSignUp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.acceptedTerms, onCheckedChange = onTermsChanged)
                            Text(stringResource(R.string.auth_accept_terms))
                        }
                        TextButton(onClick = onShowTerms, modifier = Modifier.testTag("auth-view-terms")) {
                            Text(stringResource(R.string.auth_view_terms))
                        }
                    }
                    if (state.mode == AuthMode.ResetConfirm) {
                        QlicTextField(
                            value = state.passwordConfirmation,
                            onValueChange = onPasswordConfirmationChanged,
                            label = stringResource(R.string.auth_reset_confirm_password),
                            modifier = Modifier.testTag("auth-reset-confirmation"),
                            visualTransformation = PasswordVisualTransformation(),
                        )
                    }
                    QlicButton(
                        text = stringResource(if (isSignUp) R.string.auth_create_account else if (isReset) R.string.auth_reset_submit else R.string.auth_sign_in),
                        onClick = submit,
                        enabled = !state.isLoading,
                        modifier = Modifier.testTag("auth-submit"),
                    )
                    TextButton(
                        onClick = { if (!isReset) onModeChanged(if (isSignUp) AuthMode.SignIn else AuthMode.SignUp) else onModeChanged(AuthMode.SignIn) },
                        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("auth-mode-toggle"),
                    ) {
                        Text(stringResource(if (isSignUp || isReset) R.string.auth_go_to_sign_in else R.string.auth_go_to_sign_up))
                    }
                    if (state.mode == AuthMode.SignIn) TextButton(onClick = onBeginPasswordReset) { Text(stringResource(R.string.auth_forgot_password)) }
                }
            }
        }
    }

    state.termsDialog?.let { TermsDialog(it, onShowTerms, onDismissTerms) }
}

@Composable
fun AccountSwitchDialog(
    state: AuthUiState,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val target = state.accountSwitch ?: return
    val accountLabel = target.accountName ?: stringResource(R.string.sharing_own_account)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_switch_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.auth_switch_description, accountLabel))
                state.error?.let {
                    Text(stringResource(it.stringResource()), color = MaterialTheme.colorScheme.error)
                }
                if (state.isLoading) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSubmit,
                enabled = !state.isLoading,
                modifier = Modifier.testTag("auth-switch-confirm"),
            ) { Text(stringResource(R.string.auth_sign_in)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isLoading) {
                Text(stringResource(R.string.account_cancel))
            }
        },
    )
}

@Composable
private fun TermsDialog(
    state: TermsUiState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text((state as? TermsUiState.Available)?.terms?.title ?: stringResource(R.string.auth_view_terms))
        },
        text = {
            when (state) {
                TermsUiState.Loading -> CircularProgressIndicator()
                TermsUiState.Unavailable -> Text(stringResource(R.string.auth_terms_unavailable))
                is TermsUiState.Available -> Column(
                    modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val locale = LocalConfiguration.current.locales[0]
                    val updated = runCatching {
                        LocalDate.parse(state.terms.updatedOn)
                            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                    }.getOrDefault(state.terms.updatedOn)
                    Text(stringResource(R.string.auth_terms_version, state.terms.version, updated))
                    Text(state.terms.content)
                }
            }
        },
        confirmButton = {
            if (state == TermsUiState.Unavailable) {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_close)) }
        },
    )
}

private fun AuthError.stringResource(): Int = when (this) {
    AuthError.InvalidName -> R.string.auth_error_name
    AuthError.InvalidEmail -> R.string.auth_error_email
    AuthError.InvalidPassword -> R.string.auth_error_password
    AuthError.TermsRequired -> R.string.auth_error_terms
    AuthError.Unauthorized -> R.string.auth_error_unauthorized
    AuthError.Forbidden -> R.string.auth_switch_access_denied
    AuthError.Network -> R.string.auth_error_network
    AuthError.Server -> R.string.auth_error_server
    AuthError.Unknown -> R.string.auth_error_unknown
}
