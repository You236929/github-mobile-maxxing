package dev.maxxing.github.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.FolderGit2
import com.composables.icons.lucide.GitPullRequest
import com.composables.icons.lucide.Inbox
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import dev.maxxing.github.ui.components.MaxxingFloatingDockTransition
import dev.maxxing.github.ui.i18n.appStrings

/** Controls whether the experimental Material 3 Expressive UI redesign is active. Defaults to true (opt-out). */
val LocalExpressiveUiEnabled = compositionLocalOf { true }

/** App-wide navigation callbacks so any screen (e.g. Issue/PR detail header) can open user profiles or repo roots. */
val LocalNavigateToUser = compositionLocalOf<((String) -> Unit)?> { null }
val LocalNavigateToRepo = compositionLocalOf<((owner: String, repoName: String) -> Unit)?> { null }

// Unified Material 3 Expressive design tokens
internal val MaxxingDockPrimarySize = 56.dp
internal val MaxxingDockIconSize = 20.dp
internal val MaxxingDockTrayChipHeight = 40.dp
internal val MaxxingHeaderControlHeight = 36.dp
internal val MaxxingStatPillHeight = 30.dp
internal val MaxxingDockBottomInset = 112.dp

@Composable
fun rememberMaxxingDockBottomPadding(extra: Dp = 0.dp, legacyBottom: Dp = 16.dp): Dp {
    if (!LocalExpressiveUiEnabled.current) return legacyBottom
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return 100.dp + navBottom + extra
}

internal fun <T> expressiveSpatialSpring() = spring<T>(
    dampingRatio = 0.68f,
    stiffness = 420f
)

internal fun <T> expressiveFastSpring() = spring<T>(
    dampingRatio = 0.65f,
    stiffness = 620f
)

/**
 * Computes MD3E connected-pill shapes for an item at [index] in a row of [count] items.
 * Outer corners stay full pill (28.dp), inner corners tighten to 6.dp (morphing to 12.dp when pressed).
 */
@Composable
internal fun rememberConnectedPillShape(
    index: Int,
    count: Int,
    pressed: Boolean = false,
    outerRadius: Dp = 28.dp,
    innerRadius: Dp = 6.dp,
    keepOuterConcentric: Boolean = false
): Shape {
    val targetInner = if (pressed) innerRadius + 8.dp else innerRadius
    val animatedInner by animateDpAsState(targetValue = targetInner, animationSpec = expressiveFastSpring())
    val animatedOuter by animateDpAsState(
        targetValue = if (pressed && !keepOuterConcentric) (outerRadius - 8.dp).coerceAtLeast(12.dp) else outerRadius,
        animationSpec = expressiveFastSpring()
    )
    return when {
        count <= 1 -> RoundedCornerShape(animatedOuter)
        index == 0 -> RoundedCornerShape(
            topStart = animatedOuter,
            bottomStart = animatedOuter,
            topEnd = animatedInner,
            bottomEnd = animatedInner
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = animatedInner,
            bottomStart = animatedInner,
            topEnd = animatedOuter,
            bottomEnd = animatedOuter
        )
        else -> RoundedCornerShape(animatedInner)
    }
}

/**
 * MD3E Connected Pill for Repository Owner + Repository Name side-by-side.
 */
