package com.zoozy.link.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zoozy.link.BuildConfig
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.core.preferences.UserSettings
import com.zoozy.link.data.StoreRepository
import com.zoozy.link.ui.SectionTitle
import com.zoozy.link.ui.ZoozyCardDialog
import com.zoozy.link.ui.appViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable

class SettingsViewModel(private val store: SettingsStore, private val purchases: StoreRepository) : ViewModel() {
    val settings: StateFlow<UserSettings?> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val purchasesEnabled: Boolean get() = purchases.purchasesEnabled

    private fun edit(block: suspend SettingsStore.() -> Unit) {
        viewModelScope.launch { store.block() }
    }

    fun setSound(v: Boolean) = edit { setSoundEnabled(v) }
    fun setMusic(v: Boolean) = edit { setMusicEnabled(v) }
    fun setVibration(v: Boolean) = edit { setVibrationEnabled(v) }
    fun setReducedMotion(v: Boolean) = edit { setReducedMotion(v) }
    fun setPathHints(v: Boolean) = edit { setShowPathHints(v) }
    fun setSoundVolume(v: Float) = edit { setSoundVolume(v) }
    fun setMusicVolume(v: Float) = edit { setMusicVolume(v) }
    fun replayTutorial(then: () -> Unit) {
        viewModelScope.launch {
            store.resetTutorial()
            then()
        }
    }

    fun restorePurchases() {
        viewModelScope.launch { purchases.sync(userInitiated = true) }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onReplayTutorial: () -> Unit) {
    val vm = appViewModel { c -> SettingsViewModel(c.settings, c.store) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showPrivacy by rememberSaveable { mutableStateOf(false) }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Settings", onBack)
            val s = settings ?: return@Column
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 560.dp)) {
                    SectionTitle("Sound", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
                        ToggleRow(ZoozyIcons.Sound, ZoozyColors.Sky, "Sound effects", s.soundEnabled, vm::setSound)
                        if (s.soundEnabled) VolumeRow("Effects volume", s.soundVolume, vm::setSoundVolume)
                        ToggleRow(ZoozyIcons.Music, ZoozyColors.Bubblegum, "Music", s.musicEnabled, vm::setMusic)
                        if (s.musicEnabled) VolumeRow("Music volume", s.musicVolume, vm::setMusicVolume)
                        ToggleRow(ZoozyIcons.Vibration, ZoozyColors.Lavender, "Vibration", s.vibrationEnabled, vm::setVibration)
                    }
                    Spacer(Modifier.height(18.dp))
                    SectionTitle("Gameplay", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
                        ToggleRow(ZoozyIcons.Sparkle, ZoozyColors.Tangerine, "Show connection lines", s.showPathHints, vm::setPathHints)
                        ToggleRow(ZoozyIcons.Leaf, ZoozyColors.Mint, "Reduce motion", s.reducedMotion, vm::setReducedMotion)
                        Spacer(Modifier.height(6.dp))
                        ZoozyButton(
                            "Replay Tutorial", { vm.replayTutorial(onReplayTutorial) }, Modifier.fillMaxWidth(),
                            colors = ButtonColors.Mint, icon = ZoozyIcons.Info, height = 50.dp, textSizeSp = 16,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    SectionTitle("Purchases", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                        Text(
                            if (vm.purchasesEnabled) "Bought something on another device or reinstalled the game? Restore your purchases from Google Play."
                            else "In-app purchases are not available in this build.",
                            fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft,
                        )
                        Spacer(Modifier.height(10.dp))
                        ZoozyButton(
                            "Restore Purchases", vm::restorePurchases, Modifier.fillMaxWidth(),
                            colors = ButtonColors.Lavender, icon = ZoozyIcons.Refresh, height = 50.dp, textSizeSp = 16,
                            enabled = vm.purchasesEnabled,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    SectionTitle("About", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                        Text("Zoozy Link ${BuildConfig.VERSION_NAME}", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = ZoozyColors.Ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "No ads, ever. Plays fully offline. Your progress is stored only on this device.",
                            fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft,
                        )
                        Spacer(Modifier.height(10.dp))
                        ZoozyButton(
                            "Privacy", { showPrivacy = true }, Modifier.fillMaxWidth(),
                            colors = ButtonColors.Light, icon = ZoozyIcons.Info, height = 48.dp, textSizeSp = 16,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showPrivacy) {
        ZoozyCardDialog("Privacy", onDismiss = { showPrivacy = false }, accent = ZoozyColors.Sky) {
            Text(
                "Zoozy Link does not show ads, does not use analytics or tracking, and does not collect personal information.\n\n" +
                    "Your game progress, settings and coins are stored on this device only. Android may include them in your " +
                    "device backup if you have backups enabled.\n\n" +
                    "Purchases are handled by Google Play. The game receives a purchase confirmation from Google Play to deliver " +
                    "your items; it never sees your payment details.",
                fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.Ink,
            )
            Spacer(Modifier.height(14.dp))
            ZoozyButton("Close", { showPrivacy = false }, Modifier.fillMaxWidth(), colors = ButtonColors.Sky, height = 48.dp, textSizeSp = 16)
        }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, color: Color, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 17.sp, color = ZoozyColors.Ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ZoozyColors.Mint, uncheckedTrackColor = ZoozyColors.Line),
        )
    }
}

@Composable
private fun VolumeRow(label: String, value: Float, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Row(Modifier.fillMaxWidth().padding(start = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.InkSoft, modifier = Modifier.width(104.dp))
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            modifier = Modifier.weight(1f).semantics { contentDescription = "$label ${(local * 100).toInt()} percent" },
            colors = SliderDefaults.colors(thumbColor = ZoozyColors.Tangerine, activeTrackColor = ZoozyColors.Tangerine, inactiveTrackColor = ZoozyColors.Line),
        )
    }
}
