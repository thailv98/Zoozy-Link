package com.zoozy.link.feature.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.audio.Sfx
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.core.designsystem.AnimalTile
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Chip
import com.zoozy.link.core.designsystem.CurrencyPill
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ThemeBackground
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.data.CollectionRepository
import com.zoozy.link.data.CollectionState
import com.zoozy.link.data.PackState
import com.zoozy.link.data.ThemeState
import com.zoozy.link.data.UnlockResult
import com.zoozy.link.data.WalletRepository
import com.zoozy.link.game.engine.economy.UnlockRule
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CollectionViewModel(
    private val collection: CollectionRepository,
    wallet: WalletRepository,
    private val sound: SoundEffects,
) : ViewModel() {
    val state: StateFlow<CollectionState?> = collection.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val wallet: StateFlow<Wallet> = wallet.wallet.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Wallet.STARTING)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun selectPack(id: String) = viewModelScope.launch {
        if (collection.selectPack(id)) sound.play(Sfx.SELECT)
    }

    fun selectTheme(id: String) = viewModelScope.launch {
        if (collection.selectTheme(id)) sound.play(Sfx.SELECT)
    }

    fun unlock(id: String) = viewModelScope.launch {
        _message.value = when (collection.unlockWithCoins(id)) {
            UnlockResult.Unlocked -> {
                sound.play(Sfx.UNLOCK)
                "Unlocked! Tap Use to equip it."
            }
            UnlockResult.AlreadyOwned -> "You already own this."
            UnlockResult.NotEnoughCoins -> "Not enough coins yet."
            UnlockResult.NotPurchasable -> "This item can't be bought with coins."
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}

@Composable
fun CollectionScreen(onBack: () -> Unit, onShop: () -> Unit, onPremium: () -> Unit) {
    val vm = appViewModel { c -> CollectionViewModel(c.collection, c.wallet, SoundEffects { c.audio.play(it) }) }
    val state by vm.state.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(message) {
        if (message != null) {
            delay(2_200)
            vm.clearMessage()
        }
    }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Collection", onBack) {
                CurrencyPill(ZoozyIcons.Coin, formatNumber(wallet.coins.toLong()), ZoozyColors.Coin, contentDescription = "${wallet.coins} coins", onClick = onShop)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TabButton("Animals", ZoozyIcons.Paw, tab == 0, Modifier.weight(1f)) { tab = 0 }
                TabButton("Themes", ZoozyIcons.Palette, tab == 1, Modifier.weight(1f)) { tab = 1 }
            }
            message?.let {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { Chip(it, ZoozyColors.Ink) }
            }
            val s = state ?: return@Column
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 560.dp)) {
                    if (tab == 0) {
                        val unlockedAnimals = s.packs.filter { it.unlocked }.sumOf { it.pack.animals.size }
                        val total = s.packs.sumOf { it.pack.animals.size }
                        Text(
                            "$unlockedAnimals of $total animals discovered. Your chosen pack's animals appear first on every board.",
                            fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft,
                        )
                        Spacer(Modifier.height(12.dp))
                        for (pack in s.packs) {
                            PackCard(pack, wallet.coins, onSelect = { vm.selectPack(pack.pack.id) }, onUnlock = { vm.unlock(pack.pack.id) }, onPremium = onPremium, onShop = onShop)
                            Spacer(Modifier.height(12.dp))
                        }
                    } else {
                        Text("Board themes change the background and colors while you play.", fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft)
                        Spacer(Modifier.height(12.dp))
                        for (row in s.themes.chunked(2)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                for (theme in row) {
                                    ThemeCard(theme, wallet.coins, Modifier.weight(1f), onSelect = { vm.selectTheme(theme.theme.id) }, onUnlock = { vm.unlock(theme.theme.id) }, onPremium = onPremium, onShop = onShop)
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    ZoozyButton(
        text, onClick, modifier.semantics { this.selected = selected },
        colors = if (selected) ButtonColors.Primary else ButtonColors.Light, icon = icon, height = 48.dp, textSizeSp = 16,
    )
}

private fun lockText(rule: UnlockRule): String = when (rule) {
    UnlockRule.Free -> "Free"
    is UnlockRule.ReachLevel -> "Clear level ${rule.level}"
    is UnlockRule.Coins -> "${rule.price} coins"
    UnlockRule.ThemeBundle -> "Theme Bundle"
    UnlockRule.Premium -> "Premium"
}

@Composable
private fun UnlockAction(
    unlocked: Boolean,
    selected: Boolean,
    rule: UnlockRule,
    coins: Long,
    onSelect: () -> Unit,
    onUnlock: () -> Unit,
    onPremium: () -> Unit,
    onShop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        selected -> Chip("In use", ZoozyColors.Success, modifier)
        unlocked -> ZoozyButton("Use", onSelect, modifier, colors = ButtonColors.Mint, height = 42.dp, textSizeSp = 15)
        rule is UnlockRule.Coins -> ZoozyButton(
            rule.price.toString(), onUnlock, modifier.semantics { contentDescription = "Unlock for ${rule.price} coins" },
            colors = ButtonColors.Gold, icon = ZoozyIcons.Coin, enabled = coins >= rule.price, height = 42.dp, textSizeSp = 15,
        )
        rule == UnlockRule.Premium -> ZoozyButton("Premium", onPremium, modifier, colors = ButtonColors.Lavender, icon = ZoozyIcons.Crown, height = 42.dp, textSizeSp = 15)
        rule == UnlockRule.ThemeBundle -> ZoozyButton("Bundle", onShop, modifier, colors = ButtonColors.Sky, icon = ZoozyIcons.Bag, height = 42.dp, textSizeSp = 15)
        else -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Icon(ZoozyIcons.Lock, contentDescription = null, tint = ZoozyColors.Locked, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(lockText(rule), fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZoozyColors.InkSoft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackCard(pack: PackState, coins: Long, onSelect: () -> Unit, onUnlock: () -> Unit, onPremium: () -> Unit, onShop: () -> Unit) {
    ZoozyPanel(
        Modifier.fillMaxWidth().then(if (pack.selected) Modifier.border(3.dp, ZoozyColors.Mint, RoundedCornerShape(28.dp)) else Modifier),
        padding = PaddingValues(16.dp),
        elevation = 6.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pack.pack.name, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = ZoozyColors.Ink)
                Text(pack.pack.description, fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.InkSoft)
            }
            Spacer(Modifier.width(8.dp))
            UnlockAction(pack.unlocked, pack.selected, pack.pack.unlock, coins, onSelect, onUnlock, onPremium, onShop)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (animal in pack.pack.animals) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp).alpha(if (pack.unlocked) 1f else 0.45f)) {
                    AnimalTile(animal.id, 48.dp, contentDescription = if (pack.unlocked) animal.name else "${animal.name}, locked")
                    Text(animal.name.substringBefore(" the "), fontFamily = Fredoka, fontSize = 11.sp, color = ZoozyColors.InkSoft, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(theme: ThemeState, coins: Long, modifier: Modifier, onSelect: () -> Unit, onUnlock: () -> Unit, onPremium: () -> Unit, onShop: () -> Unit) {
    ZoozyPanel(
        modifier.then(if (theme.selected) Modifier.border(3.dp, ZoozyColors.Mint, RoundedCornerShape(24.dp)) else Modifier),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(10.dp),
        elevation = 6.dp,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.9f)
                .clip(RoundedCornerShape(18.dp))
                .clickable(enabled = theme.unlocked && !theme.selected, role = Role.Button, onClick = onSelect)
                .semantics { contentDescription = "${theme.theme.name} theme" + if (theme.unlocked) "" else ", locked" },
        ) {
            ThemeBackground(theme.theme.id, Modifier.fillMaxSize())
            if (!theme.unlocked) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Icon(ZoozyIcons.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(theme.theme.name, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZoozyColors.Ink, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        UnlockAction(theme.unlocked, theme.selected, theme.theme.unlock, coins, onSelect, onUnlock, onPremium, onShop, Modifier.fillMaxWidth())
    }
}
