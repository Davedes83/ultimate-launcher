package app.ultimatelauncher.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Works out texts such as "12*4", "2(3+4)^2", "sqrt 81", "20% of 50" and "200+15%". It doesn't use
 * Android, so it can be tested on a PC.
 */
class Calculator(private val decimalSeparator: Char = '.') {

    /** Returns null if [text] isn't a calculation. A number alone isn't one either. */
    fun calculate(text: String): BigDecimal? {
        if (text.length > MAX_LENGTH || NOT_A_CALCULATION.any { it.matches(text.trim()) }) return null
        return try {
            Reader(tokenize(text) ?: return null).read()
        } catch (_: ArithmeticException) {
            // Divided by 0, or too large
            null
        } catch (_: NumberFormatException) {
            // The root of a negative number
            null
        }
    }

    private sealed interface Token
    private data class Number(val value: BigDecimal) : Token
    private data class Symbol(val char: Char) : Token
    private data class Word(val text: String) : Token

    private fun tokenize(text: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        val input = text.trim().lowercase().removeSuffix("=")
        var i = 0
        while (i < input.length) {
            val char = input[i]
            when {
                char.isWhitespace() -> i++

                char.isDigit() || char in ".," && input.getOrNull(i + 1)?.isDigit() == true -> {
                    val number = NUMBER.matchAt(input, i)?.value ?: return null
                    tokens += Number(parse(number) ?: return null)
                    i += number.length
                }

                char.isLetter() || char == 'π' -> {
                    val word = input.substring(i).takeWhile { it.isLetter() }
                    // "3x4"
                    tokens += if (word == "x" || word.startsWith("x") && word.drop(1) in WORDS) Symbol('*') else Word(word)
                    i += if (tokens.last() is Symbol) 1 else word.length
                }

                else -> {
                    val symbol = SYMBOLS[char] ?: return null
                    if (symbol == '*' && input.getOrNull(i + 1) == '*') {
                        tokens += Symbol('^')
                        i++
                    } else {
                        tokens += Symbol(symbol)
                    }
                    i++
                }
            }
        }
        return tokens
    }

    /** "1,234.5" and "1.234,5" mean the same, but not in the same country. */
    private fun parse(number: String): BigDecimal? {
        val groups = if (decimalSeparator == ',') '.' else ','
        val isGrouped = Regex("""\d{1,3}(\$groups\d{3})+(\$decimalSeparator\d+)?""").matches(number)
        val plain = when {
            isGrouped -> number.replace(groups.toString(), "").replace(decimalSeparator, '.')
            number.count { it == '.' || it == ',' } <= 1 -> number.replace(',', '.')
            else -> return null
        }
        return plain.toBigDecimalOrNull()
    }

    /** Reads the tokens from left to right. The functions that call others come later in the order of calculation. */
    private class Reader(private val tokens: List<Token>) {
        private var position = 0
        private var depth = 0
        private var hasCalculated = false

        /** [isPercent] is only true for a number right before a percent sign. */
        private class Value(val number: BigDecimal, val isPercent: Boolean = false)

        fun read(): BigDecimal? {
            val value = readSum() ?: return null
            return if (position == tokens.size && hasCalculated) value.number.tidy() else null
        }

        private fun next(vararg symbols: Char): Char? {
            val symbol = (tokens.getOrNull(position) as? Symbol)?.char?.takeIf { it in symbols } ?: return null
            position++
            return symbol
        }

        private fun nextWord(vararg words: String): String? {
            val word = (tokens.getOrNull(position) as? Word)?.text?.takeIf { it in words } ?: return null
            position++
            return word
        }

        private fun readSum(): Value? {
            var left = readProduct() ?: return null
            while (true) {
                val symbol = next('+', '-') ?: return left
                val right = readProduct() ?: return null
                // 200 + 10% is 220
                val change = if (right.isPercent) left.number.multiply(right.number, PRECISION) else right.number
                left = Value(if (symbol == '+') left.number.add(change, PRECISION) else left.number.subtract(change, PRECISION))
                hasCalculated = true
            }
        }

        private fun readProduct(): Value? {
            var left = readSigned() ?: return null
            while (true) {
                val start = tokens.getOrNull(position) ?: return left
                val word = nextWord("of", "off", "mod", "times")
                val symbol = if (word == null) next('*', '/') else null
                // "2(3+4)" and "2 pi"
                val isImplied = word == null && symbol == null && (start == Symbol('(') || start == Symbol('√') || start is Word)
                if (word == null && symbol == null && !isImplied) return left
                val right = readSigned() ?: return null
                left = Value(
                    when {
                        // "15% off 80"
                        word == "off" -> right.number.multiply(BigDecimal.ONE.subtract(left.number), PRECISION)

                        word == "mod" -> left.number.remainder(right.number, PRECISION)

                        symbol == '/' -> left.number.divide(right.number, PRECISION)

                        else -> left.number.multiply(right.number, PRECISION)
                    },
                )
                hasCalculated = true
            }
        }

