package com.example.domain

import kotlin.math.roundToInt

/**
 * Deterministic unit converter.
 * Strictly avoids weight-to-volume conversions without an explicit ingredient density.
 */
object UnitConverter {
    private enum class Dimension { MASS, VOLUME, COUNT, SPOON, UNKNOWN }

    private fun classify(rawUnit: String): Pair<Dimension, Double> {
        val u = rawUnit.trim().lowercase()
        return when (u) {
            "g", "gram", "grams" -> Dimension.MASS to 1.0
            "kg", "kilogram", "kilograms" -> Dimension.MASS to 1000.0
            "oz" -> Dimension.MASS to 28.3495
            "ml", "millilitre", "millilitres" -> Dimension.VOLUME to 1.0
            "l", "litre", "litres" -> Dimension.VOLUME to 1000.0
            "tsp", "teaspoon", "teaspoons" -> Dimension.SPOON to 5.0
            "tbsp", "tablespoon", "tablespoons" -> Dimension.SPOON to 15.0
            "each", "item", "items", "clove", "cloves", "piece", "pieces", "fillet", "fillets", "tin", "tins", "pack", "packs", "slice", "slices" -> Dimension.COUNT to 1.0
            else -> Dimension.UNKNOWN to 1.0
        }
    }

    fun normalizeUnit(raw: String): String = when (raw.trim().lowercase()) {
        "grams", "gram" -> "g"
        "kilograms", "kilogram" -> "kg"
        "millilitres", "millilitre" -> "ml"
        "litres", "litre" -> "l"
        "teaspoons", "teaspoon" -> "tsp"
        "tablespoons", "tablespoon" -> "tbsp"
        "slices" -> "slice"
        "items", "item" -> "each"
        else -> raw.trim().lowercase()
    }

    fun areCompatible(unitA: String, unitB: String): Boolean {
        val (dimA, _) = classify(unitA)
        val (dimB, _) = classify(unitB)
        if (dimA == Dimension.UNKNOWN || dimB == Dimension.UNKNOWN) {
            return normalizeUnit(unitA) == normalizeUnit(unitB)
        }
        // Only treat spoon<->volume safely for liquids? Keep explicit safety rule:
        // Do NOT convert mass <-> volume.
        return dimA == dimB || (dimA == Dimension.SPOON && dimB == Dimension.VOLUME) || (dimA == Dimension.VOLUME && dimB == Dimension.SPOON)
    }

    /**
     * Converts qty from [fromUnit] into [toUnit]. Returns null if incompatible (e.g. g -> ml).
     */
    fun convert(qty: Double, fromUnit: String, toUnit: String): Double? {
        if (normalizeUnit(fromUnit) == normalizeUnit(toUnit)) return qty
        val (dimFrom, factorFrom) = classify(fromUnit)
        val (dimTo, factorTo) = classify(toUnit)
        if (!areCompatible(fromUnit, toUnit)) return null
        if (dimFrom == Dimension.UNKNOWN || dimTo == Dimension.UNKNOWN) return null
        return (qty * factorFrom) / factorTo
    }

    fun formatQty(qty: Double, unit: String): String {
        val cleanUnit = normalizeUnit(unit)
        val display = when {
            cleanUnit == "g" && qty >= 1000.0 -> "${trimNumber(qty / 1000.0)}kg"
            cleanUnit == "ml" && qty >= 1000.0 -> "${trimNumber(qty / 1000.0)}l"
            cleanUnit == "each" -> trimNumber(qty)
            else -> "${trimNumber(qty)}$cleanUnit"
        }
        return display
    }

    private fun trimNumber(v: Double): String {
        val rounded = (v * 100.0).roundToInt() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(java.util.Locale.UK, "%.1f", rounded)
    }
}
