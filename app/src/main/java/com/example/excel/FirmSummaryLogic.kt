package com.example.excel
import java.util.Locale
import kotlin.math.max

fun cleanFirmNameKeepSpecial(raw: String): String {
    val removeSymbols = "[,()\"*><'_\\-]".toRegex()

    var cleaned = raw.replace(Regex("""(?i)[«"<]*\s*ԵՐԵՎԱՆԻ"""), " ").replace(Regex("""(?i)[«"<]*\s*ՀԱՅԱՍՏԱՆ"""), " ")

    val prefixRegex = Regex("""(?i)[«"<]*\s*(հ|հ\.?|հ․|թիվ\.?|թիվ|h\.?|H\.?)\s*(\d+)""")
    cleaned = cleaned.replace(prefixRegex) { matchResult ->
        " ${matchResult.groupValues[2]} "
    }

    cleaned = cleaned
        .replace(removeSymbols, " ")
        .replace("«", " ")
        .replace("»", " ")
        .replace("\\s+".toRegex(), " ")
        .trim()

    return cleaned
}

// Finds the first number in the string
private fun extractNumberPartWithPrefix(name: String): Pair<String?, Int?> {
    val numberPattern = Regex("""\b(\d+)\b""")
    val match = numberPattern.find(name)
    return if (match != null) {
        val numberOnly = match.groupValues[1]
        val numberStartIndex = match.range.first
        numberOnly to numberStartIndex
    } else {
        null to null
    }
}

// Gets the part to use for comparison
private fun getComparisonPart(name: String, charCount: Int = 10): String {
    val specialWords = listOf("ՓԲԸ", "ՍՊԸ", "ԱՁ")
    val cleaned = cleanFirmNameKeepSpecial(name)
    val (number, index) = extractNumberPartWithPrefix(cleaned)

    if (number != null && index != null) {
        val afterNumber = cleaned.substring(index + number.length).trimStart()
        val hasSpecialAfter = specialWords.any { afterNumber.startsWith(it, ignoreCase = true) }
        return if (hasSpecialAfter) {
            cleaned.take(index).takeLast(charCount).uppercase(Locale.getDefault())
        } else {
            val rightPart = cleaned.drop(index + number.length).trimStart()
            rightPart.take(charCount).uppercase(Locale.getDefault())
        }
    }
    return cleaned.take(charCount).uppercase(Locale.getDefault())
}

// Main similarity check
fun areFirmNamesSimilar(name1: String, name2: String): Boolean {
    val (num1, _) = extractNumberPartWithPrefix(name1)
    val (num2, _) = extractNumberPartWithPrefix(name2)

    // Number presence check
    if (num1 != null || num2 != null) {
        if (num1 == null || num2 == null) return false
        if (num1 != num2) return false

        // ✅ Numbers are equal → compare with 15 chars & 60% threshold
        val part1 = getComparisonPart(name1, 15)
        val part2 = getComparisonPart(name2, 15)
        val ratio = similarityRatio(part1, part2)
        if (ratio >= 0.65) return true

        // Backup left-side comparison
        val cleaned1 = cleanFirmNameKeepSpecial(name1)
        val cleaned2 = cleanFirmNameKeepSpecial(name2)
        val idx1 = cleaned1.indexOf(num1)
        val idx2 = cleaned2.indexOf(num1)
        if (idx1 > 0 && idx2 > 0) {
            val left1 = cleaned1.take(idx1).takeLast(15).uppercase(Locale.getDefault())
            val left2 = cleaned2.take(idx2).takeLast(15).uppercase(Locale.getDefault())
            val leftRatio = similarityRatio(left1, left2)
            return leftRatio >= 0.65
        }
        return false
    }

    // No numbers → 10 chars & 75% threshold
    val part1 = getComparisonPart(name1, 10)
    val part2 = getComparisonPart(name2, 10)
    val ratio = similarityRatio(part1, part2)
    return ratio >= 0.75
}

// Ratio calculation (case-insensitive)
private fun similarityRatio(a: String, b: String): Double {
    val common = longestCommonSubsequence(a.uppercase(Locale.getDefault()), b.uppercase(Locale.getDefault()))
    return common.length.toDouble() / max(a.length, b.length)
}

// Longest Common Subsequence
private fun longestCommonSubsequence(a: String, b: String): String {
    val dp = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            dp[i][j] = if (a[i - 1] == b[j - 1]) {
                dp[i - 1][j - 1] + 1
            } else {
                max(dp[i - 1][j], dp[i][j - 1])
            }
        }
    }
    val sb = StringBuilder()
    var i = a.length
    var j = b.length
    while (i > 0 && j > 0) {
        if (a[i - 1] == b[j - 1]) {
            sb.append(a[i - 1])
            i--; j--
        } else if (dp[i - 1][j] > dp[i][j - 1]) {
            i--
        } else {
            j--
        }
    }
    return sb.reverse().toString()
}


