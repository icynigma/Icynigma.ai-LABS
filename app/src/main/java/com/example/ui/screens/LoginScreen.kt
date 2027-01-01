package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeAccountEntity
import com.example.firebase.GoogleAuthManager
import com.example.ui.AppUiState
import com.example.ui.base.ObsidianPanel
import com.example.ui.components.CyberAvatarPortrait
import com.example.ui.components.IcynigmaLogoMark
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.google.firebase.auth.FirebaseUser

@Composable
fun LoginScreen(
    state: AppUiState,
    onGoogleAuthSuccess: (FirebaseUser) -> Unit,
    onGoogleAuthError: (String) -> Unit,
    onGoogleSignedOut: () -> Unit,
    onOpenLocalProfile: (String?) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalIcynigmaGlassTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("login_scroll_area"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("login_page"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(156.dp)
                    .clip(CircleShape)
                    .background(primary.copy(alpha = if (glass.isLight) 0.08f else 0.12f))
                    .border(BorderStroke(1.dp, glass.specularBorderBrush), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                    val radius = size.minDimension * 0.42f
                    drawCircle(
                        color = primary.copy(alpha = 0.24f),
                        radius = radius,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                    )
                    drawArc(
                        color = primary.copy(alpha = 0.8f),
                        startAngle = 205f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(size.width / 2 - radius, size.height / 2 - radius),
                        size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }
                IcynigmaLogoMark(modifier = Modifier.size(72.dp))
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = "ICYNIGMA  /  PERSONAL",
                style = MaterialTheme.typography.labelMedium,
                color = primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your mind.\nOn your terms.",
                style = MaterialTheme.typography.displaySmall,
                color = onSurface,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Sign in to sync your world, or keep exploring locally. Your companion works offline, too.",
                style = MaterialTheme.typography.bodyLarge,
                color = onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(Modifier.height(26.dp))
            ObsidianPanel(maxWidth = 560.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.isCloudSignedIn) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = if (state.isCloudSignedIn) glass.statusPositiveColor else primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isCloudSignedIn) "Cloud link established" else "Optional cloud sync",
                            style = MaterialTheme.typography.titleMedium,
                            color = onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.cloudUserEmail
                                ?: if (state.isCloudSignedIn) state.cloudUserDisplayName.orEmpty()
                                else "Google sign-in keeps your settings and memories in sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (state.isCloudSignedIn) {
                    Surface(
                        color = glass.statusPositiveColor.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = state.cloudSyncStatus,
                            color = onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_continue_button")
                    ) {
                        Text("Enter your workspace", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            isSigningIn = true
                            GoogleAuthManager.launchInteractiveGoogleSignIn(
                                context = context,
                                scope = scope,
                                onAuthSuccess = { user ->
                                    isSigningIn = false
                                    onGoogleAuthSuccess(user)
                                },
                                onAuthError = { message ->
                                    isSigningIn = false
                                    onGoogleAuthError(message)
                                },
                                onAuthCancelled = { isSigningIn = false }
                            )
                        },
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_google_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSigningIn) "Connecting securely..." else "Continue with Google",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenLocalProfile(null) },
                        border = BorderStroke(1.dp, glass.panelBorderColor),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("login_local_profile_button")
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isImeSignedIn) "Manage profile" else "Local profile")
                    }
                    if (state.isCloudSignedIn) {
                        OutlinedButton(
                            onClick = {
                                GoogleAuthManager.signOut(context, scope, onGoogleSignedOut)
                            },
                            border = BorderStroke(1.dp, glass.panelBorderColor),
                            modifier = Modifier.height(48.dp).testTag("login_sign_out_button")
                        ) {
                            Text("Sign out")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            state.activeAccount?.let { account ->
                LocalProfileCard(account = account, onOpenProfile = { onOpenLocalProfile(null) })
                Spacer(Modifier.height(12.dp))
            }
            OutlinedButton(
                onClick = onContinue,
                border = BorderStroke(1.dp, glass.panelBorderColor),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_offline_button")
            ) {
                Text("Continue without cloud sign-in", color = onSurface)
            }
            Text(
                text = "Local-first by design  •  Your device stays yours",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textMutedColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun LocalProfileCard(account: ImeAccountEntity, onOpenProfile: () -> Unit) {
    val glass = LocalIcynigmaGlassTokens.current
    Surface(
        color = glass.panelContainerColor.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, glass.specularBorderBrush),
        shape = MaterialTheme.shapes.medium,
        onClick = onOpenProfile,
        modifier = Modifier.fillMaxWidth().testTag("login_active_local_profile")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CyberAvatarPortrait(avatarId = account.avatarId, modifier = Modifier.size(40.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.displayName, style = MaterialTheme.typography.titleSmall)
                Text("@${account.handle}  •  on-device profile", style = MaterialTheme.typography.bodySmall)
            }
            Icon(
                Icons.Default.ArrowForward,
                contentDescription = "Manage local profile",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
