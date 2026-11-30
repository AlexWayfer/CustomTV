package name.alexwayfer.customtv.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import name.alexwayfer.customtv.R

@Composable
internal fun AppearanceSettings(viewModel: SettingsViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val restored = animatedControlValue(settings) ?: return
    SettingsSection(stringResource(R.string.settings_section_appearance))
    SettingsToggle(
        label = stringResource(R.string.amoled_black_theme),
        hint = stringResource(R.string.amoled_black_theme_hint),
        checked = restored.amoledBlack,
        onCheckedChange = viewModel.appearance::setAmoledBlack,
    )
}
