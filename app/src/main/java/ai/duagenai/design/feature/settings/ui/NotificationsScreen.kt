package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.defaultNotificationState
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.NotificationPermissionState
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.rememberNotificationPermission
import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

/** `"5 of 7 on"`-style summary, derived from the SAME map the switches read. */
fun notificationSummary(
    state: Map<NotificationSetting, Boolean>,
    resources: Resources? = DuaGenAIApplication.appResources,
): String {
    val on = NotificationSetting.values().count { state[it] == true }
    val total = NotificationSetting.values().size
    return requireNotNull(resources) { "Application resources not initialized" }
        .getString(R.string.notifications_summary, on, total)
}

@Composable
internal fun notificationSummaryText(state: Map<NotificationSetting, Boolean>): String {
    val on = NotificationSetting.values().count { state[it] == true }
    return stringResource(R.string.notifications_summary, on, NotificationSetting.values().size)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    modifier: Modifier = Modifier,
    enabled: Map<NotificationSetting, Boolean> = defaultNotificationState,
    onToggle: (NotificationSetting, Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    onSendTestNotification: (() -> Unit)? = null,
    notificationPermission: NotificationPermissionState? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val context = LocalContext.current
    val permission = notificationPermission ?: rememberNotificationPermission()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notificationManager =
        remember(context) {
            (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.notificationManager
                ?: DuaNotificationManager(context.applicationContext ?: context)
        }
    val testSentMsg = stringResource(R.string.notifications_test_sent)
    val testPermissionMsg = stringResource(R.string.notifications_test_permission_needed)
    val testDisabledMsg = stringResource(R.string.notifications_test_disabled_hint)
    val openSettingsLabel = stringResource(R.string.notifications_permission_open_settings)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.notifications_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = spacing.gutter,
                        end = spacing.gutter,
                        top = spacing.sm,
                        bottom = spacing.xxl,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (!permission.granted) {
                    item {
                        DuaCard(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("notifications_permission_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(spacing.smd),
                            ) {
                                Text(
                                    text = stringResource(R.string.notifications_permission_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            if (permission.denied) {
                                                R.string.notifications_permission_denied_body
                                            } else {
                                                R.string.notifications_permission_body
                                            },
                                        ),
                                    style = DuaGenAITextStyles.snippet,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                DuaButton(
                                    variant = DuaButtonVariant.Tonal,
                                    onClick = {
                                        if (permission.denied) {
                                            permission.openSettings()
                                        } else {
                                            permission.request()
                                        }
                                    },
                                    modifier =
                                        Modifier
                                            .minTouchTarget()
                                            .fillMaxWidth()
                                            .testTag("notifications_permission_action"),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                if (permission.denied) {
                                                    R.string.notifications_permission_open_settings
                                                } else {
                                                    R.string.notifications_permission_allow
                                                },
                                            ),
                                        style = DuaGenAITextStyles.button,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = DuaGenAITheme.shapes.card,
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        val haptics = rememberDuaHaptics()
                        Column {
                            NotificationSetting.values().forEachIndexed { index, setting ->
                                if (index > 0) DuaDivider()
                                DuaSwitchRow(
                                    title = setting.label,
                                    checked = enabled[setting] == true,
                                    onCheckedChange = { checked ->
                                        haptics.toggle(checked)
                                        onToggle(setting, checked)
                                        if (checked && !permission.granted) {
                                            permission.request()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = notificationSummaryText(enabled),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    DuaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.smd),
                        ) {
                            DuaButton(
                                variant = DuaButtonVariant.Outline,
                                onClick = {
                                    if (onSendTestNotification != null) {
                                        onSendTestNotification()
                                    } else {
                                        val needsPermission =
                                            !permission.granted || !notificationManager.hasNotificationPermission()
                                        val msg =
                                            when {
                                                needsPermission -> testPermissionMsg

                                                notificationManager.runTestNotificationDemo(
                                                    notifications = enabled,
                                                ) -> testSentMsg

                                                else -> testDisabledMsg
                                            }
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result =
                                                snackbarHostState.showSnackbar(
                                                    message = msg,
                                                    actionLabel = if (needsPermission) openSettingsLabel else null,
                                                )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                permission.openSettings()
                                            }
                                        }
                                    }
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .testTag("notifications_test_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.notifications_test_button),
                                    style = DuaGenAITextStyles.button,
                                )
                            }
                            Text(
                                text = stringResource(R.string.notifications_test_summary),
                                style = DuaGenAITextStyles.snippet,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
