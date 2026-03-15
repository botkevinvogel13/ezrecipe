package com.ezrecipe.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.ezrecipe.app.model.RecipeUiState
import com.ezrecipe.app.viewmodel.RecipeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlScreen(
    navController: NavController,
    viewModel: RecipeViewModel,
    initialUrl: String? = null
) {
    var urlText by rememberSaveable { mutableStateOf(initialUrl ?: "") }
    val uiState by viewModel.uiState.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Auto-focus the URL field when the screen opens
    LaunchedEffect(Unit) {
        if (initialUrl.isNullOrBlank()) {
            focusRequester.requestFocus()
        }
    }

    val onSubmit = {
        if (urlText.isNotBlank()) {
            keyboardController?.hide()
            navController.popBackStack(Routes.HOME, false)
            viewModel.processUrl(urlText.trim())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recipe URL") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is RecipeUiState.Processing -> {
                ProcessingContent(message = (uiState as RecipeUiState.Processing).message)
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Paste a recipe URL from any website",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(24.dp))

                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        label = { Text("Recipe URL") },
                        placeholder = { Text("https://www.example.com/recipes/...") },
                        leadingIcon = {
                            Icon(Icons.Default.Link, contentDescription = null)
                        },
                        trailingIcon = {
                            if (urlText.isNotEmpty()) {
                                IconButton(onClick = { urlText = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        singleLine = true,
                        isError = urlText.isNotBlank() && !urlText.startsWith("http"),
                        supportingText = {
                            if (urlText.isNotBlank() && !urlText.startsWith("http")) {
                                Text(
                                    "URL must start with http:// or https://",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "EzRecipe will extract the recipe and create a local page for AnyList to import.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )

                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = onSubmit,
                        enabled = urlText.isNotBlank() && urlText.startsWith("http"),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(
                            text = "Get Recipe",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    // Show error inline if present
                    if (uiState is RecipeUiState.Error) {
                        Spacer(Modifier.height(24.dp))
                        val error = uiState as RecipeUiState.Error
                        ErrorContent(
                            message = error.message,
                            isGeminiUnavailable = error.isGeminiUnavailable,
                            onRetry = { viewModel.resetState() }
                        )
                    }
                }
            }
        }
    }
}

