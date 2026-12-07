package name.alexwayfer.customtv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CELLULAR = 1 shl 0
private const val WIFI = 1 shl 1

class DefaultNetworkTrackerTest {
    @Test
    fun theNetworkInUseAtStartIsNoSwitch() {
        assertFalse(DefaultNetworkTracker(initial = 1L).report(1L, validated = true))
    }

    @Test
    fun anotherValidatedNetworkIsASwitch() {
        assertTrue(DefaultNetworkTracker(initial = 1L).report(2L, validated = true))
    }

    @Test
    fun aNetworkNotValidatedYetIsNoSwitchUntilItIs() {
        val tracker = DefaultNetworkTracker(initial = 1L)
        assertFalse(tracker.report(2L, validated = false))
        assertTrue(tracker.report(2L, validated = true))
    }

    @Test
    fun theSameNetworkReportedAgainIsNoSwitch() {
        val tracker = DefaultNetworkTracker(initial = 1L)
        tracker.report(2L, validated = true)
        assertFalse(tracker.report(2L, validated = true))
    }

    @Test
    fun aNetworkAfterNoneAtStartIsASwitch() {
        assertTrue(DefaultNetworkTracker(initial = null).report(1L, validated = true))
    }

    @Test
    fun goingBackToTheFirstNetworkIsASwitch() {
        val tracker = DefaultNetworkTracker(initial = 1L)
        tracker.report(2L, validated = true)
        assertTrue(tracker.report(1L, validated = true))
    }

    @Test
    fun theSameNetworkCanReturnAfterLosingValidation() {
        val tracker = DefaultNetworkTracker(initial = 1L)

        assertFalse(tracker.report(1L, validated = false))
        assertFalse(tracker.available)
        assertTrue(tracker.report(1L, validated = true))
        assertTrue(tracker.available)
    }

    @Test
    fun theSameNetworkCanReturnAfterBeingLost() {
        val tracker = DefaultNetworkTracker(initial = 1L)

        assertTrue(tracker.lost(1L))
        assertFalse(tracker.available)
        assertTrue(tracker.report(1L, validated = true))
    }

    @Test
    fun aLateLossDoesNotClearTheNewDefault() {
        val tracker = DefaultNetworkTracker(initial = 1L)
        assertTrue(tracker.report(2L, validated = true))

        assertFalse(tracker.lost(1L))
        assertTrue(tracker.available)
    }

    @Test
    fun aSwitchWatchesALiveStreamForRecovery() {
        assertTrue(networkSwitchWatchesPlayer(live = true, userPaused = false))
    }

    @Test
    fun aSwitchLeavesARecordingAlone() {
        assertFalse(networkSwitchWatchesPlayer(live = false, userPaused = false))
    }

    @Test
    fun aSwitchLeavesAStreamTheViewerPausedAlone() {
        assertFalse(networkSwitchWatchesPlayer(live = true, userPaused = true))
    }

    @Test
    fun anInitialVpnDoesNotSwitchWhenItsUnderlyingNetworkFirstReports() {
        val initial = DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI)
        val tracker = DefaultNetworkTracker(initialState = initial, tracksUnderlyingNetwork = true)

        assertTrue(tracker.available)
        assertFalse(tracker.report(initial))
        assertFalse(tracker.reportUnderlying(1L))
        assertTrue(tracker.available)
    }

    @Test
    fun switchingUnderlyingNetworksUnderTheSameVpnIsASwitchOnce() {
        val tracker = DefaultNetworkTracker(
            initialState = DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI),
            tracksUnderlyingNetwork = true,
        )
        assertFalse(tracker.reportUnderlying(1L))

        assertTrue(tracker.reportUnderlying(2L))
        assertFalse(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = CELLULAR),
            ),
        )

        assertFalse(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI),
            ),
        )
        assertTrue(tracker.reportUnderlying(3L))
        assertTrue(tracker.reportUnderlying(4L))
    }

    @Test
    fun losingAndRestoringTheUnderlyingNetworkUnderAVpnTogglesAvailabilityAndSwitches() {
        val tracker = DefaultNetworkTracker(
            initialState = DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI),
            tracksUnderlyingNetwork = true,
        )
        assertFalse(tracker.reportUnderlying(1L))

        assertFalse(tracker.lostUnderlying(99L))
        assertTrue(tracker.available)

        assertTrue(tracker.lostUnderlying(1L))
        assertFalse(tracker.available)

        assertTrue(tracker.reportUnderlying(1L))
        assertTrue(tracker.available)
    }

    @Test
    fun aVpnWithNoPhysicalTransportIsUnavailableUntilOneReturns() {
        val tracker = DefaultNetworkTracker(
            initialState = DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = 0),
            tracksUnderlyingNetwork = true,
        )

        assertFalse(tracker.available)
        assertFalse(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI),
            ),
        )
        assertTrue(tracker.reportUnderlying(1L))
        assertTrue(tracker.available)

        assertFalse(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = 0),
            ),
        )
        assertFalse(tracker.available)
        assertFalse(tracker.lostUnderlying(1L))
    }

    @Test
    fun turningAVpnOnOrOffOverTheSamePhysicalNetworkIsASwitch() {
        val tracker = DefaultNetworkTracker(
            initialState = DefaultNetworkState(network = 1L, validated = true),
            tracksUnderlyingNetwork = true,
        )
        assertFalse(tracker.reportUnderlying(1L))

        assertTrue(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI),
            ),
        )
        assertTrue(tracker.report(DefaultNetworkState(network = 1L, validated = true)))

        assertFalse(tracker.reportUnderlying(2L))
        assertTrue(tracker.report(DefaultNetworkState(network = 2L, validated = true)))
    }

    @Test
    fun withoutUnderlyingTrackingAVpnFallsBackToTransportChanges() {
        val wifiVpn = DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = WIFI)
        val tracker = DefaultNetworkTracker(initialState = wifiVpn)

        assertFalse(tracker.report(wifiVpn))
        assertTrue(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = CELLULAR),
            ),
        )
        assertFalse(
            tracker.report(
                DefaultNetworkState(network = 10L, validated = true, vpn = true, physicalTransports = 0),
            ),
        )
        assertFalse(tracker.available)
        assertTrue(tracker.report(wifiVpn))
        assertTrue(tracker.available)
    }
}
