package com.example.excel.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.excel.MainViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val isLoading by viewModel.isLoading.collectAsState()
    val context = LocalContext.current
    val lazyListState = rememberLazyListState()

    val firmsToDisplay by viewModel.firmsToDisplay.collectAsState(initial = emptyList())
    val firmsToSaveInDialog by viewModel.showSaveDialog.collectAsState()


    val pickExpectedFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onExpectedFileSelected(uri, context.contentResolver)
    }

    val pickPaidFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onPaidFileSelected(uri, context.contentResolver)
    }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") // MIME type for .xlsx
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.triggerExcelExportForSelectedFilter(context, uri, firmsToDisplay)
        } else {
            // User cancelled
        }
    }

    var showFileActionBar by remember { mutableStateOf(true) }
    var showListActionBar by remember { mutableStateOf(true) }

    LaunchedEffect(viewModel.expectedFileUriWithConfig, viewModel.paidFileUriWithConfig) {
        val expected = viewModel.expectedFileUriWithConfig
        val paid = viewModel.paidFileUriWithConfig
        if (expected != null && paid != null) {
            viewModel.processFiles(
                expected.first,
                expected.second,
                paid.first,
                paid.second,
                context.contentResolver
            )
        }
    }

    LaunchedEffect(viewModel.searchResults, viewModel.currentSearchIndex) {
        if (viewModel.searchResults.isNotEmpty()) {
            val targetIndex = viewModel.searchResults[viewModel.currentSearchIndex]
            if (targetIndex in firmsToDisplay.indices) {
                lazyListState.animateScrollToItem(targetIndex)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(WindowInsets.statusBars.asPaddingValues())
                ) {
                    ToggleSection(
                        isVisible = showFileActionBar,
                        onToggle = { showFileActionBar = !showFileActionBar },
                        label = "File Actions"
                    ) {
                        FileActionTopBar(
                            isVisible = { showFileActionBar = !showFileActionBar },
                            context = context,
                            viewModel = viewModel,
                            requestPermissionLauncher = requestPermissionLauncher,
                        )
                    }

                    ToggleSection(
                        isVisible = showListActionBar,
                        onToggle = { showListActionBar = !showListActionBar },
                        label = "List Tools"
                    ) {
                        ListActionTopBar(viewModel = viewModel, firmsToDisplay = firmsToDisplay)
                    }
                }
            },
            content = { padding ->
                Column(
                    modifier = Modifier
                        .padding(padding)
                        .padding(WindowInsets.systemBars.asPaddingValues())
                ) {
                    Text(
                        "Showing ${firmsToDisplay.size} firms",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(8.dp)
                    )

                    FirmListUI(
                        firmSummaries = firmsToDisplay,
                        lazyListState = lazyListState,
                        highlightIndex = viewModel.searchResults.getOrNull(viewModel.currentSearchIndex)
                            ?: -1,
                        isMergeMode = viewModel.isMergeMode,
                        selectedBaseFirmId = viewModel.selectedBaseFirmId,
                        selectedToMergeIds = viewModel.selectedToMergeIds,
                        onSelectBaseFirm = viewModel::onSelectBaseFirm,
                        onToggleMergeFirm = viewModel::onToggleMergeFirm,
                        onShowUnmergeDialog = viewModel::onShowUnmergeDialog,
                        isDeleteMode = viewModel.isDeleteMode,
                        firmsSelectedForDeletion = viewModel.firmsSelectedForDeletion,
                        onToggleDeleteFirm = viewModel::onToggleDeleteFirm

                    )
                }
            }
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }

    firmsToSaveInDialog?.let { firms ->
        SaveConfirmationDialog(
            firmsWithChanges = firms,
            onConfirmSave = {
                viewModel.onSaveParsedData()
            },
            onDismiss = {
                viewModel.onDialogDismiss()
            }
        )
    }

    viewModel.unmergeDialogState?.let { firm ->
        UnmergeConfirmationDialog(
            firm = firm,
            onDismiss = viewModel::onDismissUnmergeDialog,
            onUnmerge = viewModel::onUnmergeFirm
        )
    }
    if (viewModel.showExpectedColumnConfigDialog) {
        ColumnConfigDialog(
            currentConfig = viewModel.tempColumnConfigForDialog,
            onDismiss = viewModel::onDismissExpectedConfigDialog,
            onSave = { config ->
                viewModel.onUpdateTempConfig(config)
                viewModel.onDismissExpectedConfigDialog()
                pickExpectedFileLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/excel",
                        "application/vnd.ms-excel"
                    )
                )
            },
            fileType = "Expected"
        )
    }
    if (viewModel.showPaidColumnConfigDialog) {
        ColumnConfigDialog(
            currentConfig = viewModel.tempColumnConfigForDialog,
            onDismiss = viewModel::onDismissPaidConfigDialog,
            onSave = { config ->
                viewModel.onUpdateTempConfig(config)
                viewModel.onDismissPaidConfigDialog()
                pickPaidFileLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/excel",
                        "application/vnd.ms-excel"
                    )
                )
            },
            fileType = "Paid"
        )
    }
    if (viewModel.showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissDeleteConfirmationDialog,
            title = { Text("Confirm Deletion") },
            text = {
                Text("Are you sure you want to delete ${viewModel.firmsSelectedForDeletion.size} selected firms?")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteSelectedFirms()
                    viewModel.onDismissDeleteConfirmationDialog()
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                Button(onClick = viewModel::onDismissDeleteConfirmationDialog) {
                    Text("Cancel")
                }
            }
        )
    }
    if (viewModel.showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissPermissionDeniedDialog,
            title = { Text("Permission Required") },
            text = {
                Text("Storage permission is needed to save the Excel file.")
            },
            confirmButton = {
                Button(onClick = viewModel::onDismissPermissionDeniedDialog) {
                    Text("OK")
                }
            }
        )
    }
}