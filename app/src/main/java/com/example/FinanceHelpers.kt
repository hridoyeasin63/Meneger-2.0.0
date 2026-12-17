package com.example

data class Repayment(val amount: Double, val timestamp: Long)

fun parseRepayments(repaymentsCsv: String?): List<Repayment> {
    val safeCsv = (repaymentsCsv ?: "").trim()
    if (safeCsv.isEmpty()) return emptyList()
    return safeCsv.split(";").mapNotNull {
        val parts = it.split("|")
        if (parts.size == 2) {
            val amt = parts[0].toDoubleOrNull()
            val ts = parts[1].toLongOrNull()
            if (amt != null && ts != null) {
                Repayment(amt, ts)
            } else null
        } else null
    }
}

fun formatRepayments(repayments: List<Repayment>): String {
    return repayments.joinToString(";") { "${it.amount}|${it.timestamp}" }
}

fun expandTransactions(txList: List<TransactionEntity>?): List<TransactionEntity> {
    if (txList == null) return emptyList()
    val result = ArrayList<TransactionEntity>()
    for (tx in txList) {
        if (!tx.isPersonal) {
            result.add(
                tx.copy(
                    category = tx.category ?: "General",
                    personName = tx.personName ?: "General",
                    note = tx.note ?: "",
                    type = tx.type ?: "EXPENSE",
                    repaymentsCsv = tx.repaymentsCsv ?: ""
                )
            )
        }
    }
    return result
}

fun convertToBengaliNumber(numberStr: String): String = numberStr
