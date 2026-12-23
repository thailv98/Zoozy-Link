package com.zoozy.link.feature.premium

import androidx.activity.compose.LocalActivity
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zoozy.link.core.billing.BillingProducts
import com.zoozy.link.core.designsystem.AnimalTile
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIconButton
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.feature.shop.StoreStatus
import com.zoozy.link.feature.shop.shopViewModel
import com.zoozy.link.game.engine.economy.ContentCatalog

@Composable
fun PremiumScreen(onBack: () -> Unit) {
    val vm = shopViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val product = state.products[BillingProducts.PREMIUM_UNLOCK]
    val owned = state.entitlements.premium
    val pending = BillingProducts.PREMIUM_UNLOCK in state.pending

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF6A58E0), Color(0xFFB57BFF), Color(0xFFFF9EC8)))),
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                ZoozyIconButton(ZoozyIcons.Back, contentDescription = "Back", onClick = onBack, size = 44.dp)
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(96.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                        Icon(ZoozyIcons.Crown, contentDescription = null, tint = ZoozyColors.Sunflower, modifier = Modifier.size(60.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Zoozy Premium", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Color.White)
                    Text(
                        "A one-time purchase. Yours forever, on every device signed in to your Google account.",
                        fontFamily = Fredoka, fontSize = 16.sp, color = Color.White.copy(alpha = 0.92f), textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    val mythic = ContentCatalog.pack("mythic")
                    if (mythic != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            mythic.animals.take(4).forEach { AnimalTile(it.id, 60.dp, contentDescription = it.name) }
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                    ZoozyPanel(Modifier.fillMaxWidth()) {
                        Perk(ZoozyIcons.Paw, ZoozyColors.Bubblegum, "Mythic Wonders pack", "Exclusive legendary animals for your boards and collection.")
                        Perk(ZoozyIcons.Palette, ZoozyColors.Lavender, "Every board theme", "Starry Galaxy and Aurora Dream, plus all bundle themes.")
                        Perk(ZoozyIcons.Gift, ZoozyColors.Tangerine, "Bigger daily gifts", "+100 coins and +1 hint on every daily reward.")
                        Perk(ZoozyIcons.Coin, ZoozyColors.CoinDark, "+25% coins", "Earn more coins from Classic levels and Timed runs.")
                        Perk(ZoozyIcons.Chart, ZoozyColors.Sky, "Premium stats", "Detailed records of your play in Statistics.")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Premium is cosmetic and convenient. Every level can be played and won without it.",
                        fontFamily = Fredoka, fontSize = 13.sp, color = Color.White.copy(alpha = 0.92f), textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    StoreStatus(state)
                    when {
                        owned -> Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ZoozyColors.Mint).padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(ZoozyIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Premium is active. Thank you!", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                        }
                        pending -> ZoozyButton("Purchase pending…", {}, Modifier.fillMaxWidth(), colors = ButtonColors.Gold, enabled = false)
                        else -> ZoozyButton(
                            text = product?.let { "Unlock for ${it.formattedPrice}" } ?: "Unavailable",
                            onClick = { vm.buy(activity, BillingProducts.PREMIUM_UNLOCK) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonColors.Gold,
                            icon = ZoozyIcons.Crown,
                            enabled = state.purchasesEnabled && product != null,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ZoozyButton(
                        "Restore Purchases", vm::restore, Modifier.fillMaxWidth(),
                        colors = ButtonColors.Light, icon = ZoozyIcons.Refresh, height = 48.dp, textSizeSp = 16, enabled = state.purchasesEnabled,
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun Perk(icon: ImageVector, color: Color, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZoozyColors.Ink)
            Text(body, fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.InkSoft)
        }
    }
}
