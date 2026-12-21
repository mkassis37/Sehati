package com.mkassis37.sehati

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.MedicalSearchHit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@Composable
private fun searchKindLabel(kind: String): String = stringResource(
    when (kind) {
        "MEMBER" -> R.string.search_kind_member
        "ALLERGY" -> R.string.search_kind_allergy
        "LAB" -> R.string.search_kind_lab
        "MEDICATION" -> R.string.search_kind_medication
        "VISIT" -> R.string.search_kind_visit
        "DOCUMENT" -> R.string.search_kind_document
        "PROCEDURE" -> R.string.search_kind_procedure
        "HISTORY" -> R.string.search_kind_history
        "CONDITION" -> R.string.search_kind_condition
        "FAMILY_HISTORY" -> R.string.search_kind_family_history
        "BODY_MEASUREMENT" -> R.string.search_kind_measurement
        "DOSE_LOG" -> R.string.search_kind_dose
        else -> R.string.search_kind_member
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicalSearchScreen(
    members: List<FamilyMember>,
    text: String,
    onTextChange: (String) -> Unit,
    chosenMember: Long?,
    onChooseMember: (Long?) -> Unit,
    search: (String, Long?) -> Flow<List<MedicalSearchHit>>,
    open: (MedicalSearchHit) -> Unit,
    modifier: Modifier = Modifier
) {
    var menu by remember { mutableStateOf(false) }
    val member = members.firstOrNull { it.id == chosenMember }
    val query = text.trim()
    val results by key(query, chosenMember) {
        produceState<List<MedicalSearchHit>?>(null) {
            if (query.length >= 2) {
                delay(220)
                search(query, chosenMember).collect { value = it }
            } else value = emptyList()
        }
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                text, onTextChange, label = { Text(stringResource(R.string.search_placeholder)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            ExposedDropdownMenuBox(menu, { menu = it }) {
                OutlinedTextField(member?.fullName ?: stringResource(R.string.search_all_members), {}, label = { Text(stringResource(R.string.search_scope)) },
                    readOnly = true, modifier = Modifier.fillMaxWidth().menuAnchor())
                ExposedDropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.search_all_members)) }, { onChooseMember(null); menu = false })
                    members.forEach { option ->
                        DropdownMenuItem({ Text(option.fullName) }, { onChooseMember(option.id); menu = false })
                    }
                }
            }
        }
        val filtered = results
        when {
            query.length < 2 -> item { Text(stringResource(R.string.search_min_chars)) }
            filtered == null -> item { CircularProgressIndicator(Modifier.size(24.dp)) }
            filtered.isEmpty() -> item { Text(stringResource(R.string.search_empty)) }
            else -> {
                if (filtered.size == 100) item { Text(stringResource(R.string.search_narrow)) }
                items(filtered, key = { "${it.kind}/${it.recordId}" }) { result ->
                    Card(onClick = { open(result) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(result.title, style = MaterialTheme.typography.titleMedium)
                            Text("${searchKindLabel(result.kind)} · ${result.memberName}", style = MaterialTheme.typography.bodySmall)
                            if (result.detail.isNotBlank()) Text(result.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
