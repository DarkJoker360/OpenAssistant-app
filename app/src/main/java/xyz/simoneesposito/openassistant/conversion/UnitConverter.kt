/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.conversion

object UnitConverter {
    data class ConversionResult(val value: Double, val from: String, val to: String, val result: Double)

    private val conversions: Map<Pair<String, String>, Double> = buildMap {
        // Length
        put("km" to "miles", 0.621371); put("miles" to "km", 1.60934)
        put("m" to "feet", 3.28084); put("feet" to "m", 0.3048)
        put("m" to "yards", 1.09361); put("yards" to "m", 0.9144)
        put("cm" to "inches", 0.393701); put("inches" to "cm", 2.54)
        put("km" to "m", 1000.0); put("m" to "km", 0.001)
        put("miles" to "feet", 5280.0); put("feet" to "miles", 1.0/5280.0)
        put("feet" to "inches", 12.0); put("inches" to "feet", 1.0/12.0)
        // Weight
        put("kg" to "lbs", 2.20462); put("lbs" to "kg", 0.453592)
        put("kg" to "grams", 1000.0); put("grams" to "kg", 0.001)
        put("lbs" to "ounces", 16.0); put("ounces" to "lbs", 0.0625)
        put("kg" to "ounces", 35.274); put("ounces" to "kg", 0.0283495)
        // Volume
        put("liters" to "gallons", 0.264172); put("gallons" to "liters", 3.78541)
        put("liters" to "ml", 1000.0); put("ml" to "liters", 0.001)
        put("liters" to "cups", 4.22675); put("cups" to "liters", 0.236588)
        put("gallons" to "cups", 16.0); put("cups" to "gallons", 0.0625)
    }

    // Aliases to normalize unit names
    private val aliases = mapOf(
        "kilometer" to "km", "kilometers" to "km", "kilometre" to "km", "kilometres" to "km",
        "mile" to "miles", "mi" to "miles",
        "meter" to "m", "meters" to "m", "metre" to "m", "metres" to "m",
        "foot" to "feet", "ft" to "feet",
        "yard" to "yards", "yd" to "yards",
        "centimeter" to "cm", "centimeters" to "cm", "centimetre" to "cm",
        "inch" to "inches", "in" to "inches",
        "kilogram" to "kg", "kilograms" to "kg", "kilo" to "kg", "kilos" to "kg",
        "pound" to "lbs", "pounds" to "lbs", "lb" to "lbs",
        "gram" to "grams", "g" to "grams",
        "ounce" to "ounces", "oz" to "ounces",
        "liter" to "liters", "litre" to "liters", "litres" to "liters", "l" to "liters",
        "gallon" to "gallons", "gal" to "gallons",
        "milliliter" to "ml", "milliliters" to "ml", "millilitre" to "ml",
        "cup" to "cups"
    )

    fun normalize(unit: String): String = aliases[unit.lowercase()] ?: unit.lowercase()

    fun convert(value: Double, from: String, to: String): ConversionResult? {
        val fromNorm = normalize(from)
        val toNorm = normalize(to)

        // Temperature
        if (fromNorm in listOf("celsius", "c", "°c") && toNorm in listOf("fahrenheit", "f", "°f")) {
            return ConversionResult(value, fromNorm, toNorm, value * 9.0/5.0 + 32.0)
        }
        if (fromNorm in listOf("fahrenheit", "f", "°f") && toNorm in listOf("celsius", "c", "°c")) {
            return ConversionResult(value, fromNorm, toNorm, (value - 32.0) * 5.0/9.0)
        }

        val factor = conversions[fromNorm to toNorm] ?: return null
        return ConversionResult(value, fromNorm, toNorm, value * factor)
    }
}
