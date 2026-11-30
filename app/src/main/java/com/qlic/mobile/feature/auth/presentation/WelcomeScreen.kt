package com.qlic.mobile.feature.auth.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicLogo
import com.qlic.mobile.core.designsystem.QlicMinimumTouchTarget
import com.qlic.mobile.core.designsystem.QlicPrimary
import com.qlic.mobile.core.designsystem.QlicPrimaryDark
import com.qlic.mobile.core.localization.AppLanguage

@Composable
fun WelcomeScreen(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF092B8A), QlicPrimaryDark, QlicPrimary)))
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val viewport = maxHeight
        WaterRings(Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .testTag("welcome-screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            QlicLanguagePicker(selectedLanguage, onLanguageSelected, onBlue = true)
            QlicLogo(
                Modifier.widthIn(max = 248.dp).fillMaxWidth().aspectRatio(903f / 505f)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.auth_welcome),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.welcome_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE3ECFF),
                    textAlign = TextAlign.Center,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 5.dp,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QlicButton(
                        stringResource(R.string.auth_sign_in),
                        onSignIn,
                        Modifier.testTag("welcome-sign-in"),
                    )
                    OutlinedButton(
                        onClick = onCreateAccount,
                        modifier = Modifier.fillMaxWidth().heightIn(min = QlicMinimumTouchTarget)
                            .testTag("welcome-create-account"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) { Text(stringResource(R.string.auth_create_account)) }
                }
            }
        }
    }
}

@Composable
internal fun QlicLanguagePicker(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    onBlue: Boolean = false,
) {
    Surface(
        modifier = modifier,
        color = if (onBlue) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(3.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(AppLanguage.English to R.string.language_english, AppLanguage.SpanishLatinAmerica to R.string.language_spanish)
                .forEach { (language, label) ->
                    val selected = language == selectedLanguage
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        modifier = Modifier.clip(MaterialTheme.shapes.small)
                            .selectable(selected, role = Role.RadioButton, onClick = { onLanguageSelected(language) }),
                    ) {
                        Text(
                            stringResource(label),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp),
                            color = when {
                                selected -> MaterialTheme.colorScheme.primary
                                onBlue -> Color.White
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
        }
    }
}

@Composable
private fun WaterRings(modifier: Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width * 0.96f, size.height * 0.82f)
        listOf(0.33f, 0.56f, 0.79f).forEach { radius ->
            drawCircle(
                Color.White.copy(alpha = 0.1f),
                radius = size.width * radius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}
