package com.insightsforgelabs.kharchai.data.seed

import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity

/**
 * Single source of truth for the default merchant -> category mapping.
 * These are inserted once when the database is created.
 *
 * Matching rule: case-insensitive substring, longest keyword wins tiebreak.
 */
object DefaultCategoryRules {

    val ALL: List<CategoryRuleEntity> = listOf(
        // Food & Dining
        CategoryRuleEntity("swiggy", "Food & Dining"),
        CategoryRuleEntity("zomato", "Food & Dining"),
        CategoryRuleEntity("dominos", "Food & Dining"),
        CategoryRuleEntity("pizza hut", "Food & Dining"),
        CategoryRuleEntity("mcdonalds", "Food & Dining"),
        CategoryRuleEntity("burger king", "Food & Dining"),
        CategoryRuleEntity("faasos", "Food & Dining"),
        CategoryRuleEntity("eat fit", "Food & Dining"),
        CategoryRuleEntity("box8", "Food & Dining"),
        CategoryRuleEntity("freshmenu", "Food & Dining"),

        // Travel
        CategoryRuleEntity("uber", "Travel"),
        CategoryRuleEntity("ola", "Travel"),
        CategoryRuleEntity("rapido", "Travel"),
        CategoryRuleEntity("irctc", "Travel"),
        CategoryRuleEntity("redbus", "Travel"),
        CategoryRuleEntity("makemytrip", "Travel"),
        CategoryRuleEntity("goibibo", "Travel"),
        CategoryRuleEntity("yatra", "Travel"),
        CategoryRuleEntity("cleartrip", "Travel"),
        CategoryRuleEntity("indigo", "Travel"),
        CategoryRuleEntity("air india", "Travel"),
        CategoryRuleEntity("vistara", "Travel"),

        // Shopping
        CategoryRuleEntity("amazon", "Shopping"),
        CategoryRuleEntity("flipkart", "Shopping"),
        CategoryRuleEntity("myntra", "Shopping"),
        CategoryRuleEntity("ajio", "Shopping"),
        CategoryRuleEntity("meesho", "Shopping"),
        CategoryRuleEntity("nykaa", "Shopping"),
        CategoryRuleEntity("snapdeal", "Shopping"),
        CategoryRuleEntity("tatacliq", "Shopping"),
        CategoryRuleEntity("shopify", "Shopping"),

        // Subscriptions
        CategoryRuleEntity("netflix", "Subscriptions"),
        CategoryRuleEntity("hotstar", "Subscriptions"),
        CategoryRuleEntity("prime", "Subscriptions"),
        CategoryRuleEntity("spotify", "Subscriptions"),
        CategoryRuleEntity("youtube premium", "Subscriptions"),
        CategoryRuleEntity("sony liv", "Subscriptions"),
        CategoryRuleEntity("zee5", "Subscriptions"),
        CategoryRuleEntity("altbalaji", "Subscriptions"),
        CategoryRuleEntity("apple tv", "Subscriptions"),
        CategoryRuleEntity("disney", "Subscriptions"),

        // Bills & Utilities
        CategoryRuleEntity("jio", "Bills & Utilities"),
        CategoryRuleEntity("airtel", "Bills & Utilities"),
        CategoryRuleEntity("vi ", "Bills & Utilities"),
        CategoryRuleEntity("bsnl", "Bills & Utilities"),
        CategoryRuleEntity("bescom", "Bills & Utilities"),
        CategoryRuleEntity("tata power", "Bills & Utilities"),
        CategoryRuleEntity("mahadiscom", "Bills & Utilities"),
        CategoryRuleEntity("mpcb", "Bills & Utilities"),
        CategoryRuleEntity("water bill", "Bills & Utilities"),
        CategoryRuleEntity("gas bill", "Bills & Utilities"),
        CategoryRuleEntity("broadband", "Bills & Utilities"),
        CategoryRuleEntity("wifi", "Bills & Utilities"),

        // Health
        CategoryRuleEntity("pharmeasy", "Health"),
        CategoryRuleEntity("1mg", "Health"),
        CategoryRuleEntity("apollo", "Health"),
        CategoryRuleEntity("medlife", "Health"),
        CategoryRuleEntity("practo", "Health"),
        CategoryRuleEntity("netmeds", "Health"),
        CategoryRuleEntity("hospital", "Health"),
        CategoryRuleEntity("diagnostic", "Health"),
        CategoryRuleEntity("lab test", "Health"),

        // Groceries
        CategoryRuleEntity("zepto", "Groceries"),
        CategoryRuleEntity("blinkit", "Groceries"),
        CategoryRuleEntity("bigbasket", "Groceries"),
        CategoryRuleEntity("dmart", "Groceries"),
        CategoryRuleEntity("reliance fresh", "Groceries"),
        CategoryRuleEntity("spencer", "Groceries"),
        CategoryRuleEntity("more retail", "Groceries"),
        CategoryRuleEntity("grofers", "Groceries"),
        CategoryRuleEntity("instamart", "Groceries"),

        // Fuel
        CategoryRuleEntity("hpcl", "Fuel"),
        CategoryRuleEntity("hindustan petroleum", "Fuel"),
        CategoryRuleEntity("iocl", "Fuel"),
        CategoryRuleEntity("indian oil", "Fuel"),
        CategoryRuleEntity("bpcl", "Fuel"),
        CategoryRuleEntity("bharat petroleum", "Fuel"),
        CategoryRuleEntity("shell", "Fuel"),
        CategoryRuleEntity("petrol", "Fuel"),
        CategoryRuleEntity("diesel", "Fuel"),
        CategoryRuleEntity("cng", "Fuel"),

        // Housing
        CategoryRuleEntity("rent", "Housing"),
        CategoryRuleEntity("maintenance", "Housing"),
        CategoryRuleEntity("society", "Housing"),
        CategoryRuleEntity("housing", "Housing"),
        CategoryRuleEntity("lease", "Housing"),
        CategoryRuleEntity("deposit", "Housing"),
        CategoryRuleEntity("property tax", "Housing"),
        CategoryRuleEntity("municipal", "Housing"),

        // Education
        CategoryRuleEntity("coursera", "Education"),
        CategoryRuleEntity("udemy", "Education"),
        CategoryRuleEntity("byjus", "Education"),
        CategoryRuleEntity("unacademy", "Education"),
        CategoryRuleEntity("vedantu", "Education"),
        CategoryRuleEntity("upgrad", "Education"),
        CategoryRuleEntity("duolingo", "Education"),
        CategoryRuleEntity("book", "Education"),
        CategoryRuleEntity("coaching", "Education"),

        // Transfer / Financial (exclude or mark separately — kept for mapping)
        CategoryRuleEntity("paytm", "Transfer"),
        CategoryRuleEntity("phonepe", "Transfer"),
        CategoryRuleEntity("google pay", "Transfer"),
        CategoryRuleEntity("gpay", "Transfer"),
        CategoryRuleEntity("bhim", "Transfer"),
        CategoryRuleEntity("upi", "Transfer"),

        // Entertainment
        CategoryRuleEntity("bookmyshow", "Entertainment"),
        CategoryRuleEntity("paytm movies", "Entertainment"),
        CategoryRuleEntity("inox", "Entertainment"),
        CategoryRuleEntity("pvr", "Entertainment"),
        CategoryRuleEntity("gaming", "Entertainment"),
    )
}
