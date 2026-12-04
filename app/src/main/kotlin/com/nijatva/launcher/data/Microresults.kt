package com.nijatva.launcher.data

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The two things a launcher can answer without leaving the device: arithmetic, and a
 * handful of unit conversions.
 *
 * Everything here is pure Kotlin — no Android, no network, no eval — so the answer is the
 * same on every phone and the whole thing is covered by unit tests.
 */
object Microresults {

    /** A unit: which family it belongs to, and its size in that family's base unit. */
    private data class UnitDef(val family: String, val factor: Double)

    /**
     * Units that differ only by a factor, grouped by family so a length never converts into
     * a mass. Temperature is separate: it has offsets, not just a factor.
     */
    private val units: Map<String, UnitDef> = mapOf(
        // length, in metres
        "mm" to UnitDef("length", 0.001), "cm" to UnitDef("length", 0.01),
        "m" to UnitDef("length", 1.0), "km" to UnitDef("length", 1000.0),
        "in" to UnitDef("length", 0.0254), "ft" to UnitDef("length", 0.3048),
        "yd" to UnitDef("length", 0.9144), "mi" to UnitDef("length", 1609.344),
        // mass, in kilograms
        "mg" to UnitDef("mass", 0.000001), "g" to UnitDef("mass", 0.001),
        "kg" to UnitDef("mass", 1.0), "lb" to UnitDef("mass", 0.45359237),
        "oz" to UnitDef("mass", 0.028349523125),
        // volume, in litres
        "ml" to UnitDef("volume", 0.001), "l" to UnitDef("volume", 1.0),
        "gal" to UnitDef("volume", 3.785411784),
        // data, in bytes
        "kb" to UnitDef("data", 1024.0), "mb" to UnitDef("data", 1048576.0),
        "gb" to UnitDef("data", 1073741824.0), "tb" to UnitDef("data", 1099511627776.0),
        // time, in seconds
        "s" to UnitDef("time", 1.0), "min" to UnitDef("time", 60.0),
        "h" to UnitDef("time", 3600.0), "day" to UnitDef("time", 86400.0),
    )

    private val temperatures = setOf("c", "f", "k")

    /** Words people type for the units above. */
    private val aliases: Map<String, String> = mapOf(
        "metre" to "m", "meter" to "m", "metres" to "m", "meters" to "m",
        "kilometre" to "km", "kilometer" to "km", "kilometres" to "km", "kilometers" to "km",
        "centimetre" to "cm", "centimeter" to "cm", "millimetre" to "mm", "millimeter" to "mm",
        "inch" to "in", "inches" to "in", "foot" to "ft", "feet" to "ft",
        "yard" to "yd", "yards" to "yd", "mile" to "mi", "miles" to "mi",
        "gram" to "g", "grams" to "g", "kilogram" to "kg", "kilograms" to "kg",
        "pound" to "lb", "pounds" to "lb", "ounce" to "oz", "ounces" to "oz",
        "litre" to "l", "liter" to "l", "litres" to "l", "liters" to "l",
        "millilitre" to "ml", "milliliter" to "ml", "gallon" to "gal", "gallons" to "gal",
        "second" to "s", "seconds" to "s", "minute" to "min", "minutes" to "min",
        "hour" to "h", "hours" to "h", "day" to "day", "days" to "day",
        "celsius" to "c", "fahrenheit" to "f", "kelvin" to "k",
        "°c" to "c", "°f" to "f",
    )

    private val conversion = Regex(
        """^([-+]?\d+(?:\.\d+)?)\s*([a-z°]+)\s*(?:to|in|as)\s*([a-z°]+)$""",
    )

    private val arithmeticChars = Regex("""^[\d\s+\-*/().]+$""")

    /**
     * An answer for the query, or null when the query is not something this can answer.
     * A null means "not a microresult", not "error" — the caller just shows app results.
     */
    fun evaluate(raw: String): String? {
        val query = raw.trim().lowercase()
        if (query.isEmpty()) return null
        return convert(query) ?: arithmetic(query)
    }

    private fun convert(query: String): String? {
        val match = conversion.matchEntire(query) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = canonical(match.groupValues[2]) ?: return null
        val to = canonical(match.groupValues[3]) ?: return null
        if (from == to) return null

        val fromUnit = units[from]
        val toUnit = units[to]
        val result = when {
            from in temperatures && to in temperatures -> convertTemperature(value, from, to)
            fromUnit != null && toUnit != null && fromUnit.family == toUnit.family ->
                value * fromUnit.factor / toUnit.factor
            else -> return null
        }
        return "${format(value)} $from = ${format(result)} $to"
    }

    private fun canonical(word: String): String? {
        val cleaned = word.trim()
        return when {
            cleaned in units || cleaned in temperatures -> cleaned
            aliases.containsKey(cleaned) -> aliases.getValue(cleaned)
            else -> null
        }
    }

    private fun convertTemperature(value: Double, from: String, to: String): Double {
        val celsius = when (from) {
            "c" -> value
            "f" -> (value - 32.0) * 5.0 / 9.0
            else -> value - 273.15
        }
        return when (to) {
            "c" -> celsius
            "f" -> celsius * 9.0 / 5.0 + 32.0
            else -> celsius + 273.15
        }
    }

    private fun arithmetic(query: String): String? {
        if (!arithmeticChars.matches(query)) return null
        if (query.none { it.isDigit() }) return null
        if (query.none { it in "+-*/" }) return null
        return try {
            val parser = Parser(query)
            val result = parser.expression()
            parser.expectEnd()
            if (result.isNaN() || result.isInfinite()) null else format(result)
        } catch (bad: IllegalArgumentException) {
            null
        }
    }

    /** Trims trailing zeros so 4.0 prints as 4 and 3.14159 keeps its digits. */
    private fun format(value: Double): String {
        val rounded = (value * 1_000_000.0).roundToLong() / 1_000_000.0
        if (abs(rounded - rounded.roundToLong()) < 1e-9) return rounded.roundToLong().toString()
        return rounded.toString().trimEnd('0').trimEnd('.')
    }

    /** Recursive descent over + - * / and parentheses. No reflection, no scripting. */
    private class Parser(private val text: String) {
        private var index = 0

        fun expression(): Double {
            var value = term()
            while (true) {
                skipSpaces()
                when {
                    consume('+') -> value += term()
                    consume('-') -> value -= term()
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                skipSpaces()
                when {
                    consume('*') -> value *= factor()
                    consume('/') -> {
                        val divisor = factor()
                        if (divisor == 0.0) throw IllegalArgumentException("divide by zero")
                        value /= divisor
                    }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            skipSpaces()
            if (consume('-')) return -factor()
            if (consume('+')) return factor()
            if (consume('(')) {
                val value = expression()
                skipSpaces()
                if (!consume(')')) throw IllegalArgumentException("missing )")
                return value
            }
            val start = index
            while (index < text.length && (text[index].isDigit() || text[index] == '.')) index++
            if (start == index) throw IllegalArgumentException("expected a number")
            return text.substring(start, index).toDoubleOrNull()
                ?: throw IllegalArgumentException("bad number")
        }

        private fun consume(char: Char): Boolean {
            if (index < text.length && text[index] == char) {
                index++
                return true
            }
            return false
        }

        private fun skipSpaces() {
            while (index < text.length && text[index].isWhitespace()) index++
        }

        fun expectEnd() {
            skipSpaces()
            if (index != text.length) throw IllegalArgumentException("trailing input")
        }
    }
}
