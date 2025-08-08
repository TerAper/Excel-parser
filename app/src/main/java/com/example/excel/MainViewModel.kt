package com.example.excel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.excel.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import com.example.excel.data.FirmSummaryDao
import com.example.excel.data.toDomain
import com.example.excel.data.toEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine


class MainViewModel(
    private val applicationContext: Context,
    savedLanguageCode: String
) : ViewModel() {

    private val firmSummaryDao: FirmSummaryDao by lazy {
        AppDatabase.getDatabase(applicationContext).firmSummaryDao()
    }


    private val initialLanguage = Language.fromCode(savedLanguageCode)
    private val _selectedLanguage = MutableStateFlow(initialLanguage)
    val selectedLanguage = _selectedLanguage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    var selectedFilter by mutableStateOf(FilterType.ALL)
        private set
    var sortAlphabetically by mutableStateOf(false)
        private set

    var searchQuery by mutableStateOf("")
        private set
    var searchResults by mutableStateOf<List<Int>>(emptyList())
        private set
    var currentSearchIndex by mutableStateOf(0)
        private set

    var selectedBaseFirmId by mutableStateOf<Long?>(null)
        private set
    var selectedToMergeIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    var expectedFileUriWithConfig by mutableStateOf<Pair<Uri, ColumnConfig>?>(null)
        private set
    var paidFileUriWithConfig by mutableStateOf<Pair<Uri, ColumnConfig>?>(null)
        private set

    private val _showSaveDialog = MutableStateFlow<Pair<List<FirmSummary>, List<FirmSummary>>?>(null)
    val showSaveDialog: StateFlow<Pair<List<FirmSummary>, List<FirmSummary>>?> = _showSaveDialog.asStateFlow()

    var isDeleteMode by mutableStateOf(false)
        private set
    var isMergeMode by mutableStateOf(false)
        private set

    var firmsSelectedForDeletion by mutableStateOf(setOf<Long>())
        private set
    var firmsSelectedForMergeing by mutableStateOf(setOf<Long>())
        private set
    var showDeleteConfirmationDialog by mutableStateOf(false)
        private set
    var showExpectedColumnConfigDialog by mutableStateOf(false)
        private set
    var showPaidColumnConfigDialog by mutableStateOf(false)
        private set
    var tempColumnConfigForDialog by mutableStateOf(ColumnConfig.DEFAULT_EXPECTED)
        private set
    var isConfigForExpectedFile by mutableStateOf(true)
        private set
    var showPermissionDeniedDialog by mutableStateOf(false)
        private set
    var shouldRequestPermission by mutableStateOf(false)
        private set
    var unmergeDialogState by mutableStateOf<FirmSummary?>(null)
        private set
    private val _firms = MutableStateFlow<List<FirmSummary>>(emptyList())
    init {
        loadAllFirms()
    }

    val firmsToDisplay: StateFlow<List<FirmSummary>> =
        combine(_firms, snapshotFlow { selectedFilter }, snapshotFlow { sortAlphabetically }) { allFirms, filter, sorted ->
            val firms = allFirms
            val filtered = when (filter) {
                FilterType.ALL -> firms
                FilterType.PAID -> firms.filter { firm -> firm.remainingDebt == 0.0 }
                FilterType.UNPAID -> firms.filter { firm -> firm.remainingDebt > 0.0 }
            }
            if (sorted) filtered.sortedBy { firm -> firm.name.lowercase() } else filtered
        }.stateIn(
            viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onLanguageSelected(language: Language) {
        _selectedLanguage.value = language
    }

    fun onDialogDismiss() {
        _showSaveDialog.value = null
    }


    fun onShowUnmergeDialog(firm: FirmSummary) {
        unmergeDialogState = firm
    }

    fun onDismissUnmergeDialog() {
        unmergeDialogState = null
    }

    fun onUnmergeFirm(firmId: Long, originalName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val originalFirm = firmSummaryDao.getFirmSummaryById(firmId).first()?.toDomain()
                ?: run {
                    Log.e("UnmergeError", "Firm with id $firmId not found.")
                    return@launch
                }

            val entriesToMoveFromDebts = originalFirm.debts.filter { it.rawName == originalName }
            val entriesToMoveFromPayments = originalFirm.payments.filter { it.rawName == originalName }

            if (entriesToMoveFromDebts.isEmpty() && entriesToMoveFromPayments.isEmpty()) {
                Log.e("UnmergeError", "No entries found with name '$originalName' in firm with id $firmId.")
                onDismissUnmergeDialog()
                return@launch
            }

            val newFirm = FirmSummary(
                name = cleanFirmNameKeepSpecial(originalName),
                totalDebt = entriesToMoveFromDebts.sumOf { it.amount },
                totalPaid = entriesToMoveFromPayments.sumOf { it.amount },
                debts = entriesToMoveFromDebts,
                payments = entriesToMoveFromPayments,
                remainingDebt = entriesToMoveFromDebts.sumOf { it.amount } - entriesToMoveFromPayments.sumOf { it.amount },
                originalDebtNames = if(entriesToMoveFromDebts.isEmpty())setOf()else setOf(originalName),
                originalPaymentNames = if(entriesToMoveFromPayments.isEmpty())setOf()else setOf(originalName),
                uniqueDebtId = entriesToMoveFromDebts.firstOrNull()?.uniqueDebtId
            )

            val updatedOriginalFirmDebts = originalFirm.debts - entriesToMoveFromDebts.toSet()
            val updatedOriginalFirmPayments = originalFirm.payments - entriesToMoveFromPayments.toSet()
            val updatedOriginalFirmOriginalDebtNames = originalFirm.originalDebtNames - originalName
            val updatedOriginalFirmOriginalPaymentNames = originalFirm.originalPaymentNames - originalName
            val updatedOriginalFirmTotalDebt = updatedOriginalFirmDebts.sumOf { it.amount }
            val updatedOriginalFirmTotalPaid = updatedOriginalFirmPayments.sumOf { it.amount }
            val updatedOriginalFirmRemainingDebt = updatedOriginalFirmTotalDebt - updatedOriginalFirmTotalPaid

            val updatedFirmName = updatedOriginalFirmDebts.firstOrNull()?.rawName
                ?: updatedOriginalFirmPayments.firstOrNull()?.rawName
                ?: originalFirm.name.replace(" (M)", "")

            val updatedUniqueDebtId = updatedOriginalFirmDebts.firstOrNull()?.uniqueDebtId

            val updatedOriginalFirm = originalFirm.copy(
                name = cleanFirmNameKeepSpecial(updatedFirmName),
                totalDebt = updatedOriginalFirmTotalDebt,
                totalPaid = updatedOriginalFirmTotalPaid,
                debts = updatedOriginalFirmDebts,
                payments = updatedOriginalFirmPayments,
                remainingDebt = updatedOriginalFirmRemainingDebt,
                originalDebtNames = updatedOriginalFirmOriginalDebtNames,
                originalPaymentNames = updatedOriginalFirmOriginalPaymentNames,
                uniqueDebtId = updatedUniqueDebtId
            )

            try {
                firmSummaryDao.insertFirmSummary(newFirm.toEntity(id = 0L))
                firmSummaryDao.updateFirmSummary(updatedOriginalFirm.toEntity())

                withContext(Dispatchers.Main) {
                    loadAllFirms()
                    onDismissUnmergeDialog()
                }
            } catch (e: Exception) {
                Log.e("UnmergeError", "Error during unmerge operation: ${e.message}", e)
            }
        }
    }


   private fun loadAllFirms() {
        viewModelScope.launch(Dispatchers.IO) {
            firmSummaryDao.getAllFirmSummaries().map { entities ->
                entities.map { it.toDomain() }
            }.collect { allFirms ->
                _firms.value = allFirms
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery = newQuery
        viewModelScope.launch {
            if (newQuery.isBlank()) {
                searchResults = emptyList()
                currentSearchIndex = 0
            } else {
                val firmsToSearch = firmsToDisplay.first()
                searchResults = firmsToSearch.mapIndexedNotNull { index, firm ->
                    if (firm.name.contains(newQuery, ignoreCase = true)) index else null
                }
                currentSearchIndex = 0
            }
        }
    }

    fun onNextSearchResult() {
        if (searchResults.isNotEmpty()) {
            currentSearchIndex = (currentSearchIndex + 1) % searchResults.size
        }
    }

    fun clearSearch() {
        searchQuery = ""
        searchResults = emptyList()
        currentSearchIndex = 0
    }


    fun onExpectedFileSelected(uri: Uri?, contentResolver: android.content.ContentResolver) {
        uri?.let {
            expectedFileUriWithConfig = Pair(it, tempColumnConfigForDialog)
            contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun onPaidFileSelected(uri: Uri?, contentResolver: android.content.ContentResolver) {
        uri?.let {
            paidFileUriWithConfig = Pair(it, tempColumnConfigForDialog)
            contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun onSaveParsedData() {
        viewModelScope.launch(Dispatchers.IO) {

            val (firmsToInsert, firmsToUpdate) = _showSaveDialog.value ?: return@launch

            try {
                if (firmsToInsert.isNotEmpty()) {
                    firmSummaryDao.insertFirmSummaries(firmsToInsert.map { it.toEntity(id = 0L) })
                    Log.d("ViewModel", "Inserted ${firmsToInsert.size} new firms.")
                }
                if (firmsToUpdate.isNotEmpty()) {
                    firmSummaryDao.updateFirmSummaries(firmsToUpdate.map { it.toEntity() })
                    Log.d("ViewModel", "Updated ${firmsToUpdate.size} existing firms.")
                }

                loadAllFirms()

                withContext(Dispatchers.Main) {
                    _showSaveDialog.value = null
                    expectedFileUriWithConfig = null
                    paidFileUriWithConfig = null
                    Toast.makeText(applicationContext, "Data saved successfully!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("ViewModel", "Failed to save firms: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(applicationContext, "Error saving data: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun processFiles(
        expectedFileUri: Uri,
        expectedColumnConfig: ColumnConfig,
        paidFileUri: Uri,
        paidColumnConfig: ColumnConfig,
        contentResolver: android.content.ContentResolver
    ) {
        _isLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val expectedStream = contentResolver.openInputStream(expectedFileUri)
                val paidStream = contentResolver.openInputStream(paidFileUri)

                if (expectedStream != null && paidStream != null) {
                    val expectedDebts =
                        readExpectedDebtsWithNames(expectedStream, expectedColumnConfig)
                    val paidPayments = readPaidTransfersWithNames(paidStream, paidColumnConfig)

                    expectedStream.close()
                    paidStream.close()

                    val debtFirms = getFirmsFromDebts(expectedDebts)
                    val paidFirms = getFirmsFromPaid(paidPayments)
                    val rawParsedSummaries = mergeDebtAndPaidFirms(debtFirms, paidFirms)

                    val (newFirms, firmsToUpdate) = prepareUnifiedFirmSummaries(rawParsedSummaries)

                    withContext(Dispatchers.Main) {

                        if (newFirms.isNotEmpty() || firmsToUpdate.isNotEmpty()) {
                            _showSaveDialog.value = Pair(newFirms, firmsToUpdate)
                        } else {
                            loadAllFirms()
                            Toast.makeText(
                                applicationContext,
                                "No new firms or updates found.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        expectedFileUriWithConfig = null
                        paidFileUriWithConfig = null
                        _isLoading.value = false

                    }
                } else {
                    Log.e("ViewModel", "Failed to open one or both input streams.")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            applicationContext,
                            "Failed to open files.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("ViewModel", "Error loading Excel files: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        applicationContext,
                        "Error loading Excel files: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }


    fun mergeSelectedFirms() {
        val baseId = selectedBaseFirmId ?: return
        if (selectedToMergeIds.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val allFirms = _firms.value

            val baseFirm = allFirms.firstOrNull { it.id == baseId }
            if (baseFirm == null) {
                Log.e("MergeError", "Base firm with ID $baseId not found!")
                return@launch
            }

            val firmsToMerge = allFirms.filter { it.id in selectedToMergeIds }

            if (firmsToMerge.isEmpty()) {
                Log.w("MergeWarning", "No firms to merge. Exiting.")
                return@launch
            }

            val allFirmsForMerge = listOf(baseFirm) + firmsToMerge

            val combinedDebtsMap = mutableMapOf<String, DebtEntry>()
            val combinedPaymentsMap = mutableMapOf<String, PaymentEntry>()
            val combinedOriginalDebtNames = mutableSetOf<String>()
            val combinedOriginalPaymentNames = mutableSetOf<String>()

            allFirmsForMerge.forEach { firm ->
                firm.debts.forEach { debt -> combinedDebtsMap[debt.serialId] = debt }
                firm.payments.forEach { payment -> combinedPaymentsMap[payment.serialId] = payment }
                combinedOriginalDebtNames.addAll(firm.originalDebtNames)
                combinedOriginalPaymentNames.addAll(firm.originalPaymentNames)
            }

            Log.d("MergeInfo", "Merging into base firm: ${baseFirm.name}")

            val mergedFirm = baseFirm.copy(
                name = "${baseFirm.name} (M)",
                debts = combinedDebtsMap.values.toList(),
                payments = combinedPaymentsMap.values.toList(),
                totalDebt = combinedDebtsMap.values.sumOf { it.amount },
                totalPaid = combinedPaymentsMap.values.sumOf { it.amount },
                remainingDebt = combinedDebtsMap.values.sumOf { it.amount } - combinedPaymentsMap.values.sumOf { it.amount },
                originalDebtNames = combinedOriginalDebtNames,
                originalPaymentNames = combinedOriginalPaymentNames,
                uniqueDebtId = baseFirm.uniqueDebtId ?: allFirmsForMerge.firstOrNull { it.uniqueDebtId != null }?.uniqueDebtId
            )

            val firmsToDelete = allFirmsForMerge.filter { it.id != baseFirm.id }
            val entitiesToDelete = firmsToDelete.map { it.toEntity() }

            try {
                firmSummaryDao.updateFirmSummary(mergedFirm.toEntity())
                if (entitiesToDelete.isNotEmpty()) {
                    firmSummaryDao.deleteFirmSummaries(entitiesToDelete)
                }
            } catch (e: Exception) {
                Log.e("MergeError", "Error updating or deleting firms: ${e.message}")
                withContext(Dispatchers.Main) {
                    resetMergeMode()
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                loadAllFirms()
                resetMergeMode()
            }
        }
    }

    fun deleteSelectedFirms() {
        viewModelScope.launch(Dispatchers.IO) {
            val firmsToDelete = firmsToDisplay.first().filter { firm ->
                firmsSelectedForDeletion.contains(firm.id)
            }
            firmSummaryDao.deleteFirmSummaries(firmsToDelete.map { it.toEntity() })

            _firms.value = firmSummaryDao.getAllFirmSummaries().first().map { it.toDomain() }

            withContext(Dispatchers.Main) {
                resetDeleteMode()
            }
        }
    }


    private suspend fun prepareUnifiedFirmSummaries(
        newlyParsedFirms: List<FirmSummary>
    ): Pair<List<FirmSummary>, List<FirmSummary>> {
        val existingFirmsFromDb = firmSummaryDao.getAllFirmSummaries().first().map { it.toDomain() }
        if(existingFirmsFromDb.isEmpty()){
            return  Pair(newlyParsedFirms,mutableListOf<FirmSummary>() )
        }

        val existingWithUniqueIdFromDb = mutableMapOf<String,FirmSummary>()
        val existingStandardFromDb = mutableListOf<FirmSummary>()
        val existingManuallyMergedFromDb = mutableListOf<FirmSummary>()
        val originalNameToMergedFirmMap = mutableMapOf<String, FirmSummary>()

        for (firm in existingFirmsFromDb) {
            if (firm.uniqueDebtId != null) {
                existingWithUniqueIdFromDb[firm.uniqueDebtId!!] = firm

            } else {
                existingStandardFromDb.add(firm)
            }
            if (firm.name.endsWith("(M)")) {
                existingManuallyMergedFromDb.add(firm)
            }
        }
        existingManuallyMergedFromDb.forEach { mergedFirm ->
            mergedFirm.originalDebtNames.forEach { originalName ->
                originalNameToMergedFirmMap[originalName] = mergedFirm
            }
            mergedFirm.originalPaymentNames.forEach { originalName ->
                originalNameToMergedFirmMap[originalName] = mergedFirm
            }
        }
        val newFirms = mutableListOf<FirmSummary>()
        val updatedFirms = mutableListOf<FirmSummary>()

        for (newFirm in newlyParsedFirms) {
            var matchedExistingFirm: FirmSummary? = null

            if (newFirm.uniqueDebtId != null) {
                    matchedExistingFirm = existingWithUniqueIdFromDb[newFirm.uniqueDebtId]

                if (matchedExistingFirm == null) {
                        matchedExistingFirm = existingStandardFromDb.firstOrNull { existing ->
                        areFirmNamesSimilar(existing.name, newFirm.name)
                    }
                    if (matchedExistingFirm == null) {
                        for (name in newFirm.originalDebtNames) {
                            matchedExistingFirm = originalNameToMergedFirmMap[name]
                            if (matchedExistingFirm != null) {
                                break
                            }
                        }
                        if (matchedExistingFirm == null) {
                            for (name in newFirm.originalPaymentNames) {
                                Log.e("AAAA","mss__ ${name}")

                                matchedExistingFirm = originalNameToMergedFirmMap[name]
                                if (matchedExistingFirm != null) {

                                    break
                                }
                            }
                        }
                    }
                }
            }else{
                matchedExistingFirm = existingFirmsFromDb.firstOrNull { existing ->
                    areFirmNamesSimilar(existing.name, newFirm.name)
                }
                if (matchedExistingFirm == null) {
                    for (name in newFirm.originalDebtNames) {
                        Log.e("AAAA","orig dept names $name")
                        matchedExistingFirm = originalNameToMergedFirmMap[name]
                        if (matchedExistingFirm != null) {
                            break
                        }
                    }
                    if (matchedExistingFirm == null) {
                        for (name in newFirm.originalPaymentNames) {
                            matchedExistingFirm = originalNameToMergedFirmMap[name]
                            if (matchedExistingFirm != null) {
                                break
                            }
                        }
                    }
                }
            }
            if (matchedExistingFirm != null) {

                if (hasFirmSummaryChanged(matchedExistingFirm, newFirm)) {
                    val updatedFirm = mergeFirmSummaries(matchedExistingFirm, newFirm)
                    updatedFirms.add(updatedFirm)
                }
            } else {
                newFirms.add(newFirm)
            }
        }

        return Pair(newFirms, updatedFirms)
    }

    fun hasFirmSummaryChanged(existing: FirmSummary, new: FirmSummary): Boolean {

        val hasNewDebts = new.debts.any { newDebt ->
            existing.debts.firstOrNull { it.serialId == newDebt.serialId } == null
        }

        val hasNewPayments = new.payments.any { newPayment ->
            existing.payments.firstOrNull { it.serialId == newPayment.serialId } == null
        }

        return hasNewDebts || hasNewPayments
    }

    private fun mergeFirmSummaries(existing: FirmSummary, new: FirmSummary): FirmSummary {
        val allDebts = (existing.debts + new.debts).distinctBy { it.serialId }
        val allPayments = (existing.payments + new.payments).distinctBy { it.serialId }

        return existing.copy(
            totalDebt = allDebts.sumOf { it.amount },
            totalPaid = allPayments.sumOf { it.amount },
            remainingDebt = allDebts.sumOf { it.amount } - allPayments.sumOf { it.amount },
            debts = allDebts,
            payments = allPayments,
            originalDebtNames = existing.originalDebtNames + new.originalDebtNames,
            originalPaymentNames = existing.originalPaymentNames + new.originalPaymentNames,
            uniqueDebtId = existing.uniqueDebtId ?:new.uniqueDebtId
        )
    }


    fun onFilterSelected(filter: FilterType) {
        selectedFilter = filter
    }


    fun onSortToggle(isSorted: Boolean) {
        sortAlphabetically = isSorted
    }

    fun onSelectBaseFirm(id: Long) {
        selectedBaseFirmId = id
        selectedToMergeIds = emptySet()
    }

    fun onToggleMergeFirm(id: Long) {
        if (id == selectedBaseFirmId) return
        selectedToMergeIds = if (selectedToMergeIds.contains(id)) {
            selectedToMergeIds - id
        } else {
            selectedToMergeIds + id
        }
    }

    fun onToggleDeleteFirm(firmId: Long) {
        firmsSelectedForDeletion = if (firmsSelectedForDeletion.contains(firmId)) {
            firmsSelectedForDeletion - firmId
        } else {
            firmsSelectedForDeletion + firmId
        }
    }



    fun onSelectAllForDeletion(firms: List<FirmSummary>) {
        val allFirmIds = firms.map { it.id }.toSet()
        firmsSelectedForDeletion = if (firmsSelectedForDeletion.size == allFirmIds.size) {
            emptySet()
        } else {
            allFirmIds
        }
    }

    fun onEnterDeleteMode() {
        isDeleteMode = true
    }

    fun onEnterMergeMode() {
        isMergeMode = true
    }

    fun onExitDeleteMode() {
        isDeleteMode = false
        firmsSelectedForDeletion = emptySet()
    }

    fun onExitMergeMode() {
        isMergeMode = false
        firmsSelectedForMergeing = emptySet()
    }

    fun onShowDeleteConfirmationDialog() {
        showDeleteConfirmationDialog = true
    }

    fun onDismissDeleteConfirmationDialog() {
        showDeleteConfirmationDialog = false
    }

    fun onShowExpectedConfigDialog() {
        isConfigForExpectedFile = true
        tempColumnConfigForDialog = ColumnConfig.DEFAULT_EXPECTED
        showExpectedColumnConfigDialog = true
    }

    fun onDismissExpectedConfigDialog() {
        showExpectedColumnConfigDialog = false
    }

    fun onShowPaidConfigDialog() {
        isConfigForExpectedFile = false
        tempColumnConfigForDialog = ColumnConfig.DEFAULT_PAID
        showPaidColumnConfigDialog = true
    }

    fun onDismissPaidConfigDialog() {
        showPaidColumnConfigDialog = false
    }

    fun onUpdateTempConfig(config: ColumnConfig) {
        tempColumnConfigForDialog = config
    }

    fun onPermissionDenied() {
        showPermissionDeniedDialog = true
    }

    fun onDismissPermissionDeniedDialog() {
        showPermissionDeniedDialog = false
    }

    fun resetMergeSelection() {
        selectedBaseFirmId = null
        selectedToMergeIds = emptySet()
        expectedFileUriWithConfig = null
        paidFileUriWithConfig = null
    }

    fun resetDeleteMode() {
        firmsSelectedForDeletion = emptySet()
        isDeleteMode = false
    }

    fun resetMergeMode() {
        isMergeMode = false
        selectedBaseFirmId = null
        selectedToMergeIds = emptySet()
    }


    fun triggerExcelExportForSelectedFilter(
        context: android.content.Context,
        uri: Uri,
        firmsToExport: List<FirmSummary>
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            generateFirmSummaryExcel(uri,context, firmsToExport)
            Toast.makeText(context, "Exporting firms to Excel...", Toast.LENGTH_SHORT).show()
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                generateFirmSummaryExcel(uri,context, firmsToExport)
                Toast.makeText(context, "Exporting firms to Excel...", Toast.LENGTH_SHORT).show()
            } else {
                shouldRequestPermission = true
            }
        }
    }
}
