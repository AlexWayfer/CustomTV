package name.alexwayfer.customtv.player

/** What [PlayerNetworkWatch] reads from the app's default network and its capabilities. */
internal data class DefaultNetworkState(
    val network: Long,
    val validated: Boolean,
    val vpn: Boolean = false,
    val physicalTransports: Int = 0,
)

private sealed interface ActiveRoute {
    data class Direct(val network: Long) : ActiveRoute
    data class Vpn(val network: Long, val underlyingNetwork: Long) : ActiveRoute
    data class VpnTransports(val network: Long, val transports: Int) : ActiveRoute
}

/**
 * Follows the app's default network, a VPN and its underlying transport included, and tells when a usable route
 * appears or replaces the previous one.
 */
internal class DefaultNetworkTracker(
    initialState: DefaultNetworkState?,
    private val tracksUnderlyingNetwork: Boolean = false,
) {
    private var defaultState: DefaultNetworkState? = initialState?.takeIf { it.usable() }
    private var underlyingNetwork: Long? = defaultState?.takeIf { !it.vpn }?.network

    // When a VPN is already active at registration, the first underlying callback names that existing route.
    private var awaitingInitialUnderlying = tracksUnderlyingNetwork && defaultState?.vpn == true
    private var lastRoute: ActiveRoute? = currentRoute()

    constructor(initial: Long?) : this(
        initialState = initial?.let { DefaultNetworkState(network = it, validated = true) },
    )

    val available: Boolean
        get() = lastRoute != null

    /** Whether the default network just became usable or replaced another usable network. */
    fun report(network: Long, validated: Boolean): Boolean =
        report(DefaultNetworkState(network = network, validated = validated))

    /** Whether [state] makes a usable route appear or replace the previous one. */
    fun report(state: DefaultNetworkState): Boolean {
        val usable = state.takeIf { it.usable() }
        defaultState = usable
        if (usable != null && !usable.vpn) underlyingNetwork = usable.network
        if (usable?.vpn != true) awaitingInitialUnderlying = false
        return updateRoute()
    }

    /** A late loss of the old default does not take the new one offline. */
    fun lost(network: Long): Boolean {
        if (defaultState?.network != network) return false
        if (underlyingNetwork == network) underlyingNetwork = null
        defaultState = null
        awaitingInitialUnderlying = false
        val wasAvailable = available
        lastRoute = null
        return wasAvailable
    }

    /** Reports the best matching non-VPN network while [tracksUnderlyingNetwork] is on. */
    fun reportUnderlying(network: Long): Boolean {
        if (!tracksUnderlyingNetwork) return false
        underlyingNetwork = network
        return if (awaitingInitialUnderlying) {
            awaitingInitialUnderlying = false
            lastRoute = currentRoute()
            false
        } else {
            updateRoute()
        }
    }

    /** Clears the tracked non-VPN network when it was the active underlying one. */
    fun lostUnderlying(network: Long): Boolean {
        if (!tracksUnderlyingNetwork || underlyingNetwork != network) return false
        underlyingNetwork = null
        awaitingInitialUnderlying = false
        val wasAvailable = available
        lastRoute = currentRoute()
        return wasAvailable && !available
    }

    private fun updateRoute(): Boolean {
        val previous = lastRoute
        val next = currentRoute()
        lastRoute = next
        return next != null && next != previous
    }

    private fun currentRoute(): ActiveRoute? {
        val state = defaultState ?: return null
        return when {
            !state.vpn -> ActiveRoute.Direct(state.network)
            !tracksUnderlyingNetwork -> ActiveRoute.VpnTransports(state.network, state.physicalTransports)
            awaitingInitialUnderlying -> ActiveRoute.VpnTransports(state.network, state.physicalTransports)
            else -> underlyingNetwork?.let { ActiveRoute.Vpn(state.network, it) }
        }
    }
}

private fun DefaultNetworkState.usable(): Boolean = validated && (!vpn || physicalTransports != 0)

/** Whether a network switch starts watching recovery: a live stream the viewer has not paused. */
internal fun networkSwitchWatchesPlayer(live: Boolean, userPaused: Boolean): Boolean = live && !userPaused
