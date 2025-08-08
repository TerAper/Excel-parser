package com.example.excel

import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

fun tryParseDate(dateString: String): String? {
    val formats = listOf("yyyy-MM-dd", "dd.MM.yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy")
    for (format in formats) {
        try {
            val parser = SimpleDateFormat(format, Locale.getDefault())
            parser.isLenient = false
            val date = parser.parse(dateString)
            return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date!!)
        } catch (_: Exception) {}
    }
    return null
}

fun findDataStartRow(
    sheet: org.apache.poi.ss.usermodel.Sheet,
    dateColIndex: Int,
    amountColIndex: Int,
    maxRowsToScan: Int = 50
): Int {
    val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    for (i in 0 until sheet.physicalNumberOfRows.coerceAtMost(maxRowsToScan)) {
        val row = sheet.getRow(i) ?: continue
        val dateCell = row.getCell(dateColIndex)
        val amountCell = row.getCell(amountColIndex)

        var isDateValid = false
        if (dateCell != null) {
            when (dateCell.cellType) {
                CellType.NUMERIC -> isDateValid = DateUtil.isCellDateFormatted(dateCell)
                CellType.STRING -> try {
                    dateFormatter.parse(dateCell.stringCellValue.trim())
                    isDateValid = true
                } catch (_: Exception) {}
                else -> {}
            }
        }

        var isAmountValid = false
        if (amountCell != null) {
            when (amountCell.cellType) {
                CellType.NUMERIC -> isAmountValid = true
                CellType.STRING -> {
                    isAmountValid = amountCell.stringCellValue.trim().replace(",", "").toDoubleOrNull() != null
                }
                else -> {}
            }
        }

        if (isDateValid && isAmountValid) return i
    }
    return 0
}

fun readPaidTransfersWithNames(inputStream: InputStream, config: ColumnConfig): List<PaymentEntry> {
    val payments = mutableListOf<PaymentEntry>()
    WorkbookFactory.create(inputStream).use { workbook ->
        val sheet = workbook.getSheetAt(0)
        val startRow = findDataStartRow(sheet, config.dateCol, config.amountCol)

        for (i in startRow..sheet.lastRowNum) {
            val row = sheet.getRow(i) ?: continue
            val rawName = row.getCell(config.nameCol)?.toString()?.trim() ?: ""
            val serialId = row.getCell(config.serialIdCol)?.toString()?.trim() ?: ""
            val amount = row.getCell(config.amountCol)?.toString()?.trim()?.replace(",", "")?.toDoubleOrNull() ?: 0.0
            val dateCell = row.getCell(config.dateCol)
            val date = when (dateCell?.cellType) {
                CellType.NUMERIC -> if (DateUtil.isCellDateFormatted(dateCell))
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(dateCell.dateCellValue) else ""
                CellType.STRING -> tryParseDate(dateCell.stringCellValue.trim()) ?: ""
                else -> ""
            }
            if (rawName.isNotBlank() && amount > 0 && serialId.isNotBlank() && date.isNotBlank()) {
                payments.add(PaymentEntry(rawName,serialId, amount, date))
            }
        }
    }
    return payments
}

fun readExpectedDebtsWithNames(inputStream: InputStream, config: ColumnConfig): List<DebtEntry> {
    val debts = mutableListOf<DebtEntry>()
    WorkbookFactory.create(inputStream).use { workbook ->
        val sheet = workbook.getSheetAt(0)
        val startRow = findDataStartRow(sheet, config.dateCol, config.amountCol)

        for (i in startRow..sheet.lastRowNum) {
            val row = sheet.getRow(i) ?: continue
            val rawName = row.getCell(config.nameCol)?.toString()?.trim() ?: ""
            val serialId = row.getCell(config.serialIdCol)?.toString()?.trim() ?: ""
            val amount = row.getCell(config.amountCol)?.numericCellValue ?: 0.0
            val dateCell = row.getCell(config.dateCol)

            val uniqueDebtId = config.uniqueIdCol.let { colIndex ->
                row.getCell(colIndex)?.toString()?.trim()
            }

            val date = when (dateCell?.cellType) {
                CellType.NUMERIC -> if (DateUtil.isCellDateFormatted(dateCell))
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(dateCell.dateCellValue) else ""
                CellType.STRING -> tryParseDate(dateCell.stringCellValue.trim()) ?: ""
                else -> ""
            }
            if (rawName.isNotBlank() && amount > 0 && serialId.isNotBlank() && date.isNotBlank()) {
                debts.add(DebtEntry(rawName,serialId, amount, date, uniqueDebtId))
            }
        }
    }
    return debts
}