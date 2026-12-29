package dev.xkt26.popup.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xkt26.popup.ui.theme.MonsterCyanSoft

/**
 * Unmistakable iOS-style cyan toggle with explicit ON/OFF visual separation,
 * GPU-friendly press feedback, and subtle haptic confirmation.
 */
@Composable
fun CyanSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showBadge: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color(0xFF2A2F38),
        animationSpec = tween(durationMillis = 160),
        label = "switch_track"
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) Color.White else Color(0xFFB8C0CC),
        animationSpec = tween(durationMillis = 160),
        label = "switch_knob"
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switch_offset"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showBadge) {
            StatusBadge(on = checked)
        }
        Box(
            modifier = Modifier
                .pressScale(interactionSource, pressedScale = 0.94f)
                .width(48.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .border(
                    width = 1.dp,
                    color = if (checked) MaterialTheme.colorScheme.primary else Color(0x22FFFFFF),
                    shape = RoundedCornerShape(999.dp)
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(knobColor)
            )
        }
    }
}

@Composable
fun StatusBadge(on: Boolean) {
    val bgColor by animateColorAsState(
        targetValue = if (on) MonsterCyanSoft else Color(0x14FFFFFF),
        animationSpec = tween(durationMillis = 150),
        label = "badge_bg"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = if (on) "ON" else "OFF",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.4.sp
        )
    }
}