        private fun readSigned(): Value? {
            if (next('+') != null) return readSigned()
            if (next('-') != null) return readSigned()?.let { Value(it.number.negate(), it.isPercent) }
            return readPower()
        }

        private fun readPower(): Value? {
            val base = readSuffixed() ?: return null
            if (next('^') == null) return base
            val exponent = readSigned() ?: return null
            hasCalculated = true
            return Value(power(base.number, exponent.number))
        }

        private fun readSuffixed(): Value? {
            var value = readPart() ?: return null
            while (true) {
                value = when (next('%', '!', '°')) {
                    '%' -> Value(value.number.divide(HUNDRED, PRECISION), isPercent = true)
                    '!' -> Value(factorial(value.number)).also { hasCalculated = true }
                    '°' -> Value(Math.toRadians(value.number.toDouble()).toNumber())
                    else -> return value
                }
            }
        }

        private fun readPart(): Value? {
            if (++depth > MAX_DEPTH) return null
            val token = tokens.getOrNull(position++)
            val value = when {
                token is Number -> Value(token.value)

                token == Symbol('(') -> {
                    val inner = readSum()
                    // The last bracket may still be missing while the user types
                    if (position < tokens.size && next(')') == null) null else inner
                }

                token == Symbol('√') -> readPower()?.let { Value(Math.sqrt(it.number.toDouble()).toNumber()) }?.also { hasCalculated = true }

                token is Word && token.text in CONSTANTS -> Value(CONSTANTS.getValue(token.text)).also { hasCalculated = true }

                token is Word && token.text in FUNCTIONS -> readPower()?.let {
                    hasCalculated = true
                    Value(FUNCTIONS.getValue(token.text)(it.number.toDouble()).toNumber())
                }

                else -> null
            }
            depth--
            return value
        }

        private fun power(base: BigDecimal, exponent: BigDecimal): BigDecimal {
            val whole = exponent.stripTrailingZeros().takeIf { it.scale() <= 0 && it.abs() <= MAX_EXPONENT }?.toInt()
            return when {
                whole == null -> base.toDouble().pow(exponent.toDouble()).toNumber()
                whole < 0 -> BigDecimal.ONE.divide(base.pow(-whole, PRECISION), PRECISION)
                else -> base.pow(whole, PRECISION)
            }
        }

        private fun factorial(number: BigDecimal): BigDecimal {
            val whole = number.toBigIntegerExact().toInt()
            if (whole !in 0..MAX_FACTORIAL) throw ArithmeticException("Too large")
            return (2..whole).fold(BigDecimal.ONE) { product, factor -> product.multiply(BigDecimal(factor), PRECISION) }
        }

        /** Without what is only there because a computer can't write down 1/3. */
        private fun BigDecimal.tidy(): BigDecimal {
            val rounded = round(MathContext(SHOWN_DIGITS, RoundingMode.HALF_EVEN)).stripTrailingZeros()
            return if (rounded.signum() == 0) BigDecimal.ZERO else rounded
        }
    }

    private companion object {
        val PRECISION = MathContext(34, RoundingMode.HALF_EVEN)
        const val SHOWN_DIGITS = 14
        const val MAX_LENGTH = 200
        const val MAX_DEPTH = 50
        const val MAX_FACTORIAL = 170
        val MAX_EXPONENT = BigDecimal(999)
        val HUNDRED = BigDecimal(100)

        val NUMBER = Regex("""\d*(?:[.,]\d+)*(?:e[+-]?\d{1,3}(?![\d.,\p{L}]))?""")
        val SYMBOLS = "+-*/^()%!°√".associateWith { it } + mapOf('×' to '*', '·' to '*', '÷' to '/', '−' to '-', '–' to '-')
        val WORDS = listOf("sqrt", "pi")

        /** Dates and phone numbers. */
        val NOT_A_CALCULATION = listOf(Regex("""\d{4}-\d{1,2}-\d{1,2}"""), Regex("""\d{1,2}/\d{1,2}/\d{2,4}"""), Regex("""[+(]?0\d[\d ()-]*"""), Regex("""\+\d[\d ()-]*"""))
        val CONSTANTS = mapOf("pi" to BigDecimal("3.141592653589793238462643383279503"), "π" to BigDecimal("3.141592653589793238462643383279503"), "e" to BigDecimal("2.718281828459045235360287471352662"))
        val FUNCTIONS = mapOf<String, (Double) -> Double>(
            "sqrt" to Math::sqrt,
            "root" to Math::sqrt,
            "cbrt" to Math::cbrt,
            "sin" to Math::sin,
            "cos" to Math::cos,
            "tan" to Math::tan,
            "asin" to Math::asin,
            "acos" to Math::acos,
            "atan" to Math::atan,
            "log" to Math::log10,
            "ln" to { kotlin.math.ln(it) },
            "exp" to Math::exp,
            "abs" to { abs(it) },
            "round" to { Math.rint(it) },
        )

        /** Most of the digits of a [Double] are right, but not the last ones. */
        fun Double.toNumber() = BigDecimal(this).round(MathContext(15))
    }
}
