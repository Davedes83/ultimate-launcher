package app.ultimatelauncher.online

import android.content.Context
import androidx.annotation.WorkerThread
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The server answered with something else than what was asked for. */
class HttpException(val code: Int) : IOException("Answer $code")

/** The only way of the launcher to the internet. Nothing is sent but the address itself, and a key if the user has one. */
object Http {

    private const val TIMEOUT_MS = 6_000
    private const val MAX_LENGTH = 512 * 1024

    /** Throws if the user turned the internet access off. */
    @WorkerThread
    @Throws(IOException::class)
    fun get(context: Context, address: String, headers: Map<String, String> = emptyMap()): String {
        if (!Online.isOn(context)) throw IOException("Internet access is turned off")
        if (!address.startsWith("https://")) throw IOException("Only https is allowed")
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            headers.forEach(connection::setRequestProperty)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw HttpException(connection.responseCode)
            return connection.inputStream.bufferedReader().use { reader ->
                val text = StringBuilder()
                val buffer = CharArray(8 * 1024)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    text.append(buffer, 0, count)
                    if (text.length > MAX_LENGTH) throw IOException("The answer is too long")
                }
                text.toString()
            }
        } finally {
            connection.disconnect()
        }
    }

    fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
}
