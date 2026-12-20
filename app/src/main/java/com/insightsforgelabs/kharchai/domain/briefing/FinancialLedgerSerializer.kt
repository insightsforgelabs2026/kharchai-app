package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.dao.FinancialTransactionDao
import kotlinx.serialization.json.Json

class FinancialLedgerSerializer(
    private val dao: FinancialTransactionDao,
    private val json: Json = Json { encodeDefaults = true }
) {
    suspend fun buildJson(
        currency: CurrencySpec = CurrencySpec("INR", "₹", 2)
    ): String {
        require(currency.minorUnit >= 0) { "Minor unit must be non-negative" }
        val ledger = FinancialLedger(
            dataRevision = dao.latestRevision(),
            currency = currency,
            transactions = dao.readAll()
        )
        return json.encodeToString(FinancialLedger.serializer(), ledger)
    }
}
