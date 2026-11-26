package com.example.manajerku.data.model

enum class TransactionType {
    INCOME, EXPENSE
}

data class TransactionItem(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: TransactionType = TransactionType.EXPENSE,
    val category: String = "Lainnya",
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    val paymentMethod: String = "Tunai",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        val paymentMethods = listOf(
            "Tunai",
            "Transfer Bank",
            "E-Wallet (GoPay, OVO, Dana)",
            "Kartu Debit",
            "Kartu Kredit",
            "Lainnya"
        )
    }
}
