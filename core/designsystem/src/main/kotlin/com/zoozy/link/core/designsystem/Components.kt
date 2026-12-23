package com.zoozy.link.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Color pair for chunky buttons: face color plus the darker "depth" color beneath it. */
data class ButtonColors(val face: Color, val depth: Color, val content: Color = Color.White) {
    companion object {
        val Primary = ButtonColors(ZoozyColors.Tangerine, ZoozyColors.TangerineDark)
        val Mint = ButtonColors(ZoozyColors.Mint, ZoozyColors.MintDark)
        val Lavender = ButtonColors(ZoozyColors.Lavender, ZoozyColors.LavenderDark)
        val Pink = ButtonColors(ZoozyColors.Bubblegum, ZoozyColors.BubblegumDark)
        val Sky = ButtonColors(ZoozyColors.Sky, ZoozyColors.SkyDark)
        val Gold = ButtonColors(ZoozyColors.Sunflower, ZoozyColors.SunflowerDark, ZoozyColors.Ink)
        val Danger = ButtonColors(ZoozyColors.Danger, ZoozyColors.DangerDark)
        val Light = ButtonColors(Color.White, Color(0xFFE6D9CC), ZoozyColors.Ink)
        val Disabled = ButtonColors(Color(0xFFD9D1E0), Color(0xFFBDB3C7), Color(0xFF8C8196))
    }
}

/** A tactile 3D button that sinks when pressed. */
@Composable
fun ZoozyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonColors.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    shape: Shape = RoundedCornerShape(20.dp),
    textSizeSp: Int = 18,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val palette = if (enabled) colors else ButtonColors.Disabled
    val depth = 5.dp
    val sink by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = Spring.StiffnessHigh), label = "sink")
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .height(height)
            .semantics { this.contentDescription = text }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = depth)
                .clip(shape)
                .background(palette.depth),
        )
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = depth)
                .offset(y = depth * sink)
                .clip(shape)
                .background(palette.face)
                .border(2.dp, Color.White.copy(alpha = 0.35f), shape)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = palette.content, modifier = Modifier.size((textSizeSp + 6).dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = palette.content,
                fontSize = textSizeSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = Fredoka,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailing?.invoke(this)
        }
    }
}

/** Circular icon button with the same chunky depth styling. */
@Composable
fun ZoozyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonColors.Light,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    badge: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "iconScale")
    val palette = if (enabled) colors else ButtonColors.Disabled
    Box(
        modifier
            .size(size + 4.dp)
            .scale(scale)
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.size(size).offset(y = 4.dp).clip(CircleShape).background(palette.depth))
        Box(
            Modifier.size(size).clip(CircleShape).background(palette.face).border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.content, modifier = Modifier.size(size * 0.5f))
        }
        if (badge != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                    .clip(CircleShape)
                    .background(ZoozyColors.Danger)
                    .border(1.5.dp, Color.White, CircleShape)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = Fredoka)
            }
        }
    }
}

/** Rounded white panel with soft shadow, the base of most cards and dialogs. */
@Composable
fun ZoozyPanel(
    modifier: Modifier = Modifier,
    color: Color = ZoozyColors.Paper,
    shape: Shape = RoundedCornerShape(28.dp),
    padding: PaddingValues = PaddingValues(20.dp),
    elevation: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .shadow(elevation, shape, ambientColor = ZoozyColors.Ink.copy(alpha = 0.25f), spotColor = ZoozyColors.Ink.copy(alpha = 0.25f))
            .clip(shape)
            .background(color)
            .padding(padding),
        content = content,
    )
}

/** Pill showing a currency or item count, optionally tappable to open the shop. */
@Composable
fun CurrencyPill(
    icon: ImageVector,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.92f))
            .border(2.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(value, color = ZoozyColors.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = Fredoka, maxLines = 1)
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(18.dp).clip(CircleShape).background(ZoozyColors.Mint), contentAlignment = Alignment.Center) {
                Icon(ZoozyIcons.Plus, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

/** Row of up to three stars; earned stars pop in sequence when [animate] is true. */
@Composable
fun StarRow(stars: Int, modifier: Modifier = Modifier, size: Dp = 24.dp, spacing: Dp = 2.dp, emptyColor: Color = Color(0x33000000)) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$stars of 3 stars" },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0 until 3) {
            val lifted = if (i == 1) Modifier.offset(y = -(size * 0.15f)) else Modifier
            Icon(
                ZoozyIcons.Star,
                contentDescription = null,
                tint = if (i < stars) ZoozyColors.Sunflower else emptyColor,
                modifier = lifted.size(if (i == 1) size * 1.15f else size),
            )
        }
    }
}

/** Screen title bar with an optional back button and trailing content. */
@Composable
fun ZoozyTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            ZoozyIconButton(ZoozyIcons.Back, contentDescription = "Back", onClick = onBack, size = 44.dp)
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = ZoozyColors.Ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing()
    }
}

/** Small colored label chip. */
@Composable
fun Chip(text: String, color: Color, modifier: Modifier = Modifier, contentColor: Color = Color.White) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = contentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = Fredoka, maxLines = 1)
    }
}

/** Rounded progress bar. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = ZoozyColors.Mint, track: Color = Color(0x1A3D2C4E), height: Dp = 12.dp) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "progress")
    Box(modifier.height(height).clip(RoundedCornerShape(50)).background(track)) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(height)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

/** Centered dialog card over a dimmed scrim. */
@Composable
fun ZoozyDialogCard(
    title: String,
    modifier: Modifier = Modifier,
    accent: Color = ZoozyColors.Tangerine,
    header: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ZoozyPanel(modifier = modifier.fillMaxWidth(), padding = PaddingValues(0.dp), elevation = 24.dp) {
        Box(
            Modifier.fillMaxWidth().background(accent).padding(vertical = 16.dp, horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (header != null) header() else Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** Friendly empty/error state with an icon, message and optional action. */
@Composable
fun MessageState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(ZoozyColors.Lavender.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = ZoozyColors.Lavender, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = ZoozyColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = ZoozyColors.InkSoft, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            ZoozyButton(actionLabel, onAction, colors = ButtonColors.Lavender, height = 48.dp, textSizeSp = 16)
        }
    }
}
