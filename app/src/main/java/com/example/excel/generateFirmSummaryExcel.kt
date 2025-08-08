package com.example.excel

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.IOException
import java.text.DecimalFormat


fun generateFirmSummaryExcel(uri: Uri, context: Context, firmsSummary: List<FirmSummary>) {
    val workbook = XSSFWorkbook()
    val decimalFormat = DecimalFormat("#,##0.00")
    var grandTotalRemainingDebt = 0.0
    val sheet = workbook.createSheet("Combined Debt Summary")
    var rowNum = 0

    try {
        // --- Cell Styles (Your existing style definitions) ---
        val headerStyle = workbook.createCellStyle().apply {
            val headerFont = workbook.createFont().apply { bold = true; fontHeightInPoints = 12.toShort() }
            setFont(headerFont)
            fillForegroundColor = IndexedColors.GREY_25_PERCENT.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            borderBottom = BorderStyle.THIN; borderTop = BorderStyle.THIN; borderLeft = BorderStyle.THIN; borderRight = BorderStyle.THIN
        }
        val titleStyle = workbook.createCellStyle().apply {
            val titleFont = workbook.createFont().apply { bold = true; fontHeightInPoints = 18.toShort() }
            setFont(titleFont)
            alignment = HorizontalAlignment.CENTER
        }
        val sectionHeaderStyle = workbook.createCellStyle().apply {
            val sectionHeaderFont = workbook.createFont().apply { bold = true; fontHeightInPoints = 14.toShort() }
            setFont(sectionHeaderFont)
        }
        val dataStyle = workbook.createCellStyle().apply {
            borderBottom = BorderStyle.THIN; borderTop = BorderStyle.THIN; borderLeft = BorderStyle.THIN; borderRight = BorderStyle.THIN
        }
        val currencyStyle = workbook.createCellStyle().apply {
            dataFormat = workbook.createDataFormat().getFormat("#,##0.00")
            borderBottom = BorderStyle.THIN; borderTop = BorderStyle.THIN; borderLeft = BorderStyle.THIN; borderRight = BorderStyle.THIN
        }
        val totalStyle = workbook.createCellStyle().apply {
            val totalFont = workbook.createFont().apply { bold = true; fontHeightInPoints = 12.toShort() }
            setFont(totalFont)
        }

        // Add a general title
        sheet.createRow(rowNum++).createCell(0).apply {
            setCellValue("Combined Debt and Payment Summary")
            cellStyle = titleStyle
        }
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 3))
        rowNum++

        // Loop through each firm and add its data to the single sheet
        for (firmSummary in firmsSummary) {

            val originalName = firmSummary.originalDebtNames.firstOrNull() ?: firmSummary.name
            val firmTitleRow = sheet.createRow(rowNum++)
            val firmTitleCell = firmTitleRow.createCell(0)
            firmTitleCell.setCellValue(originalName)
            firmTitleCell.cellStyle = sectionHeaderStyle
            sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(rowNum - 1, rowNum - 1, 0, 3))
            rowNum++
            sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ԴՈՒՐՍ ԳՐՎԱԾ ՀԱՇԻՎՆԵՐ"); cellStyle = totalStyle }
            val debtHeaderRow = sheet.createRow(rowNum++)
            debtHeaderRow.createCell(0).apply { setCellValue("ՀԱՇԻՎԻ ԿՈԴ"); cellStyle = headerStyle }
            debtHeaderRow.createCell(1).apply { setCellValue("ԳՈՒՄԱՐ "); cellStyle = headerStyle }
            debtHeaderRow.createCell(2).apply { setCellValue("ԱՄՍԱԹԻՎ"); cellStyle = headerStyle }
            if (firmSummary.debts.isEmpty()) {
                sheet.createRow(rowNum++).createCell(0).apply { setCellValue("No debt entries."); cellStyle = dataStyle }
            } else {
                for (debt in firmSummary.debts) {
                    val row = sheet.createRow(rowNum++)
                    row.createCell(0).apply { setCellValue(debt.serialId); cellStyle = dataStyle }
                    row.createCell(1).apply { setCellValue(debt.amount); cellStyle = currencyStyle }
                    row.createCell(2).apply { setCellValue(debt.date); cellStyle = dataStyle }
                }
            }
            rowNum++
            sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ՎՃԱՐՈՒՄՆԵՐ"); cellStyle = totalStyle }
            val paymentHeaderRow = sheet.createRow(rowNum++)
            paymentHeaderRow.createCell(0).apply { setCellValue("ՓՈԽԱՆՑՄԱՆ ՀԱՄԱՐ"); cellStyle = headerStyle }
            paymentHeaderRow.createCell(1).apply { setCellValue("ԳՈՒՄԱՐ"); cellStyle = headerStyle }
            paymentHeaderRow.createCell(2).apply { setCellValue("ԱՄՍԱԹԻՎ"); cellStyle = headerStyle }
            if (firmSummary.payments.isEmpty()) {
                sheet.createRow(rowNum++).createCell(0).apply { setCellValue("No payment entries."); cellStyle = dataStyle }
            } else {
                for (payment in firmSummary.payments) {
                    val row = sheet.createRow(rowNum++)
                    row.createCell(0).apply { setCellValue(payment.serialId); cellStyle = dataStyle }
                    row.createCell(1).apply { setCellValue(payment.amount); cellStyle = currencyStyle }
                    row.createCell(2).apply { setCellValue(payment.date); cellStyle = dataStyle }
                }
            }
            rowNum++
            sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ԸՆՀԱՆՈՒՐ ՊԱՐՏՔ: ${decimalFormat.format(firmSummary.totalDebt)}"); cellStyle = totalStyle }
            sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ԸՆՀԱՆՈՒՐ ՎՃԱՐՎԱԾ: ${decimalFormat.format(firmSummary.totalPaid)}"); cellStyle = totalStyle }
            sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ԸՆԴԱՄԵՆԸ ՊԱՐՏՔ: ${decimalFormat.format(firmSummary.remainingDebt)}"); cellStyle = totalStyle }
            rowNum++
            rowNum++
            grandTotalRemainingDebt += firmSummary.remainingDebt
        }

        rowNum++
        sheet.createRow(rowNum++).createCell(0).apply { setCellValue("ԸՆՀԱՆՈՒՐ ՄՆԱՑՈՐԴԱՅԻՆ ՊԱՐՏՔ: "); cellStyle = totalStyle }
        sheet.getRow(rowNum - 1).createCell(1).apply { setCellValue(decimalFormat.format(grandTotalRemainingDebt)); cellStyle = totalStyle }

        // Manually set column widths
        sheet.setColumnWidth(0, 256 * 25)
        sheet.setColumnWidth(1, 256 * 20)
        sheet.setColumnWidth(2, 256 * 20)
        sheet.setColumnWidth(3, 256 * 20)


        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
            workbook.write(outputStream)
        }
        Toast.makeText(context, "Excel file saved successfully", Toast.LENGTH_LONG).show()

    } catch (e: IOException) {
        Log.e("EXCEL_GENERATION", "Error generating Excel: ${e.message}", e)
        Toast.makeText(context, "Error generating Excel: ${e.message}", Toast.LENGTH_LONG).show()
    } finally {
        try {
            workbook.close()
        } catch (e: IOException) {
            Log.e("EXCEL_GENERATION", "Error closing workbook: ${e.message}", e)
        }
    }
}