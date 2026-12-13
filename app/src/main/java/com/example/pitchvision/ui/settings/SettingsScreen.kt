package com.example.pitchvision.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pitchvision.R
import com.example.pitchvision.ui.components.PitchBackdrop
import com.example.pitchvision.viewmodel.ConnectionCheck
import com.example.pitchvision.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        PitchBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            }
            OutlinedTextField(
                value = state.url,
                onValueChange = viewModel::onUrlChange,
                label = { Text(stringResource(R.string.settings_server)) },
                supportingText = {
                    Text(stringResource(if (state.invalid) R.string.settings_invalid else R.string.settings_server_hint))
                },
                isError = state.invalid,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = viewModel::test, enabled = state.check != ConnectionCheck.TESTING) {
                    Text(stringResource(R.string.settings_test))
                }
                Button(onClick = viewModel::save) { Text(stringResource(R.string.settings_save)) }
            }
            when {
                state.check == ConnectionCheck.TESTING -> Text(stringResource(R.string.settings_testing))
                state.check == ConnectionCheck.OK -> Text(stringResource(R.string.settings_ok), color = MaterialTheme.colorScheme.primary)
                state.check == ConnectionCheck.FAILED -> Text(listOfNotNull(stringResource(R.string.settings_fail), state.failure).joinToString(" "), color = MaterialTheme.colorScheme.error)
                state.saved -> Text(stringResource(R.string.settings_saved), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
