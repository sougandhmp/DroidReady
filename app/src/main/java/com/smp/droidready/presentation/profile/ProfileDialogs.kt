package com.smp.droidready.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.smp.droidready.BuildConfig
import com.smp.droidready.R
import com.smp.droidready.domain.usecase.SaveProfileUseCase

private const val DAY_MS = 86_400_000L

@Composable
fun ProfileDialogs(state: ProfileState, onIntent: (ProfileIntent) -> Unit) {
    val dismiss = { onIntent(ProfileIntent.DialogDismissed) }
    when (state.dialog) {
        ProfileDialog.EditProfile -> EditProfileDialog(state, dismiss) { name, role ->
            onIntent(ProfileIntent.ProfileSaved(name, role))
        }
        ProfileDialog.InterviewDate -> InterviewDateDialog(state, dismiss) {
            onIntent(ProfileIntent.InterviewDayChosen(it))
        }
        ProfileDialog.About -> AboutDialog(state.contentVersion, dismiss)
        null -> Unit
    }
}

@Composable
private fun EditProfileDialog(
    state: ProfileState,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(state.name) }
    var role by rememberSaveable { mutableStateOf(state.targetRole) }
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_profile)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(SaveProfileUseCase.MAX_NAME) },
                    label = { Text(stringResource(R.string.your_name)) },
                    singleLine = true,
                    keyboardOptions = words,
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it.take(SaveProfileUseCase.MAX_ROLE) },
                    label = { Text(stringResource(R.string.target_role)) },
                    placeholder = { Text(stringResource(R.string.target_role_example)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, role) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InterviewDateDialog(
    state: ProfileState,
    onDismiss: () -> Unit,
    onChoose: (Long?) -> Unit,
) {
    // The picker works in UTC midnights, which divide exactly into day numbers.
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = state.interviewDay?.takeIf { it >= state.today }
            ?.let { it * DAY_MS },
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                utcTimeMillis / DAY_MS >= state.today
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { picker.selectedDateMillis?.let { onChoose(it / DAY_MS) } },
                enabled = picker.selectedDateMillis != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (state.interviewDay != null) {
                    TextButton(onClick = { onChoose(null) }) {
                        Text(stringResource(R.string.remove_date))
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    ) {
        // Scrolls so the whole calendar is reachable on short screens.
        DatePicker(picker, Modifier.verticalScroll(rememberScrollState()))
    }
}

@Composable
private fun AboutDialog(contentVersion: Int?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_privacy)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(
                        R.string.about_versions,
                        BuildConfig.VERSION_NAME,
                        contentVersion?.toString() ?: "–",
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
                listOf(
                    R.string.privacy_storage,
                    R.string.privacy_network,
                    R.string.privacy_speech,
                    R.string.privacy_backup,
                    R.string.privacy_feedback,
                    R.string.about_fonts,
                ).forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
    )
}
