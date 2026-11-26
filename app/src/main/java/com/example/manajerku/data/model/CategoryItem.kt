package com.example.manajerku.data.model

data class CategoryItem(
    val id: String = "",
    val name: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val iconName: String = "category",
    val colorHex: Long = 0xFF1E6091,
    val isDefault: Boolean = false
) {
    companion object {
        val defaultCategories = listOf(
            CategoryItem("cat_food", "Makanan & Minuman", TransactionType.EXPENSE, "restaurant", 0xFFE65100, true),
            CategoryItem("cat_transport", "Transportasi", TransactionType.EXPENSE, "directions_car", 0xFF0277BD, true),
            CategoryItem("cat_shopping", "Belanja", TransactionType.EXPENSE, "shopping_cart", 0xFF8E24AA, true),
            CategoryItem("cat_bills", "Tagihan & Utilitas", TransactionType.EXPENSE, "receipt_long", 0xFFC2185B, true),
            CategoryItem("cat_entertainment", "Hiburan", TransactionType.EXPENSE, "sports_esports", 0xFF5E35B1, true),
            CategoryItem("cat_health", "Kesehatan", TransactionType.EXPENSE, "medical_services", 0xFF00897B, true),
            CategoryItem("cat_education", "Pendidikan", TransactionType.EXPENSE, "school", 0xFF3949AB, true),
            CategoryItem("cat_salary", "Gaji Pokok", TransactionType.INCOME, "account_balance_wallet", 0xFF2E7D32, true),
            CategoryItem("cat_bonus", "Bonus & Tunjangan", TransactionType.INCOME, "redeem", 0xFF388E3C, true),
            CategoryItem("cat_business", "Bisnis & Usaha", TransactionType.INCOME, "storefront", 0xFF00796B, true),
            CategoryItem("cat_investment", "Investasi", TransactionType.INCOME, "trending_up", 0xFF1565C0, true),
            CategoryItem("cat_other_income", "Pemasukan Lain", TransactionType.INCOME, "paid", 0xFF558B2F, true),
            CategoryItem("cat_other_expense", "Pengeluaran Lain", TransactionType.EXPENSE, "more_horiz", 0xFF546E7A, true)
        )
    }
}