@Composable
fun MaxxingRepoOwnerConnectedPill(
    owner: String,
    repoName: String,
    onOwnerClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRepoClick: (() -> Unit)? = null
) {
    val ownerInteraction = remember { MutableInteractionSource() }
    val ownerPressed by ownerInteraction.collectIsPressedAsState()
    val repoInteraction = remember { MutableInteractionSource() }
    val repoPressed by repoInteraction.collectIsPressedAsState()
    val ownerShape = rememberConnectedPillShape(index = 0, count = 2, pressed = ownerPressed, outerRadius = 20.dp, innerRadius = 5.dp)
    val repoShape = rememberConnectedPillShape(index = 1, count = 2, pressed = repoPressed, outerRadius = 20.dp, innerRadius = 5.dp)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            onClick = onOwnerClick,
            enabled = owner.isNotBlank(),
            interactionSource = ownerInteraction,
            shape = ownerShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.height(MaxxingHeaderControlHeight)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = owner,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 120.dp)
                )
            }
        }
        if (onRepoClick != null) {
            Surface(
                onClick = onRepoClick,
                enabled = repoName.isNotBlank(),
                interactionSource = repoInteraction,
                shape = repoShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(MaxxingHeaderControlHeight)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = repoName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Surface(
                shape = repoShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(MaxxingHeaderControlHeight)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = repoName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * MD3E Connected Stats Pill item (for Stars, Forks, Issues, Language in RepoDetail header).
 */
@Composable
fun MaxxingConnectedStatPill(
    index: Int,
    count: Int,
    text: String,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val shape = rememberConnectedPillShape(index = index, count = count, outerRadius = 18.dp, innerRadius = 5.dp)
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.height(MaxxingStatPillHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun MaxxingHeaderActionButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 18.dp,
        animationSpec = expressiveFastSpring()
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.height(MaxxingHeaderControlHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun MaxxingHeaderIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 18.dp,
        animationSpec = expressiveFastSpring()
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(MaxxingHeaderControlHeight)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun MaxxingCenteredEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val bottomPadding = if (LocalExpressiveUiEnabled.current) MaxxingDockBottomInset else 32.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = bottomPadding),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(
                    onClick = onAction,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(actionLabel, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * Directional MD3E AnimatedContent for tab switching without ever flashing intermediate tabs!
 */
@Composable
fun <T> MaxxingExpressiveTabContent(
    targetState: T,
    indexOf: (T) -> Int,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            val forward = indexOf(targetState) >= indexOf(initialState)
            val enter = slideInHorizontally(
                animationSpec = expressiveSpatialSpring(),
                initialOffsetX = { if (forward) it / 4 else -it / 4 }
            ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                scaleIn(initialScale = 0.96f, animationSpec = expressiveSpatialSpring())
            val exit = slideOutHorizontally(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
                targetOffsetX = { if (forward) -it / 5 else it / 5 }
            ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                scaleOut(targetScale = 0.97f, animationSpec = spring(stiffness = 500f))
            enter togetherWith exit
        },
        label = "MaxxingExpressiveTabContent"
    ) { state ->
        content(state)
    }
}

@Composable
fun MaxxingDockAppearTransition(
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    MaxxingFloatingDockTransition(
        visible = visible,
        modifier = modifier,
        animateInitialAppear = true,
        content = content
    )
}

@Composable
fun MaxxingDockVerticalTransition(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animateInitialAppear: Boolean = true,
    content: @Composable () -> Unit
) {
    MaxxingFloatingDockTransition(
        visible = visible,
        modifier = modifier,
        animateInitialAppear = animateInitialAppear,
        content = content
    )
}

/**
 * MD3E Expressive morphing circular/squircle button (circle at rest, morphs to 16.dp squircle on press, zero borders).
 */
@Composable
fun MaxxingDockCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    squircleAtRest: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    badgeCount: Int = 0
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = when {
            pressed -> if (squircleAtRest) 28.dp else 16.dp
            squircleAtRest -> 18.dp
            else -> 28.dp
        },
        animationSpec = expressiveFastSpring()
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = expressiveFastSpring()
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.48f),
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.42f),
        tonalElevation = 3.dp,
        shadowElevation = 3.dp,
        modifier = modifier
            .size(MaxxingDockPrimarySize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(MaxxingDockIconSize)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(MaxxingDockIconSize)
                )
            }
        }
    }
}

/**
 * MD3E Expressive center pill inside the FloatingToolbar with animated label morph and shape bounce.
 */
@Composable
fun MaxxingDockPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    expandable: Boolean = false,
    expanded: Boolean = false,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pillShape = rememberConnectedPillShape(
        index = 1,
        count = 2,
        pressed = pressed || expanded,
        outerRadius = 22.dp,
        innerRadius = 6.dp,
        keepOuterConcentric = true
    )
    val resolvedContainer = if (expanded) MaterialTheme.colorScheme.primaryContainer else containerColor
    val resolvedContent = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer else contentColor
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = expressiveSpatialSpring()
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = pillShape,
        color = if (enabled) resolvedContainer else resolvedContainer.copy(alpha = 0.48f),
        contentColor = if (enabled) resolvedContent else resolvedContent.copy(alpha = 0.42f),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(min = 112.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    (slideInVertically(expressiveFastSpring()) { it / 2 } + fadeIn()) togetherWith
                        (slideOutVertically(expressiveFastSpring()) { -it / 2 } + fadeOut())
                },
                label = "DockPillLabel"
            ) { animatedLabel ->
                Text(
                    text = animatedLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (expandable) {
                Icon(
                    imageVector = Lucide.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }
    }
}

/**
 * MD3E 3-slot dock:
 * Left+Center live inside a real vibrant `HorizontalFloatingToolbar` (connected pill feel),
 * paired with a detached Expressive FAB on the right (morphing squircle/circle).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingDockThreeSlotBar(
    onBack: () -> Unit,
    centerContent: @Composable RowScope.() -> Unit,
    rightContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    backEnabled: Boolean = true
) {
    val strings = appStrings()
    val barScale by animateFloatAsState(
        targetValue = if (compact) 0.90f else 1f,
        animationSpec = expressiveSpatialSpring()
    )

    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backShape = rememberConnectedPillShape(
        index = 0,
        count = 2,
        pressed = backPressed,
        outerRadius = 22.dp,
        innerRadius = 6.dp,
        keepOuterConcentric = true
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = barScale
                scaleY = barScale
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                toolbarContentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            modifier = Modifier.height(MaxxingDockPrimarySize)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                Surface(
                    onClick = onBack,
                    enabled = backEnabled,
                    interactionSource = backInteraction,
                    shape = backShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Lucide.ArrowLeft,
                            contentDescription = strings.back,
                            modifier = Modifier.size(MaxxingDockIconSize)
                        )
                    }
                }
                centerContent()
            }
        }
        rightContent()
    }
}

@Composable
fun MaxxingDockExpandableHost(
    expanded: Boolean,
    onDismiss: () -> Unit,
    topBar: @Composable (compact: Boolean) -> Unit,
    expandedTray: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded && visible,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        MaxxingDockVerticalTransition(
            visible = visible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                topBar(expanded)

                AnimatedVisibility(
                    visible = expanded,
                    enter = slideInVertically(
                        animationSpec = expressiveSpatialSpring(),
                        initialOffsetY = { it / 2 }
                    ) + expandVertically(
                        animationSpec = expressiveSpatialSpring(),
                        expandFrom = Alignment.Bottom
                    ) + fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                    exit = slideOutVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 520f),
                        targetOffsetY = { it / 2 }
                    ) + shrinkVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 520f),
                        shrinkTowards = Alignment.Bottom
                    ) + fadeOut(spring(stiffness = Spring.StiffnessMedium))
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = expandedTray
                        )
                    }
                }
            }
        }
    }
}

/**
 * Real MD3E Connected Pill Group using Material3 Expressive `ToggleButton` with consistent
 * connected pill shapes and optional auto-centering of the selected item when scrollable.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> MaxxingDockConnectedPillGroup(
    items: List<T>,
    selectedPredicate: (T) -> Boolean,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconProvider: ((T) -> ImageVector?)? = null,
    fillEqualWidth: Boolean = false,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    centerSelected: Boolean = !fillEqualWidth
) {
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val itemBounds = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val selectedIndex = items.indexOfFirst(selectedPredicate)

    LaunchedEffect(selectedIndex, viewportWidthPx, itemBounds[selectedIndex], centerSelected, fillEqualWidth) {
        if (!fillEqualWidth && centerSelected && selectedIndex >= 0 && viewportWidthPx > 0) {
            val bounds = itemBounds[selectedIndex] ?: return@LaunchedEffect
            val itemCenter = bounds.first + bounds.second / 2
            val target = (itemCenter - viewportWidthPx / 2).coerceIn(0, scrollState.maxValue)
            scrollState.scrollTo(target)
        }
    }

    val rowModifier = if (fillEqualWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidthPx = it.width }
            .horizontalScroll(scrollState)
    }
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEachIndexed { index, item ->
                val selected = selectedPredicate(item)
                val restShape = when {
                    items.size <= 1 -> RoundedCornerShape(20.dp)
                    index == 0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                    index == items.lastIndex -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                    else -> RoundedCornerShape(6.dp)
                }
                val pressedShape = when {
                    items.size <= 1 -> RoundedCornerShape(14.dp)
                    index == 0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 12.dp, bottomEnd = 12.dp)
                    index == items.lastIndex -> RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                    else -> RoundedCornerShape(12.dp)
                }
                val shapes = ToggleButtonShapes(
                    shape = restShape,
                    pressedShape = pressedShape,
                    checkedShape = restShape
                )
                ToggleButton(
                    checked = selected,
                    onCheckedChange = { onSelect(item) },
                    shapes = shapes,
                    colors = FilledTonalToggleButtonDefaults.colors(
                        containerColor = unselectedContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = if (fillEqualWidth) 8.dp else 14.dp, vertical = 0.dp),
                    modifier = (if (fillEqualWidth) {
                        Modifier.weight(1f).height(MaxxingDockTrayChipHeight)
                    } else {
                        Modifier
                            .height(MaxxingDockTrayChipHeight)
                            .onGloballyPositioned { coords ->
                                itemBounds[index] = coords.positionInParent().x.toInt() to coords.size.width
                            }
                    })
                ) {
                    val icon = iconProvider?.invoke(item)
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = labelProvider(item),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Individual MD3E Connected Pill item (for heterogeneous rows like Watch/Fork/Network/Share/Pin).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingDockConnectedPillItem(
    index: Int,
    count: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val shapes = when {
        count <= 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
    }
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        shapes = shapes,
        colors = FilledTonalToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier.height(MaxxingDockTrayChipHeight)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingDockConnectedRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        content = content
    )
}

@Composable
fun MaxxingDockFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    MaxxingDockConnectedPillItem(
        index = 0,
        count = 1,
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        icon = icon
    )
}

@Composable
fun MaxxingDockHorizontalRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 0.dp),
    content: @Composable RowScope.() -> Unit
) {
    MaxxingDockConnectedRow(
        modifier = modifier.padding(contentPadding),
        content = content
    )
}

/**
 * Home Bottom Dock using real MD3E `HorizontalFloatingToolbar` (vibrant) + Connected Pill items
 * + detached Expressive squircle/circle Settings FAB!
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingHomeBottomDock(
    unreadCount: Int,
    onOpenInbox: () -> Unit,
    onOpenIssues: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenSettings: () -> Unit,
    visible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val strings = appStrings()

    MaxxingDockVerticalTransition(
        visible = visible,
        animateInitialAppear = false,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    toolbarContentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.height(MaxxingDockPrimarySize)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    HomeConnectedPillItem(
                        index = 0,
                        count = 3,
                        icon = Lucide.Inbox,
                        label = strings.navInbox,
                        badgeCount = unreadCount,
                        onClick = onOpenInbox
                    )
                    HomeConnectedPillItem(
                        index = 1,
                        count = 3,
                        icon = Lucide.GitPullRequest,
                        label = strings.navIssues,
                        onClick = onOpenIssues
                    )
                    HomeConnectedPillItem(
                        index = 2,
                        count = 3,
                        icon = Lucide.FolderGit2,
                        label = strings.navRepos,
                        onClick = onOpenRepos
                    )
                }
            }

            // Detached 4th button: unified MD3E circle button for Settings
            MaxxingDockCircleButton(
                icon = Lucide.Settings,
                contentDescription = strings.navSettings,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun HomeConnectedPillItem(
    index: Int,
    count: Int,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    badgeCount: Int = 0
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = rememberConnectedPillShape(
        index = index,
        count = count,
        pressed = pressed,
        outerRadius = 22.dp,
        innerRadius = 6.dp,
        keepOuterConcentric = true
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(MaxxingDockIconSize)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(MaxxingDockIconSize)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
