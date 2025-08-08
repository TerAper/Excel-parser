package com.example.excel.ui

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.excel.ColumnConfig
import com.example.excel.FilterType
import com.example.excel.FirmSummary
import com.example.excel.Language
import com.example.excel.MainViewModel
import com.example.excel.R
import com.example.excel.saveLanguagePreference
import com.example.excel.setLocale
import kotlinx.coroutines.launch
import java.text.DecimalFormat

@Composable
fun FirmListUI(
    firmSummaries: List<FirmSummary>,
    lazyListState: LazyListState,
    highlightIndex: Int,
    isMergeMode: Boolean,
    selectedBaseFirmId: Long? = null,
    selectedToMergeIds: Set<Long> = emptySet(),
    onSelectBaseFirm: (Long) -> Unit = {},
    onToggleMergeFirm: (Long) -> Unit = {},
    onShowUnmergeDialog: (firm: FirmSummary) -> Unit,
    isDeleteMode: Boolean,
    firmsSelectedForDeletion: Set<Long>,
    onToggleDeleteFirm: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val expandedDetailsMap = remember { mutableStateMapOf<Int, Boolean>() }
    val expandedOriginalNamesMap = remember { mutableStateMapOf<Int, Boolean>() }
    val decimalFormat = remember { DecimalFormat("#,##0.00") }

    LazyColumn(
        state = lazyListState,
        modifier = modifier.padding(8.dp)
    ) {
        itemsIndexed(firmSummaries) { index, firm ->
            val detailsExpanded by remember { derivedStateOf { expandedDetailsMap[index] ?: false } }
            val namesExpanded by remember { derivedStateOf { expandedOriginalNamesMap[index] ?: false } }

            val isBase = selectedBaseFirmId == firm.id
            val isSelectedToMerge  = selectedToMergeIds.contains(firm.id)
            val isSelectedForDeletion = firmsSelectedForDeletion.contains(firm.id)
            val isMergedFirm = firm.name.endsWith(" (M)")

            val backgroundColor = when {
                index == highlightIndex -> Color.Yellow.copy(alpha = 0.3f)
                isBase -> Color.Cyan.copy(alpha = 0.3f)
                isSelectedToMerge -> Color.LightGray.copy(alpha = 0.3f)
                isSelectedForDeletion -> Color.Red.copy(alpha = 0.2f)
                else -> Color.Transparent
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .clickable {
                        when {
                            isDeleteMode -> onToggleDeleteFirm(firm.id)
                            isMergeMode -> {
                                if (selectedBaseFirmId == null) {
                                    onSelectBaseFirm(firm.id)
                                } else {
                                    onToggleMergeFirm(firm.id)
                                }
                            }
                            else -> { /* No specific click action in normal mode */ }
                        }
                    }
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        isDeleteMode -> {
                            Checkbox(
                                checked = isSelectedForDeletion,
                                onCheckedChange = { onToggleDeleteFirm(firm.id) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        isMergeMode -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selectedBaseFirmId == null) {
                                    Text(stringResource(id = R.string.set_as_base), style = MaterialTheme.typography.bodySmall)
                                    Checkbox(
                                        checked = isBase,
                                        onCheckedChange = { onSelectBaseFirm(firm.id) }
                                    )
                                } else {
                                    Text(stringResource(id = R.string.base), style = MaterialTheme.typography.bodySmall)
                                    Checkbox(
                                        checked = isBase,
                                        onCheckedChange = { onSelectBaseFirm(firm.id) }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(id = R.string.merge), style = MaterialTheme.typography.bodySmall)
                                    Checkbox(
                                        checked = isSelectedToMerge,
                                        onCheckedChange = { onToggleMergeFirm(firm.id) },
                                        enabled = !isBase
                                    )
                                }
                            }
                        }
                        else -> {
                            // No selection controls shown in normal mode
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(id = R.string.firm_name, firm.name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        expandedOriginalNamesMap[index] = !namesExpanded
                                    }
                            )
                        }

                        if (namesExpanded) {
                            Spacer(modifier = Modifier.height(4.dp))

                            // Display the unmerge label only if there are original names to unmerge
                            if (firm.originalDebtNames.isNotEmpty() || firm.originalPaymentNames.isNotEmpty()) {
                                Text(
                                    stringResource(id = R.string.unmerge),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .clickable { onShowUnmergeDialog(firm) }
                                        .padding(bottom = 8.dp)
                                )
                            }

                            // Display original names from Expected file
                            if (firm.originalDebtNames.isNotEmpty()) {
                                Text(stringResource(id = R.string.original_names_from_expected), style = MaterialTheme.typography.labelSmall)
                                firm.originalDebtNames.forEach {
                                    Text("- $it", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            // Display original names from Paid file
                            if (firm.originalPaymentNames.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(stringResource(id = R.string.original_names_from_paid), style = MaterialTheme.typography.labelSmall)
                                firm.originalPaymentNames.forEach {
                                    Text("- $it", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Text(stringResource(id = R.string.total_debt, decimalFormat.format(firm.totalDebt)))
                        Text(stringResource(id = R.string.total_paid, decimalFormat.format(firm.totalPaid)))
                        val remainingDebtColor =
                            if (firm.remainingDebt > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            stringResource(id = R.string.remaining, decimalFormat.format(firm.remainingDebt)),
                            color = remainingDebtColor,
                            fontWeight = FontWeight.Bold
                        )

                        if (firm.totalDebt == 0.0 && firm.totalPaid > 0.0) {
                            Text(
                                stringResource(id = R.string.note_paid_without_expected),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (!isDeleteMode && !isMergeMode) {
                        Text(
                            if (detailsExpanded) stringResource(id = R.string.collapse) else stringResource(id = R.string.expand),
                            modifier = Modifier
                                .clickable { expandedDetailsMap[index] = !detailsExpanded }
                                .padding(start = 8.dp)
                        )
                    }
                }

                if (detailsExpanded && !isDeleteMode && !isMergeMode) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(id = R.string.debts), style = MaterialTheme.typography.labelLarge)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp, max = 150.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(4.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                MaterialTheme.shapes.small
                            )
                    ) {
                        if (firm.debts.isEmpty()) {
                            Text(stringResource(id = R.string.no_debt_entries), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        } else {
                            firm.debts.forEach {
                                Text("- ${it.serialId}: ${it.date}: ${decimalFormat.format(it.amount)}")
                            }
                        }
                    }
                    if (firm.payments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(stringResource(id = R.string.payments), style = MaterialTheme.typography.labelLarge)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp, max = 150.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(4.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    MaterialTheme.shapes.small
                                )
                        ) {
                            firm.payments.forEach {
                                Text("- ${it.serialId}: ${it.date}: ${decimalFormat.format(it.amount)}")
                            }
                        }
                    }
                } else if (!isDeleteMode && !isMergeMode && !(namesExpanded && (firm.originalDebtNames.isNotEmpty() || firm.originalPaymentNames.isNotEmpty()))) {
                    Text(
                        text = stringResource(id = R.string.tap_to_view_details),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
            Divider(modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDropdown(
    selected: FilterType,
    onSelected: (FilterType) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    // Get the display name for the selected filter type
    val selectedText = stringResource(id = selected.displayNameResId)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(id = R.string.filter)) },
            trailingIcon = {
                Icon(
                    imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = if (expanded) stringResource(id = R.string.collapse) else stringResource(id = R.string.expand)
                )
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            FilterType.entries.forEach { filterType ->
                DropdownMenuItem(
                    text = { Text(stringResource(id = filterType.displayNameResId)) },
                    onClick = {
                        onSelected(filterType)
                        expanded = false
                    },
                    leadingIcon = {
                        if (selected == filterType) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(id = R.string.selected)
                            )
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageDropdown(
    selectedLanguage: Language,
    onSelected: (Language) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            // Use stringResource with the resource ID from the enum
            value = stringResource(id = selectedLanguage.displayNameResId),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(id = R.string.language)) },
            trailingIcon = {
                Icon(
                    imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = if (expanded) stringResource(id = R.string.collapse) else stringResource(id = R.string.expand)
                )
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            Language.entries.forEach { language ->
                DropdownMenuItem(
                    // Use stringResource for the dropdown menu item text
                    text = { Text(stringResource(id = language.displayNameResId)) },
                    onClick = {
                        onSelected(language)
                        expanded = false
                    },
                    leadingIcon = {
                        if (selectedLanguage == language) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(id = R.string.selected)
                            )
                        }
                    }
                )
            }
        }
    }
}
@Composable
fun ColumnConfigDialog(
    currentConfig: ColumnConfig,
    onDismiss: () -> Unit,
    onSave: (ColumnConfig) -> Unit,
    fileType: String
) {
    var nameColInput by remember { mutableStateOf(currentConfig.nameCol.toString()) }
    var serialIdColInput by remember { mutableStateOf(currentConfig.serialIdCol.toString()) }
    var amountColInput by remember { mutableStateOf(currentConfig.amountCol.toString()) }
    var dateColInput by remember { mutableStateOf(currentConfig.dateCol.toString()) }
    var hhvColInput by remember { mutableStateOf(currentConfig.uniqueIdCol.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(id = R.string.configure_file_columns, fileType))
        },
        text = {
            Column {
                Text(
                    stringResource(id = R.string.column_index_info),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                ColumnConfigTextField(
                    label = stringResource(id = R.string.firm_name_column),
                    value = nameColInput,
                    onValueChange = { nameColInput = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ColumnConfigTextField(
                    label = stringResource(id = R.string.serial_id_column),
                    value = serialIdColInput,
                    onValueChange = { serialIdColInput = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ColumnConfigTextField(
                    label = stringResource(id = R.string.amount_column),
                    value = amountColInput,
                    onValueChange = { amountColInput = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ColumnConfigTextField(
                    label = stringResource(id = R.string.date_column),
                    value = dateColInput,
                    onValueChange = { dateColInput = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ColumnConfigTextField(
                    label = stringResource(id = R.string.hhv_column),
                    value = hhvColInput,
                    onValueChange = { hhvColInput = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newConfig = ColumnConfig(
                        nameCol = nameColInput.toIntOrNull() ?: currentConfig.nameCol,
                        serialIdCol = serialIdColInput.toIntOrNull() ?: currentConfig.serialIdCol,
                        amountCol = amountColInput.toIntOrNull() ?: currentConfig.amountCol,
                        dateCol = dateColInput.toIntOrNull() ?: currentConfig.dateCol,
                        uniqueIdCol = hhvColInput.toIntOrNull() ?: currentConfig.uniqueIdCol
                    )
                    onSave(newConfig)
                }
            ) {
                Text(stringResource(id = R.string.save_configuration))
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}

@Composable
fun ColumnConfigTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { newValue ->
            if (newValue.all { it.isDigit() } || newValue.isEmpty()) {
                onValueChange(newValue)
            }
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionTopBar(
    context: Context,
    isVisible: () -> Unit,
    viewModel: MainViewModel,
    requestPermissionLauncher: ActivityResultLauncher<String>,
) {
    val isMergeMode = viewModel.isMergeMode
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(8.dp)
    ) {
        LanguageDropdown(
            selectedLanguage = selectedLanguage,
            onSelected = { newLanguage ->
                if (newLanguage != selectedLanguage) {
                    viewModel.onLanguageSelected(newLanguage)
                    setLocale(context, newLanguage.code)
                    saveLanguagePreference(context, newLanguage.code)
                    (context as? Activity)?.recreate()
                }
            }
        )
        // File buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(onClick = { viewModel.onShowExpectedConfigDialog() }) {
                Text(stringResource(id = R.string.expected_accounts_file_button))
            }
            Button(onClick = { viewModel.onShowPaidConfigDialog() }) {
                Text(stringResource(id = R.string.paid_accounts_file_button))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                val fileName = "firms_export_${System.currentTimeMillis()}.xlsx"
                requestPermissionLauncher.launch(fileName)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(id = R.string.export_filtered_firms_to_excel))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Mode buttons (Delete and Merge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // Delete Mode Button
            Button(
                onClick = {
                    if (viewModel.isDeleteMode && !viewModel.isMergeMode) viewModel.onExitDeleteMode()
                    else if (!viewModel.isDeleteMode && !viewModel.isMergeMode) viewModel.onEnterDeleteMode()
                    isVisible()
                },
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (viewModel.isDeleteMode)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    if (viewModel.isDeleteMode)
                        stringResource(id = R.string.exit_delete_mode)
                    else
                        stringResource(id = R.string.enter_delete_mode)
                )
            }

            // Merge Mode Button
            Button(
                onClick = {
                    if (viewModel.isMergeMode && !viewModel.isDeleteMode) viewModel.onExitMergeMode()
                    else if (!viewModel.isMergeMode && !viewModel.isDeleteMode) viewModel.onEnterMergeMode()
                    isVisible()
                },
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isMergeMode)
                        MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    if (isMergeMode)
                        stringResource(id = R.string.exit_merge_mode)
                    else
                        stringResource(id = R.string.enter_merge_mode)
                )
            }
        }
    }
}


@Composable
fun ToggleSection(
    isVisible: Boolean,
    onToggle: () -> Unit,
    label: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = if (isVisible)
                    stringResource(id = R.string.hide)
                else
                    stringResource(id = R.string.show),
                modifier = Modifier
                    .clickable { onToggle() }
                    .padding(4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        if (isVisible) {
            content()
        }
    }
}

@Composable
fun ListActionTopBar(viewModel: MainViewModel, firmsToDisplay: List<FirmSummary>) {
    val isAllSelected =
        viewModel.firmsSelectedForDeletion.size == firmsToDisplay.size && firmsToDisplay.isNotEmpty()
    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {

        // Filter Dropdown
        FilterDropdown(
            selected = viewModel.selectedFilter,
            onSelected = viewModel::onFilterSelected
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Search Field + Next Button
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = viewModel.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                label = { Text(stringResource(id = R.string.search_firm)) },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.clean),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { viewModel.clearSearch() }
                    .padding(4.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = viewModel::onNextSearchResult,
                enabled = viewModel.searchResults.isNotEmpty()
            ) {
                Text(stringResource(id = R.string.next))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Sort Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(id = R.string.sort_alphabetically))
            Switch(
                checked = viewModel.sortAlphabetically,
                onCheckedChange = viewModel::onSortToggle
            )
        }

        // DeleteMode
        if (viewModel.isDeleteMode && !viewModel.isMergeMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(onClick = { viewModel.onSelectAllForDeletion(firmsToDisplay) }) {
                    Text(
                        if (isAllSelected)
                            stringResource(id = R.string.deselect_all)
                        else
                            stringResource(id = R.string.select_all)
                    )
                }
                Button(
                    onClick = viewModel::onShowDeleteConfirmationDialog,
                    enabled = viewModel.firmsSelectedForDeletion.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(id = R.string.delete_selected, viewModel.firmsSelectedForDeletion.size))
                }
                Text(
                    stringResource(id = R.string.cancel),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clickable { viewModel.onExitDeleteMode() }
                        .padding(bottom = 8.dp)
                )
            }
        }

        // Merge firms
        if (viewModel.selectedBaseFirmId != null && !viewModel.isDeleteMode) {
            val baseFirmName = firmsToDisplay.firstOrNull { it.id == viewModel.selectedBaseFirmId }?.name ?: "N/A"
            Text(
                stringResource(id = R.string.base_firm_name, baseFirmName),
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(stringResource(id = R.string.firms_to_merge, viewModel.selectedToMergeIds.size))
            Row(modifier = Modifier.padding(top = 4.dp)) {
                Button(
                    onClick = viewModel::mergeSelectedFirms,
                    enabled = viewModel.selectedToMergeIds.isNotEmpty()
                ) {
                    Text(stringResource(id = R.string.merge_firms))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = viewModel::resetMergeSelection) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun SaveConfirmationDialog(
    firmsWithChanges: Pair<List<FirmSummary>, List<FirmSummary>>,
    onConfirmSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(id = R.string.review_changes_before_saving))
        },
        text = {
            val (newFirms, updatedFirms) = firmsWithChanges
            Column {
                Text(
                    text = stringResource(id = R.string.firms_to_be_added_or_updated),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    // Display new firms
                    if (newFirms.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(id = R.string.new_firms),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        items(newFirms) { firm ->
                            Text(
                                text = "• ${firm.name}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }

                    if (updatedFirms.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(id = R.string.updated_firms),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(updatedFirms) { firm ->
                            Text(
                                text = "• ${firm.name}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val coroutineScope = rememberCoroutineScope()
            TextButton(
                onClick = {
                    coroutineScope.launch {
                        onConfirmSave()
                    }
                }
            ) {
                Text(stringResource(id = R.string.save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}


@Composable
fun UnmergeConfirmationDialog(
    firm: FirmSummary,
    onDismiss: () -> Unit,
    onUnmerge: (firmId: Long, originalName: String) -> Unit // New signature
) {
    val combinedNamesCount = firm.originalDebtNames.size + firm.originalPaymentNames.size

    if (combinedNamesCount > 1) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(id = R.string.unmerge_firm_title)) },
            text = {
                Column {
                    Text(
                        stringResource(id = R.string.select_name_to_unmerge),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Display names from Expected file
                    if (firm.originalDebtNames.isNotEmpty()) {
                        Text(
                            stringResource(id = R.string.original_names_from_expected),
                            style = MaterialTheme.typography.titleSmall
                        )
                        firm.originalDebtNames.forEach { name ->
                            Text(
                                text = "- $name",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUnmerge(firm.id, name)
                                    }
                                    .padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Display names from Paid file
                    if (firm.originalPaymentNames.isNotEmpty()) {
                        if (firm.originalDebtNames.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            stringResource(id = R.string.original_names_from_paid),
                            style = MaterialTheme.typography.titleSmall
                        )
                        firm.originalPaymentNames.forEach { name ->
                            Text(
                                text = "- $name",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUnmerge(firm.id, name)
                                    }
                                    .padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    } else {
        onDismiss()
    }
}