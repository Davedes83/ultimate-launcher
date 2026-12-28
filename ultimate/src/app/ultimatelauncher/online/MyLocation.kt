package app.ultimatelauncher.online

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.android.launcher3.R
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Finds out roughly where the phone is, for the weather. */
object MyLocation {

    private const val TAG = "MyLocation"

    /** The weather and the name of the place are the same nearby. */
    private const val NEARBY_METERS = 3_000f
    private val TIMEOUT = 10.seconds

    fun isAllowed(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Null if the location is turned off or can't be found. */
    suspend fun find(context: Context): Place? {
        if (!isAllowed(context)) return null
        val location = getLastLocation(context) ?: withTimeoutOrNull(TIMEOUT) { getCurrentLocation(context) } ?: return null
        return createPlace(context, location)
    }

    /** Returns the place where the phone is now, or [place] if it didn't move or can't be found. */
    suspend fun update(context: Context, place: Place): Place {
        if (!isAllowed(context)) return place
        val location = getLastLocation(context) ?: return place
        val distance = FloatArray(1)
        Location.distanceBetween(place.latitude, place.longitude, location.latitude, location.longitude, distance)
        return if (distance[0] < NEARBY_METERS) place else createPlace(context, location)
    }

    private fun getManager(context: Context) = context.getSystemService(LocationManager::class.java)

    private fun getProviders(context: Context): List<String> {
        val enabled = getManager(context)?.getProviders(true).orEmpty()
        // GPS needs the exact location, and takes long inside a building
        val preferred = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) add(LocationManager.GPS_PROVIDER)
        }
        return preferred.filter { it in enabled }
    }

    @SuppressLint("MissingPermission")
    private fun getLastLocation(context: Context): Location? = try {
        getProviders(context).mapNotNull { getManager(context)?.getLastKnownLocation(it) }.maxByOrNull { it.time }
    } catch (e: SecurityException) {
        Log.w(TAG, "No access to the location", e)
        null
    }

    @SuppressLint("MissingPermission")
    private suspend fun getCurrentLocation(context: Context): Location? {
        val manager = getManager(context) ?: return null
        val provider = getProviders(context).firstOrNull() ?: return null
        return suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) { if (continuation.isActive) continuation.resume(it) }
            } catch (e: SecurityException) {
                Log.w(TAG, "No access to the location", e)
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private suspend fun createPlace(context: Context, location: Location): Place {
        val address = runInterruptible(Dispatchers.IO) { getAddress(context, location) }
        val name = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        return Place(
            name = name ?: context.getString(R.string.weather_my_location),
            region = listOfNotNull(address?.adminArea, address?.countryName).filter { it != name }.distinct().joinToString(),
            latitude = location.latitude,
            longitude = location.longitude,
            isHere = true,
        )
    }

    private fun getAddress(context: Context, location: Location): Address? {
        if (!Geocoder.isPresent()) return null
        return try {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
        } catch (e: IOException) {
            Log.w(TAG, "No name for the location: ${e.message}")
            null
        }
    }
}
