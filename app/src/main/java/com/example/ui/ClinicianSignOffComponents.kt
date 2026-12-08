package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ClinicalSummaryVersionEntry
import com.example.model.ClinicianSignOff
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer

@Composable
internal fun ClinicalSummaryAuditTrailSection(
    currentVersion: String,
    originalBaselineLine: String,
    auditTrail: List<ClinicalSummaryVersionEntry>,
    onRequestCorrection: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("clinical_summary_audit_trail_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.summary_audit_trail_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = currentVersion,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("clinical_summary_version_badge")
                    )
                }
            }

            // Immutable original baseline -> current record preserved
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clinical_summary_original_record")
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = "Original Baseline → Current Record (Preserved)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = originalBaselineLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            auditTrail.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entry.version} • ${entry.editedBy}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.editedAtLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = entry.summaryOfChange,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onRequestCorrection,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("clinical_summary_log_correction_button")
            ) {
                Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Score Correction (New Version)")
            }
        }
    }
}

@Composable
internal fun ClinicianSignOffSection(
    currentVersion: String,
    signOff: ClinicianSignOff?,
    onSignOff: (clinicianName: String, credentials: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var clinicianNameInput by remember { mutableStateOf(signOff?.clinicianName ?: "Dr. Elena Vance") }
    var credentialsInput by remember { mutableStateOf(signOff?.credentials ?: "MD, Psychiatry") }
    val needsReReview = signOff != null && signOff.signedVersion != currentVersion

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (signOff != null && !needsReReview) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (signOff != null && !needsReReview) 1.5.dp else 1.dp,
            color = if (signOff != null && !needsReReview) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("clinician_signoff_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = if (signOff != null && !needsReReview) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.clinician_signoff_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (signOff == null) {
                            "Pending clinician review for summary $currentVersion"
                        } else if (needsReReview) {
                            "Summary updated to $currentVersion — re-review sign-off recommended"
                        } else {
                            "Reviewed by clinician • Summary $currentVersion signed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (signOff != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (needsReReview) CrisisCoralContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (needsReReview) CrisisCoral else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clinician_signoff_badge")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (needsReReview) {
                                "Prior Sign-Off (${signOff.signedVersion} — superseded by $currentVersion)"
                            } else {
                                "Reviewed by clinician"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (needsReReview) OnCrisisCoralContainer else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${signOff.clinicianName}, ${signOff.credentials}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (needsReReview) OnCrisisCoralContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Signed ${signOff.signedAtLabel} • Version ${signOff.signedVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (needsReReview) OnCrisisCoralContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (signOff == null || needsReReview) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = clinicianNameInput,
                        onValueChange = { clinicianNameInput = it.take(48) },
                        label = { Text("Clinician Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("clinician_signoff_name_input")
                    )
                    OutlinedTextField(
                        value = credentialsInput,
                        onValueChange = { credentialsInput = it.take(36) },
                        label = { Text("Credentials") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("clinician_signoff_credentials_input")
                    )
                }

                Button(
                    enabled = clinicianNameInput.isNotBlank() && credentialsInput.isNotBlank(),
                    onClick = {
                        onSignOff(clinicianNameInput.trim(), credentialsInput.trim())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("clinician_signoff_submit_button")
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (needsReReview) "Re-Sign Summary ($currentVersion)"
                        else stringResource(R.string.clinician_signoff_cta)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LogScoreCorrectionDialog(
    currentPhq9: Int?,
    currentGad7: Int?,
    currentItem9Flagged: Boolean,
    nextVersion: String,
    onDismiss: () -> Unit,
    onSaveCorrection: (
        newPhq9: Int?,
        newGad7: Int?,
        newItem9Flagged: Boolean,
        editedBy: String,
        reason: String
    ) -> Unit
) {
    var phq9Text by remember { mutableStateOf(currentPhq9?.toString().orEmpty()) }
    var gad7Text by remember { mutableStateOf(currentGad7?.toString().orEmpty()) }
    var item9Flagged by remember { mutableStateOf(currentItem9Flagged) }
    var editedBy by remember { mutableStateOf("Dr. Elena Vance, MD") }
    var reason by remember { mutableStateOf("Reconciled score during follow-up visit") }

    val parsedPhq9 = phq9Text.trim().toIntOrNull()?.coerceIn(0, 27)
    val parsedGad7 = gad7Text.trim().toIntOrNull()?.coerceIn(0, 21)
    val canSave = editedBy.isNotBlank() && reason.isNotBlank() && (parsedPhq9 != null || parsedGad7 != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Score Correction ($nextVersion)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Original Baseline → Current scores remain preserved in the audit trail. This creates version $nextVersion with who changed it and when.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phq9Text,
                        onValueChange = { phq9Text = it.filter(Char::isDigit).take(2) },
                        label = { Text("PHQ-9 (0–27)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("correction_phq9_input")
                    )
                    OutlinedTextField(
                        value = gad7Text,
                        onValueChange = { gad7Text = it.filter(Char::isDigit).take(2) },
                        label = { Text("GAD-7 (0–21)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("correction_gad7_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PHQ-9 Item 9 Flagged (≥ Several days)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = item9Flagged,
                        onCheckedChange = { item9Flagged = it },
                        modifier = Modifier.testTag("correction_item9_switch")
                    )
                }
                OutlinedTextField(
                    value = editedBy,
                    onValueChange = { editedBy = it.take(48) },
                    label = { Text("Edited by (Name & Role)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("correction_editor_input")
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(120) },
                    label = { Text("Reason for correction") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("correction_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    onSaveCorrection(
                        parsedPhq9 ?: currentPhq9,
                        parsedGad7 ?: currentGad7,
                        item9Flagged,
                        editedBy.trim(),
                        reason.trim()
                    )
                },
                modifier = Modifier.testTag("correction_save_button")
            ) {
                Text("Save $nextVersion")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
