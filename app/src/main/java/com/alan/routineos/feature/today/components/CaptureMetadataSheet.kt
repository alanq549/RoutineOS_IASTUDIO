package com.alan.routineos.feature.today.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.MetadataField
import com.alan.routineos.domain.model.MetadataFieldType
import com.alan.routineos.domain.model.MetadataSchema
import kotlinx.serialization.json.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureMetadataSheet(
    schema: MetadataSchema,
    targetTitle: String? = null,
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val operationalFields = remember(schema) { 
        schema.fields.filter { !it.isReadOnly }
    }
    
    val capturedValues = remember(schema.id, schema.target, targetTitle) { 
        mutableStateMapOf<String, String>().apply {
            schema.fields.forEach { field ->
                if (field.defaultValue != null) {
                    put(field.id, field.defaultValue!!)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = RoutineTheme.colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            if (!targetTitle.isNullOrBlank()) {
                Text(
                    text = targetTitle.uppercase(),
                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = "Registrar Datos",
                style = RoutineTheme.typography.headlineMedium,
                color = RoutineTheme.colors.onSurface
            )
            Text(
                text = "Carga de ${operationalFields.size} métricas",
                style = RoutineTheme.typography.labelCaps,
                color = RoutineTheme.colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                var i = 0
                while (i < operationalFields.size) {
                    val field = operationalFields[i]
                    if (field.type == MetadataFieldType.NUMBER && i + 1 < operationalFields.size && operationalFields[i + 1].type == MetadataFieldType.NUMBER) {
                        val nextField = operationalFields[i + 1]
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                DynamicField(
                                    field = field,
                                    currentValue = capturedValues[field.id] ?: "",
                                    onValueChanged = { capturedValues[field.id] = it }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                DynamicField(
                                    field = nextField,
                                    currentValue = capturedValues[nextField.id] ?: "",
                                    onValueChanged = { capturedValues[nextField.id] = it }
                                )
                            }
                        }
                        i += 2
                    } else {
                        DynamicField(
                            field = field,
                            currentValue = capturedValues[field.id] ?: "",
                            onValueChanged = { capturedValues[field.id] = it }
                        )
                        i++
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val isCompleteEnabled = operationalFields.all { !it.required || capturedValues[it.id]?.isNotBlank() == true }

            Button(
                onClick = {
                    val resultJson = buildJsonObject {
                        put("schemaVersion", schema.schemaVersion)
                        put("values", buildJsonObject {
                            capturedValues.forEach { (id, value) ->
                                put(id, value)
                            }
                        })
                    }.toString()
                    onCaptured(resultJson)
                },
                modifier = Modifier.fillMaxWidth().testTag("confirm_capture_metadata_button"),
                enabled = isCompleteEnabled,
                colors = ButtonDefaults.buttonColors(containerColor = RoutineTheme.colors.primary)
            ) {
                Text("Confirmar y Completar")
            }
        }
    }
}

@Composable
private fun DynamicField(
    field: MetadataField,
    currentValue: String,
    onValueChanged: (String) -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = field.name,
                style = RoutineTheme.typography.bodyBase,
                fontWeight = FontWeight.Bold
            )
            if (field.required) {
                Text(text = " *", color = RoutineTheme.colors.error)
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))

        when (field.type) {
            MetadataFieldType.NUMBER -> {
                OutlinedTextField(
                    value = currentValue,
                    onValueChange = onValueChanged,
                    modifier = Modifier.fillMaxWidth(),
                    suffix = { field.unit?.let { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
            MetadataFieldType.TEXT -> {
                OutlinedTextField(
                    value = currentValue,
                    onValueChange = onValueChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false
                )
            }
            MetadataFieldType.BOOLEAN -> {
                val checked = currentValue.toBoolean()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = checked, onCheckedChange = { onValueChanged(it.toString()) })
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(if (checked) "Sí" else "No", style = RoutineTheme.typography.bodyBase)
                }
            }
            MetadataFieldType.SELECT -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    field.options?.forEach { option ->
                        val isSelected = currentValue == option
                        FilterChip(
                            selected = isSelected,
                            onClick = { onValueChanged(option) },
                            label = { Text(option) }
                        )
                    }
                }
            }
        }
    }
}
