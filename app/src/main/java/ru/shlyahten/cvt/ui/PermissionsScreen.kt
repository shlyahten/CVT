package ru.shlyahten.cvt.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.shlyahten.cvt.R

@Immutable
data class PermissionsState(
    val bluetoothGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val overlayGranted: Boolean = false,
) {
    val canProceed: Boolean get() = bluetoothGranted
    val allEssentialGranted: Boolean get() = bluetoothGranted && notificationsGranted
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PermissionsScreen(
    state: PermissionsState,
    onRequestBluetooth: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestAll: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        modifier = modifier.background(colors.background),
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.permissions_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainerLow,
                    titleContentColor = colors.onSurface,
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            val isLandscape = maxWidth >= 600.dp

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.primary,
                            )
                            Text(
                                text = stringResource(R.string.permissions_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        BottomActionButtons(
                            state = state,
                            onRequestAll = onRequestAll,
                            onContinue = onContinue,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PermissionCardsList(
                            state = state,
                            onRequestBluetooth = onRequestBluetooth,
                            onRequestNotifications = onRequestNotifications,
                            onRequestOverlay = onRequestOverlay,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.permissions_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )

                    PermissionCardsList(
                        state = state,
                        onRequestBluetooth = onRequestBluetooth,
                        onRequestNotifications = onRequestNotifications,
                        onRequestOverlay = onRequestOverlay,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    BottomActionButtons(
                        state = state,
                        onRequestAll = onRequestAll,
                        onContinue = onContinue,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionCardsList(
    state: PermissionsState,
    onRequestBluetooth: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PermissionItemCard(
            title = stringResource(R.string.permissions_bt_title),
            description = stringResource(R.string.permissions_bt_desc),
            isGranted = state.bluetoothGranted,
            isMandatory = true,
            buttonText = stringResource(R.string.permissions_bt_btn),
            onActionClick = onRequestBluetooth,
        )

        if (Build.VERSION.SDK_INT >= 33) {
            PermissionItemCard(
                title = stringResource(R.string.permissions_notif_title),
                description = stringResource(R.string.permissions_notif_desc),
                isGranted = state.notificationsGranted,
                isMandatory = false,
                buttonText = stringResource(R.string.permissions_notif_btn),
                onActionClick = onRequestNotifications,
            )
        }

        PermissionItemCard(
            title = stringResource(R.string.permissions_overlay_title),
            description = stringResource(R.string.permissions_overlay_desc),
            isGranted = state.overlayGranted,
            isMandatory = false,
            buttonText = stringResource(R.string.permissions_overlay_btn),
            onActionClick = onRequestOverlay,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    isGranted: Boolean,
    isMandatory: Boolean,
    buttonText: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<androidx.compose.ui.graphics.Color>()

    val targetBorderColor = when {
        isGranted -> colors.secondary.copy(alpha = 0.55f)
        isMandatory -> colors.tertiary.copy(alpha = 0.65f)
        else -> colors.outlineVariant
    }
    val targetStatusColor = when {
        isGranted -> colors.secondary
        isMandatory -> colors.tertiary
        else -> colors.onSurfaceVariant
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = effectsSpec,
        label = "permBorderColor",
    )
    val statusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = effectsSpec,
        label = "permStatusColor",
    )
    val statusText = when {
        isGranted -> stringResource(R.string.permissions_status_granted)
        isMandatory -> stringResource(R.string.permissions_status_required)
        else -> stringResource(R.string.permissions_status_optional)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            color = statusColor,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )

            if (!isGranted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (isMandatory) {
                        Button(
                            onClick = onActionClick,
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text(
                                text = buttonText,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onActionClick,
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = buttonText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomActionButtons(
    state: PermissionsState,
    onRequestAll: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!state.allEssentialGranted) {
            Button(
                onClick = onRequestAll,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.permissions_grant_all_btn),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Button(
            onClick = onContinue,
            enabled = state.canProceed,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                disabledContainerColor = colors.surfaceContainerHigh,
                disabledContentColor = colors.onSurfaceVariant,
            ),
        ) {
            Text(
                text = stringResource(R.string.permissions_continue_btn),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (!state.canProceed) {
            Text(
                text = stringResource(R.string.permissions_bt_required_warning),
                color = colors.tertiary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