fun getFirmsFromDebts(debtsList: List<DebtEntry>): List<FirmSummary> {

    val firmsById = mutableMapOf<String, FirmSummary>()
    val originalNamesMap = debtsList.groupBy { it.uniqueDebtId }.mapValues { (_, entries) ->
        entries.map { it.rawName }.toSet()
    }

    for (debtEntry in debtsList) {
        val uniqueId = debtEntry.uniqueDebtId

        if (uniqueId != null) {
            val existingFirm = firmsById[uniqueId]

            if (existingFirm != null) {
                // Merge data into the existing firm.
                val updatedFirm = existingFirm.copy(
                    totalDebt = existingFirm.totalDebt + debtEntry.amount,
                    remainingDebt = existingFirm.remainingDebt + debtEntry.amount,
                    debts = existingFirm.debts + debtEntry,
                    originalDebtNames = existingFirm.originalDebtNames + originalNamesMap[uniqueId].orEmpty()
                )
                firmsById[uniqueId] = updatedFirm
            } else {
                // Create a new FirmSummary.
                val name = cleanFirmNameKeepSpecial(debtEntry.rawName)
                firmsById[uniqueId] = FirmSummary(
                    name = name,
                    debts = listOf(debtEntry),
                    payments = emptyList(),
                    totalDebt = debtEntry.amount,
                    totalPaid = 0.0,
                    remainingDebt = debtEntry.amount,
                    originalDebtNames = originalNamesMap[uniqueId].orEmpty(),
                    originalPaymentNames = emptySet(),
                    uniqueDebtId = uniqueId
                )
            }
        }
    }

    return firmsById.values.toList()
}

fun getFirmsFromPaid(paymentsList: List<PaymentEntry>): List<FirmSummary> {

    val firmsByCleanedName = mutableMapOf<String, FirmSummary>()

    for (paymentEntry in paymentsList) {
        val originalName = paymentEntry.rawName
        val totalPaid = paymentEntry.amount
        val cleanedName = cleanFirmNameKeepSpecial(originalName)

        val existingFirmKey = firmsByCleanedName.keys.firstOrNull { areFirmNamesSimilar(it, cleanedName) }

        if (existingFirmKey != null) {
            val existingFirm = firmsByCleanedName[existingFirmKey]!!
            val newTotalPaid = existingFirm.totalPaid + totalPaid

            firmsByCleanedName[existingFirmKey] = existingFirm.copy(
                payments = existingFirm.payments + paymentEntry,
                totalPaid = newTotalPaid,
                remainingDebt = existingFirm.totalDebt,
                originalPaymentNames = existingFirm.originalPaymentNames + originalName
            )
        } else {
            firmsByCleanedName[cleanedName] = FirmSummary(
                name = cleanedName,
                debts = emptyList(),
                payments = listOf(paymentEntry),
                totalDebt = 0.0,
                totalPaid = totalPaid,
                remainingDebt = -totalPaid,
                originalDebtNames = emptySet(),
                originalPaymentNames = setOf(originalName)
            )
        }
    }

    return firmsByCleanedName.values.toList()
}

fun mergeDebtAndPaidFirms(
    debtFirms: List<FirmSummary>,
    paidFirms: List<FirmSummary>
): List<FirmSummary> {

    val mergedFirms = mutableListOf<FirmSummary>()

    // Create a mutable copy of paidFirms so we can remove matched items.
    val paidFirmsToProcess = paidFirms.toMutableList()

    for (debtFirm in debtFirms) {
        val cleanedDebtName = cleanFirmNameKeepSpecial(debtFirm.name)

        // Find a matching paid firm using name similarity.
        val matchedPaidFirm = paidFirmsToProcess.firstOrNull {
            areFirmNamesSimilar(cleanFirmNameKeepSpecial(it.name), cleanedDebtName)
        }

        if (matchedPaidFirm != null) {
            val mergedData = matchedPaidFirm.copy(
                totalDebt = debtFirm.totalDebt,
                remainingDebt = debtFirm.totalDebt - matchedPaidFirm.totalPaid,
                debts = debtFirm.debts,
                originalDebtNames = debtFirm.originalDebtNames,
                uniqueDebtId = debtFirm.uniqueDebtId
            )
            mergedFirms.add(mergedData)

            paidFirmsToProcess.remove(matchedPaidFirm)
        } else {
            // No match found: add the debt-only firm to the merged list.
            mergedFirms.add(debtFirm)
        }
    }

    // Step 2: Add any remaining paid firms that had no match.
    // These are firms that only exist in the paid file.
    mergedFirms.addAll(paidFirmsToProcess)

    return mergedFirms
}
