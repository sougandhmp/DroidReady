package com.smp.droidready.presentation.profile

import androidx.compose.foundation.layout.safeDrawingPadding
import com.smp.droidready.presentation.components.centered
import com.smp.droidready.domain.model.TextSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.BorderStroke
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.smp.droidready.R
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.formatDay
import com.smp.droidready.presentation.components.message
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.Mint
import com.smp.droidready.presentation.theme.NightBorder
import com.smp.droidready.presentation.theme.NightMuted
import com.smp.droidready.presentation.theme.White

@Composable
fun ProfileScreen(state: ProfileState, onIntent: (ProfileIntent) -> Unit) {
    if (!state.loaded) return
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .centered()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.profile),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        IdentityCard(state) { onIntent(ProfileIntent.DialogRequested(ProfileDialog.EditProfile)) }
        InterviewCard(state) {
            onIntent(ProfileIntent.DialogRequested(ProfileDialog.InterviewDate))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow(stringResource(R.string.settings), Modifier.semantics { heading() })
            DroidCard(
                Modifier.fillMaxWidth(),
                shape = LargeCardShape,
                padding = PaddingValues(0.dp),
                spacing = 0.dp,
            ) {
                ReminderRow(state.dailyReminder) { onIntent(ProfileIntent.ReminderChanged(it)) }
                Divider()
                SwitchRow(
                    stringResource(R.string.show_all_details),
                    stringResource(R.string.show_all_details_hint),
                    state.showAllDetails,
                ) { onIntent(ProfileIntent.ShowAllDetailsChanged(it)) }
                Divider()
                SwitchRow(
                    stringResource(R.string.wifi_only),
                    stringResource(R.string.wifi_only_hint),
                    state.wifiOnly,
                ) { onIntent(ProfileIntent.WifiOnlyChanged(it)) }
            }
        }
        ThemeSection(state.themeMode) { onIntent(ProfileIntent.ThemeModeChanged(it)) }
        TextSizeSection(state.textSize) { onIntent(ProfileIntent.TextSizeChanged(it)) }
        ReadAloudSection(state, onIntent)
        DroidCard(
            Modifier.fillMaxWidth(),
            shape = LargeCardShape,
            padding = PaddingValues(0.dp),
            spacing = 0.dp,
        ) {
            SyncRow(state) { onIntent(ProfileIntent.CheckForUpdates) }
            Divider()
            LinkRow(stringResource(R.string.send_feedback)) {
                onIntent(ProfileIntent.FeedbackClicked)
            }
            Divider()
            LinkRow(stringResource(R.string.about_privacy)) {
                onIntent(ProfileIntent.DialogRequested(ProfileDialog.About))
            }
        }
    }
    ProfileDialogs(state, onIntent)
}

