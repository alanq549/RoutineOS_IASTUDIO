package com.alan.routineos.feature.dashboard.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.MetadataField
import com.alan.routineos.domain.model.MetadataFieldType
import com.alan.routineos.domain.model.MetadataSchema
import com.alan.routineos.domain.model.ScheduleTarget
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataEditorSheet(
    target: ScheduleTarget,
    currentSchema: MetadataSchema?,
    errorMessage: String? = null,
    onUpsertSchema: (MetadataSchema) -> Unit,
    onDeleteSchema: () -> Unit,
    onDismiss: () -> Unit
) {
    val schemaKey = currentSchema?.id ?: when (target) {
        is ScheduleTarget.Definition -> "DEF_${target.id}"
        is ScheduleTarget.Node -> "NODE_${target.id}"
    }
    var localFields by remember(schemaKey, currentSchema?.fields) { 
        mutableStateOf(currentSchema?.fields ?: emptyList()) 
    }
    
    // Form State
    var editingFieldId by remember { mutableStateOf<String?>(null) }
    var fieldName by remember { mutableStateOf("") }
    var fieldType by remember { mutableStateOf(MetadataFieldType.NUMBER) }
    var isRequired by remember { mutableStateOf(false) }
    var isReadOnly by remember { mutableStateOf(false) }
    var unit by remember { mutableStateOf("") }
    var defaultValue by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val resetForm = {
        editingFieldId = null
        fieldName = ""
        fieldType = MetadataFieldType.NUMBER
        isRequired = false
        isReadOnly = false
        unit = ""
        defaultValue = ""
        localError = null
    }

    fun buildAndValidateFormField(): MetadataField? {
        val trimmedName = fieldName.trim()
        if (trimmedName.isBlank()) {
            localError = "El nombre del campo no puede estar vacío"
            return null
        }
        val trimmedDefault = defaultValue.trim().ifBlank { null }
        if (isReadOnly && trimmedDefault == null) {
            localError = "Un campo de contexto fijo debe tener un valor inicial"
            return null
        }
        val hasDuplicate = localFields.any {
            it.id != editingFieldId && it.name.trim().equals(trimmedName, ignoreCase = true)
        }
        if (hasDuplicate) {
            localError = "Ya existe un campo llamado '$trimmedName'"
            return null
        }
        localError = null
        return MetadataField(
            id = editingFieldId ?: UUID.randomUUID().toString(),
            name = trimmedName,
            type = fieldType,
            required = isRequired,
            isReadOnly = isReadOnly,
            unit = unit.trim().ifBlank { null },
            defaultValue = trimmedDefault
        )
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Datos a registrar",
                        style = RoutineTheme.typography.headlineMedium,
                        color = RoutineTheme.colors.onSurface
                    )
                    Text(
                        text = "Campos a rellenar al terminar la actividad (ej: peso, repeticiones).",
                        style = RoutineTheme.typography.labelCaps.copy(fontSize = 11.sp),
                        color = RoutineTheme.colors.onSurfaceVariant
                    )
                }
                if (currentSchema != null) {
                    IconButton(onClick = onDeleteSchema) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Eliminar todo", tint = RoutineTheme.colors.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (localFields.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    localFields.forEach { field ->
                        MetadataFieldItem(
                            field = field,
                            isEditing = field.id == editingFieldId,
                            onEdit = {
                                editingFieldId = it.id
                                fieldName = it.name
                                fieldType = it.type
                                isRequired = it.required
                                isReadOnly = it.isReadOnly
                                unit = it.unit ?: ""
                                defaultValue = it.defaultValue ?: ""
                                localError = null
                            },
                            onDelete = {
                                if (editingFieldId == field.id) resetForm()
                                localFields = localFields.filter { it.id != field.id }
                                localError = null
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
            
            Column {
                Text(
                    text = if (editingFieldId == null) "Añadir Campo" else "Editar Campo",
                    style = RoutineTheme.typography.labelCaps,
                    color = RoutineTheme.colors.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = fieldName,
                    onValueChange = { 
                        fieldName = it
                        localError = null
                    },
                    label = { Text("Nombre del campo") },
                    modifier = Modifier.fillMaxWidth().testTag("metadata_field_name_input"),
                    singleLine = true
                )
                
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FieldTypeSelector(
                        selected = fieldType,
                        onSelected = { fieldType = it },
                        modifier = Modifier.weight(1f)
                    )
                    
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isRequired,
                                onCheckedChange = { isRequired = it }
                            )
                            Text("Obligatorio", style = RoutineTheme.typography.labelCaps)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isReadOnly,
                                onCheckedChange = { 
                                    isReadOnly = it
                                    localError = null
                                }
                            )
                            Text("Solo lectura", style = RoutineTheme.typography.labelCaps)
                        }
                    }
                }

                if (fieldType == MetadataFieldType.NUMBER || fieldType == MetadataFieldType.TEXT) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Unidad") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = defaultValue,
                            onValueChange = { 
                                defaultValue = it
                                localError = null
                            },
                            label = { Text("Valor inicial") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editingFieldId != null) {
                        OutlinedButton(onClick = resetForm, modifier = Modifier.weight(1f)) {
                            Text("Cancelar")
                        }
                    }
                    Button(
                        onClick = {
                            val newField = buildAndValidateFormField() ?: return@Button
                            localFields = if (editingFieldId == null) {
                                localFields + newField
                            } else {
                                localFields.map { if (it.id == editingFieldId) newField else it }
                            }
                            resetForm()
                        },
                        modifier = Modifier.weight(1f).testTag("add_metadata_field_button"),
                        enabled = fieldName.isNotBlank()
                    ) {
                        Icon(if (editingFieldId == null) Icons.Default.Add else Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (editingFieldId == null) "Añadir" else "Actualizar")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val displayedError = localError ?: errorMessage
            if (displayedError != null) {
                Text(
                    text = displayedError,
                    color = RoutineTheme.colors.error,
                    style = RoutineTheme.typography.labelCaps,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)
                )
            }

            Button(
                onClick = {
                    val fieldsToSave = if (fieldName.isNotBlank()) {
                        val pendingField = buildAndValidateFormField() ?: return@Button
                        if (editingFieldId == null) {
                            localFields + pendingField
                        } else {
                            localFields.map { if (it.id == editingFieldId) pendingField else it }
                        }.also {
                            localFields = it
                            resetForm()
                        }
                    } else {
                        localFields
                    }

                    onUpsertSchema(
                        MetadataSchema(
                            id = currentSchema?.id ?: UUID.randomUUID().toString(),
                            target = target,
                            fields = fieldsToSave,
                            schemaVersion = currentSchema?.schemaVersion ?: 1
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("save_metadata_schema_button"),
                colors = ButtonDefaults.buttonColors(containerColor = RoutineTheme.colors.primary)
            ) {
                Text("Guardar Campos")
            }
        }
    }
}

