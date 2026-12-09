package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeAccountEntity
import com.example.ui.theme.LocalIcynigmaGlassTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImeAuthSheet(
    gateReason: String?,
    activeAccount: ImeAccountEntity?,
    savedAccounts: List<ImeAccountEntity>,
    onSignIn: (handle: String, displayName: String, avatarId: Int) -> Unit,
    onSwitchAccount: (Long) -> Unit,
    onSignOutToGuest: () -> Unit,
    onDismiss: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val errorColor = MaterialTheme.colorScheme.error
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var handle by remember(activeAccount) {
        mutableStateOf(activeAccount?.handle ?: "inomokgoko")
    }
    var displayName by remember(activeAccount) {
        mutableStateOf(activeAccount?.displayName ?: "IME Operative")
    }
    var selectedAvatarId by remember(activeAccount) {
        mutableIntStateOf(activeAccount?.avatarId ?: 1)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = surfaceColor,
        contentColor = onSurfaceColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IcynigmaLogoMark(modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = if (activeAccount == null) "IME Account Access" else "IME Operative Profile",
                            style = MaterialTheme.typography.titleLarge,
                            color = onSurfaceColor
                        )
                        Text(
                            text = "Unlocks Vision, Files, Live NIGMA-01 & Memory",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryColor
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ime_auth_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close IME sheet", tint = onSurfaceVariantColor)
                }
            }

            if (!gateReason.isNullOrBlank()) {
                Surface(
                    color = errorColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, errorColor.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = gateReason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceColor,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (savedAccounts.isNotEmpty()) {
                Text(
                    text = "SAVED LOCAL PROFILES",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariantColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedAccounts.take(3).forEach { acc ->
                        val isCurrent = activeAccount?.id == acc.id
                        Surface(
                            color = if (isCurrent) primaryColor.copy(alpha = 0.14f) else surfaceVariantColor,
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) primaryColor else outlineColor
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSwitchAccount(acc.id) }
                                .testTag("switch_ime_account_${acc.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CyberAvatarPortrait(
                                    avatarId = acc.avatarId,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "@${acc.handle}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("IME Handle") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = onSurfaceColor,
                        unfocusedTextColor = onSurfaceColor,
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = outlineColor,
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = onSurfaceVariantColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ime_handle_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = onSurfaceColor,
                        unfocusedTextColor = onSurfaceColor,
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = outlineColor,
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = onSurfaceVariantColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ime_display_name_input")
                )
            }

            Text(
                text = "OPERATIVE AVATAR STATES (4 MALE • 4 FEMALE)",
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariantColor
            )

            AvatarStatesContainer(
                selectedAvatarId = selectedAvatarId,
                onSelectAvatar = { selectedAvatarId = it.id },
                showActiveBanner = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeAccount != null) {
                    OutlinedButton(
                        onClick = onSignOutToGuest,
                        border = BorderStroke(1.dp, errorColor.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = errorColor),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sign_out_guest_button")
                    ) {
                        Text("Guest Mode")
                    }
                }
                Button(
                    onClick = { onSignIn(handle, displayName, selectedAvatarId) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ime_sign_in_confirm_button")
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (activeAccount == null) "Activate IME Account" else "Save IME Profile",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
