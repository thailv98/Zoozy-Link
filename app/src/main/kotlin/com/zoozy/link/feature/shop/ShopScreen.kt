package com.zoozy.link.feature.shop

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.core.billing.BillingConnectionState
import com.zoozy.link.core.billing.BillingProducts
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Chip
import com.zoozy.link.core.designsystem.CurrencyPill
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.ui.SectionTitle
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.delay

@Composable
internal fun shopViewModel(): ShopViewModel = appViewModel { c ->
    ShopViewModel(c.store, c.wallet, c.entitlementRepository, sound = SoundEffects { c.audio.play(it) })
}

private data class PackInfo(val id: String, val title: String, val subtitle: String, val icon: ImageVector, val color: Color, val badge: String? = null)

private val coinPacks = listOf(
    PackInfo(BillingProducts.COIN_500, "500 Coins", "A handy pouch", ZoozyIcons.Coin, ZoozyColors.Coin),
    PackInfo(BillingProducts.COIN_1500, "1,500 Coins", "A heavy sack", ZoozyIcons.Coin, ZoozyColors.Tangerine, "Popular"),
    PackInfo(BillingProducts.COIN_5000, "5,000 Coins", "A treasure chest", ZoozyIcons.Coin, ZoozyColors.Bubblegum, "Best value"),
    PackInfo(BillingProducts.HINT_BUNDLE, "Helper Bundle", "15 hints and 10 shuffles", ZoozyIcons.Hint, ZoozyColors.Lavender),
)

