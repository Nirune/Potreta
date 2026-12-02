package com.nirune.potreta.presentation.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nirune.potreta.R
import com.nirune.potreta.stamp.AppSettings

/** Editor for the free text note printed on the stamp. An empty note prints nothing. */
@Composable
fun NoteDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.note_title)) },
        text = {
            ProvideTextToolbar {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.replace('\n', ' ').take(AppSettings.NOTE_MAX_LENGTH) },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    supportingText = { Text("${draft.length}/${AppSettings.NOTE_MAX_LENGTH}") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(draft.trim()) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row {
                if (initial.isNotEmpty()) {
                    TextButton(onClick = { onConfirm("") }) {
                        Text(stringResource(R.string.note_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.note_cancel))
                }
            }
        }
    )
}
