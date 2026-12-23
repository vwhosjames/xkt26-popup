package dev.xkt26.popup.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.xkt26.popup.R

/**
 * Isolated, swappable artwork components for the Monster Airmars XKT26 earbuds and charging case.
 * Replace R.drawable.xkt26_earbuds / R.drawable.xkt26_case to swap product renders.
 */
@Composable
fun EarbudsVisual(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "xkt26_float")
    val floatY by transition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "earbuds_float_y"
    )

    Box(
        modifier = modifier
            .width(126.dp)
            .height(106.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isDark) {
            DarkModeGlow(size = 122.dp)
        }
        Image(
            painter = painterResource(id = R.drawable.xkt26_earbuds),
            contentDescription = "Monster Airmars XKT26 earbuds",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(114.dp)
                .height(92.dp)
                .offset(y = floatY.dp)
        )
    }
}

@Composable
fun CaseVisual(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(126.dp)
            .height(106.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isDark) {
            DarkModeGlow(size = 124.dp)
        }
        Image(
            painter = painterResource(id = R.drawable.xkt26_case),
            contentDescription = "Monster Airmars XKT26 charging case",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(110.dp)
                .height(92.dp)
        )
    }
}

@Composable
private fun DarkModeGlow(size: Dp) {
    Box(
        modifier = Modifier
            .width(size)
            .height(size)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x364EC5FF),
                        Color(0x18FFFFFF),
                        Color.Transparent
                    )
                )
            )
    )
}
