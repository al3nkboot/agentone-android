package com.midroid.agentone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.midroid.agentone.R
import com.midroid.agentone.data.ChatApiException
import com.midroid.agentone.data.ModelInfo
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.formatApiError
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerBottomSheet(
    settings: Settings,
    selectedModelId: String,
    onFetchModels: suspend (Settings) -> List<ModelInfo>,
    onModelSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var models by remember { mutableStateOf<List<ModelInfo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var freeOnly by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                models = onFetchModels(settings)
            } catch (e: ChatApiException) {
                error = formatApiError(context, e.apiError)
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        ModelPickerContent(
            models = models,
            query = query,
            freeOnly = freeOnly,
            loading = loading,
            error = error,
            selectedId = selectedModelId,
            onQueryChange = { query = it },
            onFreeOnlyChange = { freeOnly = it },
            onRetry = { load() },
            onSelect = { model ->
                onModelSelected(model.id)
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            }
        )
    }
}

@Composable
fun ModelPickerContent(
    models: List<ModelInfo>,
    query: String,
    freeOnly: Boolean,
    loading: Boolean,
    error: String?,
    selectedId: String?,
    onQueryChange: (String) -> Unit,
    onFreeOnlyChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onSelect: (ModelInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(models, query, freeOnly) {
        val trimmedQuery = query.trim().lowercase()
        models.filter { model ->
            val matchesFree = !freeOnly || model.isFree
            val matchesQuery = trimmedQuery.isEmpty() ||
                model.id.lowercase().contains(trimmedQuery) ||
                model.name.lowercase().contains(trimmedQuery)
            matchesFree && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.choose_model),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(R.string.search_models)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        FilterChip(
            selected = freeOnly,
            onClick = { onFreeOnlyChange(!freeOnly) },
            label = { Text(stringResource(R.string.free_only)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            error != null -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = onRetry) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            filtered.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.no_models))
                }
            }
            else -> {
                LazyColumn {
                    items(filtered, key = { it.id }) { model ->
                        ModelItem(
                            model = model,
                            selected = model.id == selectedId,
                            onClick = { onSelect(model) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelItem(
    model: ModelInfo,
    selected: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(model.name) },
        supportingContent = { Text(model.id) },
        trailingContent = if (model.isFree) {
            {
                Badge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stringResource(R.string.free))
                }
            }
        } else null,
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    )
}