@Composable
private fun MetadataFieldItem(
    field: MetadataField,
    isEditing: Boolean,
    onEdit: (MetadataField) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit(field) },
        colors = CardDefaults.cardColors(
            containerColor = if (isEditing) RoutineTheme.colors.surface3 else RoutineTheme.colors.surface2
        ),
        border = if (isEditing) borderStroke(2.dp, RoutineTheme.colors.primary) else null
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = field.name, style = RoutineTheme.typography.bodyBase, color = RoutineTheme.colors.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = field.type.name, style = RoutineTheme.typography.labelCaps, color = RoutineTheme.colors.primary)
                    if (field.isReadOnly) {
                        Text(text = "CONTEXTO", style = RoutineTheme.typography.labelCaps, color = RoutineTheme.colors.tertiary)
                    }
                    if (field.required) {
                        Text(text = "OBLIGATORIO", style = RoutineTheme.typography.labelCaps, color = RoutineTheme.colors.error)
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RoutineTheme.colors.error)
            }
        }
    }
}

@Composable
private fun borderStroke(width: androidx.compose.ui.unit.Dp, color: androidx.compose.ui.graphics.Color) = 
    androidx.compose.foundation.BorderStroke(width, color)

@Composable
private fun FieldTypeSelector(
    selected: MetadataFieldType,
    onSelected: (MetadataFieldType) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(selected.name)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MetadataFieldType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type.name) },
                    onClick = {
                        onSelected(type)
                        expanded = false
                    }
                )
            }
        }
    }
}
