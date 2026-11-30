package name.alexwayfer.customtv.ui.watch.drops

import androidx.compose.runtime.Composable
import name.alexwayfer.customtv.ui.watch.WatchScene

@Composable
internal fun WatchDropsSession(scene: WatchScene, content: @Composable () -> Unit) = content()

@Composable
internal fun WatchDrops(scene: WatchScene, browserSheetHeightPx: () -> Int, content: @Composable () -> Unit) = content()

@Composable
internal fun WatchDropsMenuRow(openAfterMenu: (() -> Unit) -> Unit) = Unit