@Composable
private fun IdentityCard(state: ProfileState, onEdit: () -> Unit) {
    DroidCard(Modifier.fillMaxWidth(), shape = LargeCardShape, padding = PaddingValues(16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(state.name)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(
                    state.name.ifBlank { stringResource(R.string.add_name) },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    if (state.targetRole.isBlank()) stringResource(R.string.add_role)
                    else stringResource(R.string.preparing_for, state.targetRole),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
        }
    }
}

/** The user's initial, or a person icon until they add a name. */
@Composable
private fun Avatar(name: String) {
    Box(
        Modifier.size(56.dp).background(DroidTheme.colors.hero, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val initial = name.trim().takeIf { it.isNotEmpty() }
            ?.let { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }
        if (initial == null) {
            Icon(painterResource(R.drawable.ic_person), null, Modifier.size(24.dp), tint = Mint)
        } else {
            Text(initial, color = Mint, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun InterviewCard(state: ProfileState, onClick: () -> Unit) {
    val days = state.daysToInterview
    val title = when {
        days == null -> stringResource(R.string.set_interview_date)
        days < 0 -> stringResource(R.string.interview_passed)
        days == 0L -> stringResource(R.string.interview_today)
        else -> pluralStringResource(R.plurals.interview_in_days, days.toInt(), days.toInt())
    }
    val detail = when {
        days == null -> stringResource(R.string.weak_topic_focus)
        days < 0 -> stringResource(R.string.set_new_date)
        else -> stringResource(
            R.string.interview_detail,
            formatDay(state.interviewDay ?: 0),
            stringResource(R.string.weak_topic_focus),
        )
    }
    Surface(
        onClick = onClick,
        shape = LargeCardShape,
        color = DroidTheme.colors.hero,
        contentColor = White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).background(NightBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(22.dp), tint = Mint)
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, color = NightMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * Turning the reminder on needs permission to notify. If Android won't allow it, the row
 * says so and the next tap opens the app's notification settings.
 */
@Composable
private fun ReminderRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    var refused by rememberSaveable { mutableStateOf(false) }
    // The user may have changed the permission in Android settings.
    LifecycleResumeEffect(context) {
        allowed = notificationsAllowed(context)
        if (allowed) refused = false
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        allowed = notificationsAllowed(context)
        refused = !granted
        if (granted && allowed) onChange(true)
    }
    val blocked = !allowed && (enabled || refused)
    SwitchRow(
        stringResource(R.string.daily_reminder),
        stringResource(
            if (blocked) R.string.reminder_blocked else R.string.daily_reminder_hint
        ),
        checked = enabled && allowed,
    ) { on ->
        when {
            !on -> onChange(false)
            allowed -> onChange(true)
            !refused && needsPermission(context) ->
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> openNotificationSettings(context)
        }
    }
}

private fun needsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

private fun notificationsAllowed(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent)
}

@Composable
internal fun SwitchRow(label: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedThumbColor = DroidTheme.colors.switchOffThumb,
                uncheckedTrackColor = DroidTheme.colors.switchOffTrack,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/** Shows how current the content is. Tapping it checks now, on any network. */
@Composable
private fun SyncRow(state: ProfileState, onCheck: () -> Unit) {
    val error = state.status.error
    val title = when {
        state.status.syncing -> stringResource(R.string.checking_updates)
        error != null -> stringResource(R.string.update_failed)
        state.lastSyncedDay == null -> stringResource(R.string.not_synced)
        else -> stringResource(R.string.up_to_date)
    }
    val synced = state.lastSyncedDay?.let {
        when (state.today - it) {
            0L -> stringResource(R.string.synced_today)
            1L -> stringResource(R.string.synced_yesterday)
            else -> stringResource(R.string.synced_on, formatDay(it))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                enabled = !state.status.syncing,
                onClickLabel = stringResource(R.string.check_updates),
                onClick = onCheck,
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(10.dp).background(
                if (error != null || state.lastSyncedDay == null) DroidTheme.colors.warn
                else MaterialTheme.colorScheme.primary,
                CircleShape,
            )
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (error != null) {
                Text(
                    error.message(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (synced != null) {
            Text(
                synced,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Icon(
            painterResource(R.drawable.ic_chevron), null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** Every size, as in the notes' Aa menu, each with a sample drawn at that size. */
private val textSizeChoices = listOf(
    Triple(TextSize.Small, R.string.size_small, 14),
    Triple(TextSize.Default, R.string.size_default, 16),
    Triple(TextSize.Large, R.string.size_large, 19),
    Triple(TextSize.ExtraLarge, R.string.size_extra_large, 22),
)

/** System, Light or Dark. "System" follows the phone, which a switch couldn't offer. */
@Composable
private fun ThemeSection(selected: ThemeMode, onChoose: (ThemeMode) -> Unit) {
    val choices = listOf(
        Triple(ThemeMode.System, R.string.theme_system, R.string.theme_system_hint),
        Triple(ThemeMode.Light, R.string.theme_light, R.string.theme_light_hint),
        Triple(ThemeMode.Dark, R.string.theme_dark, R.string.theme_dark_hint),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(stringResource(R.string.theme), Modifier.semantics { heading() })
        Row(
            Modifier
                .fillMaxWidth()
                .background(DroidTheme.colors.neutralContainer, RoundedCornerShape(14.dp))
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            choices.forEach { (mode, label, _) ->
                val on = mode == selected
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    // The same segments as the Saved tabs.
                    color = if (on) DroidTheme.colors.segmentSelected else Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = if (on) 1.dp else 0.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        Modifier
                            .selectable(on, role = Role.RadioButton) { onChoose(mode) }
                            .heightIn(min = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Text(
            stringResource(choices.first { it.first == selected }.third),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}


@Composable
private fun TextSizeSection(selected: TextSize, onChoose: (TextSize) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(stringResource(R.string.text_size), Modifier.semantics { heading() })
        Row(
            Modifier.height(IntrinsicSize.Max).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            textSizeChoices.forEach { (size, label, sample) ->
                val on = selected == size
                val shape = RoundedCornerShape(14.dp)
                Surface(
                    shape = shape,
                    color = if (on) DroidTheme.colors.goodContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (on) DroidTheme.colors.onGoodContainer
                    else MaterialTheme.colorScheme.onSurface,
                    border = if (on) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Column(
                        Modifier
                            .clip(shape)
                            .selectable(on, role = Role.RadioButton) { onChoose(size) }
                            .heightIn(min = 68.dp)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Aa",
                            Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = sample.sp, lineHeight = (sample + 4).sp,
                            ),
                        )
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Text(
            stringResource(R.string.text_size_same_in_notes),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
