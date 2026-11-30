package com.qlic.mobile.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.QlicBrand

@Composable
internal fun QlicAppHeader(
    accountName: String,
    openAlerts: Int,
    onDashboard: () -> Unit,
    onAlerts: () -> Unit,
    onAccount: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                QlicBrand(
                    Modifier.height(48.dp).clickable(role = Role.Button, onClick = onDashboard),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val alertsDescription = stringResource(R.string.header_alert_count, openAlerts)
                    IconButton(onClick = onAlerts, modifier = Modifier.semantics { contentDescription = alertsDescription }) {
                        BadgedBox(badge = {
                            if (openAlerts > 0) Badge { Text(if (openAlerts > 99) "99+" else openAlerts.toString()) }
                        }) {
                            Icon(painterResource(R.drawable.ic_alerts), contentDescription = null)
                        }
                    }
                    val accountDescription = stringResource(R.string.header_open_account)
                    IconButton(onClick = onAccount, modifier = Modifier.semantics { contentDescription = accountDescription }) {
                        Box(
                            modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                accountName.trim().firstOrNull()?.uppercase() ?: "Q",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