@Composable
fun ShopScreen(onBack: () -> Unit, onPremium: () -> Unit) {
    val vm = shopViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    LaunchedEffect(message) {
        if (message != null) {
            delay(2_000)
            vm.clearMessage()
        }
    }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Shop", onBack) {
                CurrencyPill(ZoozyIcons.Coin, formatNumber(state.wallet.coins.toLong()), ZoozyColors.Coin, contentDescription = "${state.wallet.coins} coins")
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 560.dp)) {
                    StoreStatus(state)

                    if (!state.entitlements.premium) {
                        PremiumCard(onPremium)
                        Spacer(Modifier.height(18.dp))
                    }

                    SectionTitle("Coins & Helpers", Modifier.padding(start = 6.dp, bottom = 8.dp))
                    for (pack in coinPacks) {
                        PlayProductRow(pack, state, onBuy = { vm.buy(activity, pack.id) })
                        Spacer(Modifier.height(10.dp))
                    }

                    Spacer(Modifier.height(8.dp))
                    SectionTitle("Bundles", Modifier.padding(start = 6.dp, bottom = 8.dp))
                    PlayProductRow(
                        PackInfo(BillingProducts.THEME_BUNDLE, "Theme Bundle", "Autumn, Snow and Lagoon boards", ZoozyIcons.Palette, ZoozyColors.Sky),
                        state,
                        onBuy = { vm.buy(activity, BillingProducts.THEME_BUNDLE) },
                    )
                    Spacer(Modifier.height(18.dp))

                    SectionTitle("Spend Coins", Modifier.padding(start = 6.dp, bottom = 8.dp))
                    CoinItemRow(
                        "${Economy.HINT_PACK_SIZE} Hints", "You have ${state.wallet.hints}", ZoozyIcons.Hint, ZoozyColors.Lavender,
                        Economy.HINT_PACK_PRICE, state.wallet.coins >= Economy.HINT_PACK_PRICE, vm::buyHintsWithCoins,
                    )
                    Spacer(Modifier.height(10.dp))
                    CoinItemRow(
                        "${Economy.SHUFFLE_PACK_SIZE} Shuffles", "You have ${state.wallet.shuffles}", ZoozyIcons.Shuffle, ZoozyColors.Mint,
                        Economy.SHUFFLE_PACK_PRICE, state.wallet.coins >= Economy.SHUFFLE_PACK_PRICE, vm::buyShufflesWithCoins,
                    )
                    Spacer(Modifier.height(18.dp))
                    ZoozyButton(
                        "Restore Purchases", vm::restore, Modifier.fillMaxWidth(),
                        colors = ButtonColors.Light, icon = ZoozyIcons.Refresh, height = 50.dp, textSizeSp = 16, enabled = state.purchasesEnabled,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Coins can always be earned for free by playing. Prices are shown by Google Play in your local currency. " +
                            "Items are delivered once Google Play confirms the payment.",
                        fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    message?.let {
                        Spacer(Modifier.height(10.dp))
                        Chip(it, ZoozyColors.Ink, Modifier.align(Alignment.CenterHorizontally))
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
internal fun StoreStatus(state: ShopUiState) {
    val text = when {
        !state.purchasesEnabled -> "In-app purchases are not available in this build. Everything in the game can still be earned by playing."
        state.connection is BillingConnectionState.Unavailable -> "Google Play Billing is unavailable: ${(state.connection as BillingConnectionState.Unavailable).message}"
        state.connection == BillingConnectionState.Connecting -> "Connecting to Google Play…"
        state.connection == BillingConnectionState.Connected && state.products.isEmpty() -> "Products could not be loaded from Google Play yet."
        else -> null
    } ?: return
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(16.dp)).background(ZoozyColors.Sky.copy(alpha = 0.16f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ZoozyIcons.Info, contentDescription = null, tint = ZoozyColors.SkyDark, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.Ink)
    }
}

@Composable
private fun PremiumCard(onPremium: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(ZoozyColors.Lavender, ZoozyColors.Bubblegum)))
            .clickable(role = Role.Button, onClick = onPremium)
            .padding(18.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Zoozy Premium. See benefits." },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Icon(ZoozyIcons.Crown, contentDescription = null, tint = ZoozyColors.Sunflower, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Zoozy Premium", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
            Text("Mythic animals, exclusive themes, bigger daily gifts", fontFamily = Fredoka, fontSize = 14.sp, color = Color.White.copy(alpha = 0.92f))
        }
        Icon(ZoozyIcons.Forward, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun PlayProductRow(info: PackInfo, state: ShopUiState, onBuy: () -> Unit) {
    val product = state.products[info.id]
    val owned = state.owned(info.id)
    val pending = info.id in state.pending
    ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp), elevation = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(info.color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(info.icon, contentDescription = null, tint = info.color, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(info.title, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZoozyColors.Ink)
                    if (info.badge != null) Chip(info.badge, ZoozyColors.Bubblegum)
                }
                Text(info.subtitle, fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
            }
            Spacer(Modifier.width(8.dp))
            when {
                owned -> Chip("Owned", ZoozyColors.Success)
                pending -> Chip("Pending", ZoozyColors.SunflowerDark)
                else -> ZoozyButton(
                    text = product?.formattedPrice ?: "—",
                    onClick = onBuy,
                    modifier = Modifier.widthIn(min = 96.dp).semantics { contentDescription = "Buy ${info.title}${product?.let { " for ${it.formattedPrice}" } ?: ", unavailable"}" },
                    colors = ButtonColors.Mint,
                    enabled = state.purchasesEnabled && product != null,
                    height = 46.dp,
                    textSizeSp = 15,
                )
            }
        }
    }
}

@Composable
private fun CoinItemRow(title: String, subtitle: String, icon: ImageVector, color: Color, price: Int, affordable: Boolean, onBuy: () -> Unit) {
    ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp), elevation = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZoozyColors.Ink)
                Text(subtitle, fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
            }
            ZoozyButton(
                text = price.toString(), onClick = onBuy,
                modifier = Modifier.widthIn(min = 96.dp).semantics { contentDescription = "Buy $title for $price coins" },
                colors = ButtonColors.Gold, icon = ZoozyIcons.Coin, enabled = affordable, height = 46.dp, textSizeSp = 15,
            )
        }
    }
}
