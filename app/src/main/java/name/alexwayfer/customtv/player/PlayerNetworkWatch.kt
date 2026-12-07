package name.alexwayfer.customtv.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import name.alexwayfer.customtv.diagnostics.AppLog

private val BASE_PHYSICAL_TRANSPORTS = intArrayOf(
    NetworkCapabilities.TRANSPORT_CELLULAR,
    NetworkCapabilities.TRANSPORT_WIFI,
    NetworkCapabilities.TRANSPORT_BLUETOOTH,
    NetworkCapabilities.TRANSPORT_ETHERNET,
    NetworkCapabilities.TRANSPORT_WIFI_AWARE,
    NetworkCapabilities.TRANSPORT_LOWPAN,
)

/** Tracks the default network's availability and gives live playback time to recover when it changes. */
internal class PlayerNetworkWatch(
    appContext: Context,
    private val handler: Handler,
    private val isLive: () -> Boolean,
    private val onNetworkChanged: () -> Unit,
    private val onNetworkAvailabilityChanged: (Boolean) -> Unit,
) {
    private val connectivity = appContext.getSystemService(ConnectivityManager::class.java)
    private var defaultCallback: ConnectivityManager.NetworkCallback? = null
    private var underlyingCallback: ConnectivityManager.NetworkCallback? = null

    fun register() {
        release()
        val tracksUnderlying = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val active = connectivity.activeNetwork
        val initial = active?.let { network ->
            connectivity.getNetworkCapabilities(network)?.toDefaultNetworkState(network.networkHandle)
        }
        val tracker = DefaultNetworkTracker(initialState = initial, tracksUnderlyingNetwork = tracksUnderlying)
        onNetworkAvailabilityChanged(tracker.available)
        val defaultNetworkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                if (defaultCallback !== this) return
                update(tracker) { tracker.report(capabilities.toDefaultNetworkState(network.networkHandle)) }
            }

            override fun onLost(network: Network) {
                if (defaultCallback === this && tracker.lost(network.networkHandle)) {
                    onNetworkAvailabilityChanged(false)
                }
            }
        }
        connectivity.registerDefaultNetworkCallback(defaultNetworkCallback, handler)
        defaultCallback = defaultNetworkCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val physicalCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    if (underlyingCallback !== this) return
                    update(tracker) { tracker.reportUnderlying(network.networkHandle) }
                }

                override fun onLost(network: Network) {
                    if (underlyingCallback === this && tracker.lostUnderlying(network.networkHandle)) {
                        onNetworkAvailabilityChanged(false)
                    }
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            connectivity.registerBestMatchingNetworkCallback(request, physicalCallback, handler)
            underlyingCallback = physicalCallback
        }
    }

    fun release() {
        defaultCallback?.let {
            defaultCallback = null
            connectivity.unregisterNetworkCallback(it)
        }
        underlyingCallback?.let {
            underlyingCallback = null
            connectivity.unregisterNetworkCallback(it)
        }
    }

    private inline fun update(tracker: DefaultNetworkTracker, change: () -> Boolean) {
        val wasAvailable = tracker.available
        if (change()) switched()
        if (tracker.available != wasAvailable) onNetworkAvailabilityChanged(tracker.available)
    }

    private fun switched() {
        if (!networkSwitchWatchesPlayer(isLive(), StreamPlayback.userPaused)) return
        AppLog.i(PLAYER_LOG_TAG, "Network switched, waiting for playback to recover")
        onNetworkChanged()
    }
}

private fun NetworkCapabilities.toDefaultNetworkState(network: Long) = DefaultNetworkState(
    network = network,
    validated = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
    vpn = hasTransport(NetworkCapabilities.TRANSPORT_VPN),
    physicalTransports = physicalTransportMask(),
)

private fun NetworkCapabilities.physicalTransportMask(): Int {
    var mask = 0
    for (transport in BASE_PHYSICAL_TRANSPORTS) {
        if (hasTransport(transport)) mask = mask or (1 shl transport)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hasTransport(NetworkCapabilities.TRANSPORT_USB)) {
        mask = mask or (1 shl NetworkCapabilities.TRANSPORT_USB)
    }
    if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
        hasTransport(NetworkCapabilities.TRANSPORT_SATELLITE)
    ) {
        mask = mask or (1 shl NetworkCapabilities.TRANSPORT_SATELLITE)
    }
    return mask
}
