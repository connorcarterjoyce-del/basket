package com.example.data.model

enum class UkSupermarket(
    val id: String,
    val displayName: String,
    val loyaltyCard: String?,
    val searchUrlTemplate: String,
    val typicalDeliveryFeeGbp: Double?,
    val minOrderGbp: Double?,
    val liveIntegrationStatus: String,
    val priceIndexFactor: Double
) {
    TESCO("tesco", "Tesco", "Clubcard", "https://www.tesco.com/groceries/en-GB/search?query=%s", 4.50, 50.0, "No public live API — reference guide & search link", 1.00),
    ASDA("asda", "ASDA", "Rewards", "https://groceries.asda.com/search/%s", 4.00, 40.0, "No public live API — reference guide & search link", 0.96),
    SAINSBURYS("sainsburys", "Sainsbury's", "Nectar", "https://www.sainsburys.co.uk/gol-ui/SearchResults/%s", 4.50, 40.0, "No public live API — reference guide & search link", 1.05),
    MORRISONS("morrisons", "Morrisons", "More Card", "https://groceries.morrisons.com/search?entry=%s", 4.00, 40.0, "No public live API — reference guide & search link", 0.99),
    ALDI("aldi", "Aldi", null, "https://groceries.aldi.co.uk/en-GB/Search?keywords=%s", null, null, "In-store only — no live online grocery API", 0.87),
    LIDL("lidl", "Lidl", "Lidl Plus", "https://www.lidl.co.uk/search?query=%s", null, null, "In-store only — no live online grocery API", 0.88),
    ICELAND("iceland", "Iceland", "Bonus Card", "https://www.iceland.co.uk/search?q=%s", 3.50, 40.0, "No public live API — reference guide & search link", 0.94),
    WAITROSE("waitrose", "Waitrose", "MyWaitrose", "https://www.waitrose.com/ecom/shop/search?&searchTerm=%s", 4.00, 40.0, "No public live API — reference guide & search link", 1.24),
    OCADO("ocado", "Ocado", null, "https://www.ocado.com/search?entry=%s", 4.99, 40.0, "No public live API — reference guide & search link", 1.12),
    MARKS_SPENCER("ms_food", "M&S Food", "Sparks", "https://www.ocado.com/search?entry=M%26S+%s", 4.99, 40.0, "Via Ocado search — no public live API", 1.28),
    COOP("coop", "Co-op", "Membership", "https://shop.coop.co.uk/search?q=%s", 2.99, 15.0, "No public live API — reference guide & search link", 1.10);

    companion object {
        fun fromId(id: String): UkSupermarket = entries.firstOrNull { it.id == id } ?: TESCO
    }
}

enum class UkAllergen(val displayName: String) {
    CELERY("Celery"),
    GLUTEN("Gluten (Cereals)"),
    CRUSTACEANS("Crustaceans"),
    EGGS("Eggs"),
    FISH("Fish"),
    LUPIN("Lupin"),
    MILK("Milk"),
    MOLLUSCS("Molluscs"),
    MUSTARD("Mustard"),
    NUTS("Tree Nuts"),
    PEANUTS("Peanuts"),
    SESAME("Sesame"),
    SOYA("Soya"),
    SULPHITES("Sulphites");

    companion object {
        fun fromNameSafe(raw: String): UkAllergen? {
            val clean = raw.trim().lowercase()
            return entries.firstOrNull {
                it.name.lowercase() == clean ||
                    it.displayName.lowercase() == clean ||
                    clean.contains(it.name.lowercase())
            }
        }
    }
}

enum class ShoppingStrategy(val displayName: String, val description: String) {
    SINGLE_STORE("One Supermarket", "Everything from your primary store"),
    CHEAPEST_OVERALL("Cheapest Basket", "Lowest total estimated basket across stores"),
    CHEAPEST_PER_ITEM("Lowest Per Product", "Best estimated price per item across stores"),
    MAX_TWO_STORES("Max Two Visits", "Split across at most two supermarkets"),
    PREFERRED_WITH_SWAPS("Preferred + Savings", "Primary store with cheaper switches highlighted"),
    ONLINE_DELIVERY("Online Delivery", "Optimised for delivery fees & minimum order"),
    IN_STORE("In-Store Trip", "Includes Aldi & Lidl in-store value estimates")
}

enum class PlanningMode(val displayName: String, val subtitle: String) {
    BALANCED("Healthy & Balanced", "Varied nutrition & seasonal produce"),
    CHEAPEST("Cheapest Possible", "Budget-first & smart ingredient overlap"),
    HIGH_PROTEIN("High Protein", "30g+ protein per main meal"),
    QUICK("Quick & Easy", "Ready in 25 minutes or less"),
    MAX_VARIETY("Maximum Variety", "Diverse global cuisines each day"),
    MINIMAL_WASTE("Minimal Food Waste", "Prioritises expiring fridge items & shared packs"),
    FAMILY_FRIENDLY("Family Friendly", "Approachable crowd-pleasers for all ages"),
    COMFORT("Comfort Food", "Warm, hearty home-cooked favourites"),
    WEIGHT_MGMT("Weight Management", "Calorie-conscious filling meals"),
    BATCH_COOK("Batch Cooking", "Cook once, eat twice with leftovers"),
    SURPRISE("Surprise Me", "Curated mix tailored to your kitchen")
}

enum class MealSlot(val displayName: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack"),
    DESSERT("Dessert")
}

enum class StorageLocation(val displayName: String) {
    FRIDGE("Fridge"),
    FREEZER("Freezer"),
    CUPBOARDS("Cupboards"),
    HERBS_SPICES("Herbs & Spices"),
    OILS_CONDIMENTS("Oils & Condiments"),
    OTHER("Other Storage")
}

enum class ExpiryType(val displayName: String) {
    USE_BY("Use By"),
    BEST_BEFORE("Best Before")
}

enum class ShopDepartment(val displayName: String, val order: Int) {
    PRODUCE("Fruit & Vegetables", 1),
    MEAT_FISH("Meat & Fish", 2),
    DAIRY_EGGS("Dairy & Eggs", 3),
    BAKERY("Bakery", 4),
    FROZEN("Frozen", 5),
    CUPBOARD("Cupboard Ingredients", 6),
    HERBS_SPICES("Herbs & Spices", 7),
    DRINKS("Drinks", 8),
    HOUSEHOLD("Household Essentials", 9)
}

enum class PriceSourceStatus(val label: String) {
    REFERENCE_ESTIMATE("Est. UK price"),
    USER_ENTERED("Your price"),
    RECEIPT_VERIFIED("From receipt"),
    LIVE_UNAVAILABLE("Price unavailable")
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class CookingExperience(val displayName: String) {
    BEGINNER("Beginner"),
    CONFIDENT("Confident"),
    ENTHUSIAST("Keen Cook")
}

enum class BrandPreference(val displayName: String) {
    OWN_BRAND("Supermarket own-brand"),
    MIXED("Best value mix"),
    BRANDED("Prefer brands")
}

enum class PortionSize(val displayName: String, val multiplier: Double) {
    LIGHT("Light", 0.8),
    STANDARD("Standard", 1.0),
    HEARTY("Hearty", 1.25)
}
