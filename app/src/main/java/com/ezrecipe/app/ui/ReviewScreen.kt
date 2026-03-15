package com.ezrecipe.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.ezrecipe.app.model.MutableRecipe
import com.ezrecipe.app.model.RecipeUiState
import com.ezrecipe.app.viewmodel.RecipeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    navController: NavController,
    viewModel: RecipeViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val recipe = (uiState as? RecipeUiState.Success)?.recipe ?: return

    // ── Editable state (all observable) ──────────────────────────────────────
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember(recipe.name) { mutableStateOf(recipe.name) }
    var editDescription by remember(recipe.description) { mutableStateOf(recipe.description) }
    var editYield by remember(recipe.recipeYield) { mutableStateOf(recipe.recipeYield) }
    var editPrepTime by remember(recipe.prepTime) { mutableStateOf(recipe.prepTime) }
    var editCookTime by remember(recipe.cookTime) { mutableStateOf(recipe.cookTime) }
    var editCategory by remember(recipe.recipeCategory) { mutableStateOf(recipe.recipeCategory) }
    var editCuisine by remember(recipe.recipeCuisine) { mutableStateOf(recipe.recipeCuisine) }

    // Use Compose snapshot-backed lists so add/remove triggers recomposition
    val editIngredients = remember(recipe.recipeIngredient) {
        mutableStateListOf(*recipe.recipeIngredient.toTypedArray())
    }
    val editInstructions = remember(recipe.recipeInstructions) {
        mutableStateListOf(*recipe.recipeInstructions.map { it.text }.toTypedArray())
    }

    val saveEdits = {
        val mutableRecipe = MutableRecipe(
            name = editName,
            description = editDescription,
            recipeYield = editYield,
            prepTime = editPrepTime,
            cookTime = editCookTime,
            recipeIngredient = editIngredients.toMutableList(),
            recipeInstructions = editInstructions.toMutableList(),
            recipeCategory = editCategory,
            recipeCuisine = editCuisine
        )
        viewModel.updateRecipe(mutableRecipe)
    }

    val onSendToAnyList = {
        if (isEditing) saveEdits()
        val shareUrl = viewModel.getCurrentShareUrl()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareUrl)
            putExtra(Intent.EXTRA_TITLE, "Import Recipe to AnyList")
        }
        context.startActivity(Intent.createChooser(intent, "Send recipe to…"))
        viewModel.resetState()
        navController.popBackStack(Routes.HOME, false)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Recipe" else "Review Recipe") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (isEditing) saveEdits()
                            isEditing = !isEditing
                        }
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Default.Send else Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isEditing) " Save" else " Edit",
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Button(
                    onClick = { onSendToAnyList() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null)
                    Text(
                        "  Send to AnyList",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // ── Name ──────────────────────────────────────────────────────────
            item {
                if (isEditing) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Recipe Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                } else {
                    Text(
                        text = recipe.name.ifBlank { "Untitled Recipe" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // ── Description ───────────────────────────────────────────────────
            if (recipe.description.isNotBlank() || isEditing) {
                item {
                    if (isEditing) {
                        OutlinedTextField(
                            value = editDescription,
                            onValueChange = { editDescription = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    } else {
                        Text(
                            text = recipe.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ── Meta ──────────────────────────────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (isEditing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editYield,
                                    onValueChange = { editYield = it },
                                    label = { Text("Yield") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = editCategory,
                                    onValueChange = { editCategory = it },
                                    label = { Text("Category") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editPrepTime,
                                    onValueChange = { editPrepTime = it },
                                    label = { Text("Prep Time") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("PT15M") }
                                )
                                OutlinedTextField(
                                    value = editCookTime,
                                    onValueChange = { editCookTime = it },
                                    label = { Text("Cook Time") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("PT30M") }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = editCuisine,
                                onValueChange = { editCuisine = it },
                                label = { Text("Cuisine") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        } else {
                            val metaItems = buildList {
                                if (recipe.recipeYield.isNotBlank()) add("Yield: ${recipe.recipeYield}")
                                if (recipe.prepTime.isNotBlank()) add("Prep: ${recipe.formatDuration(recipe.prepTime)}")
                                if (recipe.cookTime.isNotBlank()) add("Cook: ${recipe.formatDuration(recipe.cookTime)}")
                                if (recipe.recipeCategory.isNotBlank()) add(recipe.recipeCategory)
                                if (recipe.recipeCuisine.isNotBlank()) add(recipe.recipeCuisine)
                            }
                            if (metaItems.isEmpty()) {
                                Text(
                                    "No timing or category info",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            } else {
                                metaItems.forEach { item ->
                                    Text(
                                        text = "• $item",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Ingredients ───────────────────────────────────────────────────
            item {
                ReviewSectionHeader(
                    title = "Ingredients",
                    count = if (isEditing) editIngredients.size else recipe.recipeIngredient.size
                )
            }

            if (isEditing) {
                itemsIndexed(editIngredients) { index, ingredient ->
                    EditableListItem(
                        value = ingredient,
                        onValueChange = { editIngredients[index] = it },
                        onDelete = { editIngredients.removeAt(index) },
                        placeholder = "e.g. 2 cups flour"
                    )
                }
                item {
                    AddItemButton(label = "Add Ingredient") {
                        editIngredients.add("")
                    }
                }
            } else {
                itemsIndexed(recipe.recipeIngredient) { _, ingredient ->
                    Text(
                        text = "• $ingredient",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            // ── Instructions ──────────────────────────────────────────────────
            item {
                Spacer(Modifier.height(4.dp))
                ReviewSectionHeader(
                    title = "Instructions",
                    count = if (isEditing) editInstructions.size else recipe.recipeInstructions.size
                )
            }

            if (isEditing) {
                itemsIndexed(editInstructions) { index, step ->
                    EditableListItem(
                        value = step,
                        onValueChange = { editInstructions[index] = it },
                        onDelete = { editInstructions.removeAt(index) },
                        placeholder = "Step description",
                        maxLines = 4,
                        prefix = "${index + 1}. "
                    )
                }
                item {
                    AddItemButton(label = "Add Step") {
                        editInstructions.add("")
                    }
                }
            } else {
                itemsIndexed(recipe.recipeInstructions) { index, step ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp, top = 2.dp)
                        )
                        Text(
                            text = step.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (index < recipe.recipeInstructions.lastIndex) {
                        Divider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun ReviewSectionHeader(title: String, count: Int) {
    Text(
        text = "$title ($count)",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 4.dp)
    )
    Divider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun EditableListItem(
    value: String,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit,
    placeholder: String = "",
    maxLines: Int = 2,
    prefix: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (prefix.isNotEmpty()) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium
        )
        FilledTonalIconButton(
            onClick = onDelete,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(36.dp)
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Remove",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AddItemButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(" $label", style = MaterialTheme.typography.labelLarge)
    }
}
