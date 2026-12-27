package app.ultimatelauncher.online

import android.content.Context
import android.util.Log
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** Exchange rates of the European Central Bank, from frankfurter.dev. */
object ExchangeRates {

    class Result(val amount: Double, val date: String)

    private const val TAG = "ExchangeRates"
    private const val ADDRESS = "https://api.frankfurter.dev/v1/latest?base=EUR"
    private const val CACHE = "exchange_rates"

    /** The rates change once on each working day. */
    private const val MAX_AGE_MS = 3 * 60 * 60_000L

    /** Returns null if there's no rate for one of the currencies. */
    @Synchronized
    fun convert(context: Context, amount: Double, from: String, to: String): Result? {
        val answer = JSONObject(getRates(context))
        val rates = answer.getJSONObject("rates")

        // How many of the currency one euro is
        fun getRate(code: String) = if (code == "EUR") 1.0 else rates.optDouble(code, 0.0)
        val fromRate = getRate(from)
        val toRate = getRate(to)
        if (fromRate <= 0 || toRate <= 0) return null
        return Result(amount / fromRate * toRate, answer.getString("date"))
    }

    private fun getRates(context: Context): String {
        AnswerCache.get(context, CACHE, MAX_AGE_MS)?.let { return it }
        return try {
            val answer = Http.get(context, ADDRESS)
            // It throws if this isn't what it should be, for example the page of a hotel network
            JSONObject(answer).getJSONObject("rates")
            AnswerCache.put(context, CACHE, answer)
            answer
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't load the rates: ${e.message}")
            // Older rates are better than none, and the search shows their date
            AnswerCache.get(context, CACHE, Long.MAX_VALUE) ?: throw e
        } catch (e: JSONException) {
            Log.w(TAG, "Couldn't read the rates", e)
            AnswerCache.get(context, CACHE, Long.MAX_VALUE) ?: throw e
        }
    }
}
