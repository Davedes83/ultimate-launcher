package app.ultimatelauncher.search.sources

import app.ultimatelauncher.search.Calculator
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowButton
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.commands.UnitConverter
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/** Calculates "12*4" and converts "10 km in miles". */
class AnswerSource : SearchSource {

    override fun isOn(settings: UltimateSettings) = settings.searchResultCalculator.value || settings.searchResultCommands.value

    override suspend fun find(request: SearchRequest): List<Section> {
        val answer = (if (request.settings.searchResultCommands.value) convert(request) else null)
            ?: (if (request.settings.searchResultCalculator.value) calculate(request) else null)
        return listOf(Section(Place.ANSWERS, listOfNotNull(answer)))
    }

    private fun convert(request: SearchRequest): RowResult? {
        val result = UnitConverter.convert(request.query, DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator) ?: return null
        return createAnswer(request, result.to, result.from)
    }

    private fun calculate(request: SearchRequest): RowResult? {
        val symbols = DecimalFormatSymbols.getInstance(Locale.getDefault())
        val result = Calculator(symbols.decimalSeparator).calculate(request.query) ?: return null
        return createAnswer(request, format(result, symbols), request.query, copied = formatPlain(result, symbols))
    }

    private fun format(number: BigDecimal, symbols: DecimalFormatSymbols): String {
        val size = number.abs()
        val isExtreme = number.signum() != 0 && (size >= LARGE || size < SMALL)
        if (isExtreme) return DecimalFormat("0.#########E0", symbols).format(number)
        return NumberFormat.getNumberInstance().apply { maximumFractionDigits = MAX_FRACTION_DIGITS }.format(number)
    }

    /** Other apps can't always read a number with separators in it. */
    private fun formatPlain(number: BigDecimal, symbols: DecimalFormatSymbols) = number.stripTrailingZeros().toPlainString().replace('.', symbols.decimalSeparator)

    companion object {
        private const val MAX_FRACTION_DIGITS = 10
        private val LARGE = BigDecimal("1e15")
        private val SMALL = BigDecimal("1e-6")

        /** A tap copies the [answer]. */
        fun createAnswer(request: SearchRequest, answer: String, question: String, copied: String = answer) = RowResult(
            key = "answer",
            title = answer,
            subtitle = question,
            icon = ResultIcon.Symbol(R.drawable.ic_calculator),
            action = ResultAction.Copy(copied),
            buttons = listOf(RowButton(ResultIcon.Symbol(R.drawable.ic_copy), request.getString(R.string.action_copy), ResultAction.Copy(copied))),
        )
    }
}
