package com.smartfileorganizer.core.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 3D Elevated Card with multi-layered depth, a top-edge specular light highlight rim,
 * subtle diagonal gradient fill, layered elevation shadow, and spring press scale feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThreeDElevatedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accentTint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.2.dp,
    selectedBorderColor: Color? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && (onClick != null || onLongClick != null)) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "three_d_card_scale"
    )

    val topSurfaceColor = remember(isDark, containerColor) {
        if (isDark) containerColor.copy(alpha = 0.88f) else Color.White
    }
    val bottomSurfaceColor = remember(isDark, containerColor) {
        if (isDark) containerColor.copy(alpha = 0.52f) else containerColor.copy(alpha = 0.42f)
    }
    val surfaceGradientBrush = remember(topSurfaceColor, bottomSurfaceColor) {
        Brush.linearGradient(colors = listOf(topSurfaceColor, bottomSurfaceColor))
    }

    val specularRimBrush = remember(isDark, accentTint, selectedBorderColor) {
        if (selectedBorderColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    selectedBorderColor,
                    selectedBorderColor.copy(alpha = 0.65f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.95f),
                    accentTint.copy(alpha = if (isDark) 0.22f else 0.18f),
                    if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.06f)
                )
            )
        }
    }

    val clickModifier = when {
        onLongClick != null && onClick != null -> {
            Modifier.combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
        }
        onClick != null -> {
            Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
        }
        else -> Modifier
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = accentTint.copy(alpha = if (isDark) 0.35f else 0.18f),
                spotColor = accentTint.copy(alpha = if (isDark) 0.45f else 0.24f)
            )
            .clip(shape)
            .border(
                width = if (selectedBorderColor != null) 2.2.dp else borderWidth,
                brush = specularRimBrush,
                shape = shape
            )
            .then(clickModifier),
        shape = shape,
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier.background(brush = surfaceGradientBrush)
        ) {
            content()
        }
    }
}

/**
 * 3D Tactile Icon Orb with glossy diagonal gradient fill, top specular highlight rim,
 * and soft colored drop shadow behind the icon.
 */
@Composable
fun ThreeDIconOrb(
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    orbSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 15.dp,
    contentDescription: String? = null
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val fillBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.95f),
                accentColor.copy(alpha = 0.72f)
            )
        )
    }
    val borderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }
    Box(
        modifier = modifier
            .size(orbSize)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.55f),
                spotColor = accentColor.copy(alpha = 0.65f)
            )
            .clip(shape)
            .background(brush = fillBrush)
            .border(
                width = 1.dp,
                brush = borderBrush,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 3D Tactile Primary CTA Button with luminous gradient fill, top specular rim highlight,
 * colored elevation glow, and spring press scale feedback.
 */
@Composable
fun ThreeDPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = Color(0xFF4F46E5),
    contentColor: Color = Color.White,
    shape: Shape = RoundedCornerShape(18.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "three_d_button_scale"
    )

    val disabledSurface = MaterialTheme.colorScheme.surfaceVariant
    val backgroundBrush = remember(enabled, primaryColor, secondaryColor, disabledSurface) {
        if (enabled) {
            Brush.horizontalGradient(colors = listOf(secondaryColor, primaryColor))
        } else {
            Brush.horizontalGradient(colors = listOf(disabledSurface, disabledSurface))
        }
    }

    val borderBrush = remember(enabled) {
        Brush.verticalGradient(
            colors = if (enabled) {
                listOf(
                    Color.White.copy(alpha = 0.5f),
                    Color.White.copy(alpha = 0.08f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.1f),
                    Color.Transparent
                )
            }
        )
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (enabled) 12.dp else 0.dp,
                shape = shape,
                ambientColor = primaryColor.copy(alpha = 0.5f),
                spotColor = primaryColor.copy(alpha = 0.65f)
            )
            .clip(shape)
            .border(width = 1.2.dp, brush = borderBrush, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        shape = shape,
        color = Color.Transparent,
        contentColor = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Row(
            modifier = Modifier
                .background(brush = backgroundBrush)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * Recessed 3D inner glass pod for displaying storage or file metrics on hero summary cards.
 */
@Composable
fun ThreeDMetricPod(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val podShape = remember { RoundedCornerShape(14.dp) }

    Box(
        modifier = modifier
            .clip(podShape)
            .background(
                color = if (isDark) {
                    Color.Black.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                }
            )
            .border(
                width = 1.dp,
                color = if (isDark) {
                    Color.White.copy(alpha = 0.1f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape = podShape
            )
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
