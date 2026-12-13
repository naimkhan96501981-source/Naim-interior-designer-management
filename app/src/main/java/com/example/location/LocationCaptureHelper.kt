package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val provider: String
)

object LocationCaptureHelper {

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): Result<CapturedLocation> {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val tokenSource = CancellationTokenSource()

        val current: Location? = suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { tokenSource.cancel() }
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

        if (current != null) {
            return Result.success(
                CapturedLocation(
                    latitude = current.latitude,
                    longitude = current.longitude,
                    accuracyMeters = current.accuracy,
                    provider = current.provider ?: "FusedGPS"
                )
            )
        }

        val lastKnown: Location? = suspendCancellableCoroutine { cont ->
            client.lastLocation
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }

        return if (lastKnown != null) {
            Result.success(
                CapturedLocation(
                    latitude = lastKnown.latitude,
                    longitude = lastKnown.longitude,
                    accuracyMeters = lastKnown.accuracy,
                    provider = lastKnown.provider ?: "LastKnown"
                )
            )
        } else {
            Result.failure(IllegalStateException("Unable to acquire GPS fix. Ensure Location Services are enabled."))
        }
    }
}
