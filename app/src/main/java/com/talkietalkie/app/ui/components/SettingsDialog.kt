package com.talkietalkie.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.talkietalkie.app.BuildConfig
import com.talkietalkie.app.data.prefs.UserPreferences
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import com.talkietalkie.app.ui.theme.TalkieColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSelectLanguage: (HelpLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSelectModel: (LiveModelPreference) -> Unit
) {
    var apiKeyInput by remember(preferences.customApiKey) {
        mutableStateOf(preferences.customApiKey)
    }
    var showKey by remember { mutableStateOf(false) }
    val hasBuildConfigKey = BuildConfig.GEMINI_API_KEY.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("TalkieTalkie Settings", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    Text(
                        "Gemini API Key",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                if (hasBuildConfigKey) "Using key from local.properties"
                                else "Paste your Google AI Studio key"
                            )
                        },
                        visualTransformation = if (showKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Hide" else "Show")
                            }
                        }
                    )
                }

                Column {
                    Text("Live Model", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiveModelPreference.entries.forEach { option ->
                            FilterChip(
                                selected = preferences.modelPreference == option,
                                onClick = { onSelectModel(option) },
                                label = { Text(option.displayName) }
                            )
                        }
                    }
                }

                Column {
                    Text("Help Language", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.helpLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.shortLabel) }
                            )
                        }
                    }
                }

                Column {
                    Text("Tutor Voice", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Kore" to "Tara (Kore)", "Puck" to "Neel (Puck)").forEach { (voice, label) ->
                            FilterChip(
                                selected = preferences.preferredVoice == voice,
                                onClick = { onSelectVoice(voice) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = TalkieColors.IndigoSoft,
                    border = BorderStroke(1.dp, TalkieColors.IndigoPrimary.copy(alpha = 0.16f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Credits",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = TalkieColors.IndigoDeep
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Created by Rohit · Powered by Google Gemini",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveApiKey(apiKeyInput)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
