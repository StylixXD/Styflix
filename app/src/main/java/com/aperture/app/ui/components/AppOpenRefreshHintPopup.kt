package com.aperture.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import kotlinx.coroutines.delay

/**
 * Small, non-blocking top banner shown whenever the app opens or resumes from background,
 * reminding users to refresh if content hasn't loaded yet.
 */
@Composable
fun AppOpenRefreshHintPopup(
    triggerId: Long,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val useGlass = LocalUseGlassUi.current

    LaunchedEffect(triggerId) {
        if (triggerId <= 0L) return@LaunchedEffect
        visible = true
        delay(4500L)
        visible = false
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = if (isExpressive) {
                    ApertureMotion.spatialExpressiveBounce()
                } else {
                    ApertureMotion.effectsDefault()
                },
                initialOffsetY = { -it - 24 },
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it - 24 }) + fadeOut(),
        ) {
            val bannerShape = RoundedCornerShape(if (isExpressive) 50 else 16)
            Row(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(bannerShape)
                    .background(
                        when {
                            isExpressive -> ApertureColors.ModalSurface
                            useGlass -> Color(0xD8141418)
                            else -> Color(0xEB141417)
                        },
                    )
                    .border(
                        width = if (isExpressive) 0.9.dp else 0.75.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                (if (isExpressive) ApertureColors.AccentWhite else Color.White).copy(alpha = if (isExpressive) 0.36f else 0.24f),
                                Color.White.copy(alpha = 0.08f),
                            ),
                        ),
                        shape = bannerShape,
                    )
                    .clickable { visible = false }
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("app_open_refresh_hint_popup"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "If contents aren't showing, try refreshing the page.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ApertureColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss tip",
                    tint = ApertureColors.TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
