package com.insightsforgelabs.kharchai.data.rules

import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity

/**
 * SINGLE SOURCE OF TRUTH for merchant → category rules.
 * Seeded into the category_rules table on first run; the live ingest path,
 * history sync, and Recategorize all read from that table — never from here directly.
 * To change categorization behavior, edit this list and bump the seed version.
 */
object MerchantCategories {

    const val SEED_VERSION = 1

    val DEFAULT_CATEGORY_RULES: List<CategoryRuleEntity> = listOf(
        // Food & Dining
        "swiggy" to "Food & Dining", "zomato" to "Food & Dining", "eatsure" to "Food & Dining",
        "dominos" to "Food & Dining", "pizzahut" to "Food & Dining", "kfc" to "Food & Dining",
        "mcdonald" to "Food & Dining", "starbucks" to "Food & Dining", "chai" to "Food & Dining",
        "restaurant" to "Food & Dining", "bakery" to "Food & Dining",
        // Groceries
        "bigbasket" to "Groceries", "blinkit" to "Groceries", "zepto" to "Groceries",
        "dunzo" to "Groceries", "instamart" to "Groceries", "jiomart" to "Groceries",
        "dmart" to "Groceries", "grocery" to "Groceries", "kirana" to "Groceries",
        // Transport & Travel
        "uber" to "Travel", "ola" to "Travel", "rapido" to "Travel",
        "irctc" to "Travel", "railway" to "Travel", "redbus" to "Travel",
        "makemytrip" to "Travel", "goibibo" to "Travel", "yatra" to "Travel",
        "indigo" to "Travel", "airindia" to "Travel", "metro" to "Travel",
        // Fuel
        "petrol" to "Fuel", "iocl" to "Fuel", "indianoil" to "Fuel",
        "hp" to "Fuel", "bharatpetroleum" to "Fuel", "bpcl" to "Fuel", "shell" to "Fuel",
        // Shopping
        "amazon" to "Shopping", "flipkart" to "Shopping", "myntra" to "Shopping",
        "ajio" to "Shopping", "meesho" to "Shopping", "nykaa" to "Shopping",
        "tata" to "Shopping", "reliance" to "Shopping", "croma" to "Shopping",
        // Entertainment & Subscriptions
        "netflix" to "Entertainment", "spotify" to "Entertainment", "hotstar" to "Entertainment",
        "youtube" to "Entertainment", "prime video" to "Entertainment", "bookmyshow" to "Entertainment",
        "spotify" to "Subscriptions", "netflix" to "Subscriptions",
        // Utilities & Telecom
        "jio" to "Utilities", "airtel" to "Utilities", "vodafone" to "Utilities",
        "vi care" to "Utilities", "bsnl" to "Utilities", "electricity" to "Utilities",
        "bescom" to "Utilities", "tneb" to "Utilities", "gas bill" to "Utilities",
        "broadband" to "Utilities", "act fibernet" to "Utilities", "postpaid" to "Utilities",
        // Health
        "apollo" to "Health", "medplus" to "Health", "pharmeasy" to "Health",
        "1mg" to "Health", "hospital" to "Health", "pharmacy" to "Health",
        "cultfit" to "Health", "gym" to "Health",
        // Investment & Insurance
        "zerodha" to "Investment", "groww" to "Investment", "upstox" to "Investment",
        "finzoom" to "Investment", "kuvera" to "Investment", "etmoney" to "Investment",
        "lic" to "Insurance", "insurance" to "Insurance", "policybazaar" to "Insurance",
        // Education
        "school" to "Education", "college" to "Education", "udemy" to "Education",
        "coursera" to "Education", "byju" to "Education",
        // Transfers & Finance — gateways are transfers, but EMI/loans are REAL expenses
        // (misclassifying EMI as Transfer silently removes it from "where money went").
        "payu" to "Transfer", "cashfree" to "Transfer", "razorpay" to "Transfer",
        // EMI & Loans
        "emi" to "EMI & Loans", "loan" to "EMI & Loans", "mortgage" to "EMI & Loans",
        "lending" to "EMI & Loans",
        // Household
        "household" to "Household", "rent" to "Household", "maid" to "Household",
        // Business
        "business" to "Business", "gst" to "Business",
        // Investment extras
        "stocks" to "Investment", "mutual fund" to "Investment",
        // Income markers (credits)
        "salary" to "Income"
    ).map { (kw, cat) -> CategoryRuleEntity(merchantKeyword = kw, category = cat) }
}
