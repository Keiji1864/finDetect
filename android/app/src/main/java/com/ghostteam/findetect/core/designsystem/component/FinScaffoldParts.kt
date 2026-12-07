package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animate
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * App bar (DESIGN.md 5.10)
 * Слева название экрана (Heading 22 Semi Bold), справа на главных вкладках иконки графика и настроек.
 * На экранах со стрелкой "назад" actions пустые.
 */
@Composable
fun FinTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    titleStyle: TextStyle = FinTheme.typography.heading,
    highlightBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val titleMaxHeight = (LocalConfiguration.current.screenHeightDp.dp / 3).coerceAtLeast(FinDimens.appBarHeight)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FinDimens.appBarHeight)
            .padding(start = if (onBack != null) 12.dp else FinDimens.screenPadding, end = FinDimens.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier.size(FinDimens.buttonHeight).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = if (highlightBack) LocalIndication.current else null,
                    role = Role.Button,
                    onClick = onBack,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.ui_navigate_back),
                    tint = FinTheme.colors.navy,
                    modifier = Modifier.size(FinDimens.iconSize),
                )
            }
        }
        Text(
            text = title,
            style = titleStyle,
            color = FinTheme.colors.navy,
            modifier = Modifier.weight(1f).heightIn(max = titleMaxHeight).verticalScroll(rememberScrollState()),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 2f)
@Preview(showBackground = true, widthDp = 320, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinTopBarMultilinePreview() {
    FinDetectTheme {
        FinTopBar(stringResource(R.string.streak_title), onBack = {}, titleStyle = FinTheme.typography.title)
    }
}

/** Иконка в app bar (график, настройки): 24 dp, цвет navy, под ней кликабельная область. */
@Composable
fun FinTopBarIcon(
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    contentDescription: String?,
) {
    Box(
        modifier = Modifier.size(FinDimens.buttonHeight).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(iconRes), contentDescription, tint = FinTheme.colors.navy,
            modifier = Modifier.size(FinDimens.iconSize))
    }
}

/** Вкладка с ресурсной иконкой или стандартным вектором Material. */
data class FinTab(
    val route: String,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val icon: ImageVector? = null,
)

/** Нижняя навигация (DESIGN.md 5.11): 4 вкладки, высота 72, обводка сверху 1 dp, индикатор 28 x 3 yellow. */
@Composable
fun FinBottomBar(
    tabs: List<FinTab>,
    selectedRoute: String?,
    onSelect: (FinTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = FinTheme.colors
    Column(modifier = modifier.background(c.white).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(FinDimens.borderWidth).background(c.line))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FinDimens.bottomBarHeight)
                .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 12.dp),
        ) {
            tabs.forEach { tab ->
                val active = tab.route == selectedRoute
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(tab) },
                        )
                        .heightIn(min = FinDimens.buttonHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val tint = if (active) c.navy else c.muted
                    if (tab.icon != null) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(FinDimens.iconSize),
                        )
                    } else if (tab.iconRes != null) {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(FinDimens.iconSize),
                        )
                    }
                    Text(
                        text = tab.label,
                        textAlign = TextAlign.Center,
                        style = if (active) FinTheme.typography.captionMedium else FinTheme.typography.caption,
                        color = if (active) c.navy else c.muted,
                    )
                    Box(
                        Modifier
                            .width(FinDimens.navIndicatorWidth)
                            .height(FinDimens.navIndicatorHeight)
                            .background(if (active) c.yellow else Color.Transparent, FinTheme.shapes.tiny),
                    )
                }
            }
        }
    }
}

@Composable
fun FinFloatingActionPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = FinTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FinDimens.screenPadding, vertical = 12.dp)
            .dropShadow(
                shape = FinTheme.shapes.r12,
                shadow = Shadow(
                    radius = 6.dp,
                    color = c.navy.copy(alpha = 0.35f),
                    offset = DpOffset(0.dp, 4.dp),
                ),
            ),
        content = content,
    )
}

/**
 * Шторка (DESIGN.md 5.14): белая, верхние углы 24, ручка 40 x 4 slate, затемнение navy 40%,
 * отступы 24 по бокам и 28 снизу, промежуток между элементами 12.
 * [fullScreen] заполняет окно и начинает перетаскивание только с верхней ручки.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    fullScreen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = FinTheme.colors
    val scope = rememberCoroutineScope()
    val currentDismiss by rememberUpdatedState(onDismiss)
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragReturn by remember { mutableStateOf<Job?>(null) }
    var closing by remember { mutableStateOf(false) }

    fun returnHandle() {
        dragReturn = scope.launch {
            animate(dragOffset, 0f) { value, _ -> dragOffset = value.coerceAtLeast(0f) }
        }
    }

    fun dismissFromHandle() {
        if (closing) return
        closing = true
        dragReturn?.cancel()
        scope.launch {
            sheetState.hide()
            if (sheetState.isVisible) {
                closing = false
                returnHandle()
            } else {
                currentDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = if (fullScreen) {
            modifier.fillMaxSize().offset { IntOffset(0, dragOffset.roundToInt()) }
        } else modifier,
        sheetState = sheetState,
        sheetMaxWidth = if (fullScreen) Dp.Unspecified else BottomSheetDefaults.SheetMaxWidth,
        sheetGesturesEnabled = !fullScreen,
        shape = FinTheme.shapes.sheet,
        containerColor = c.white,
        scrimColor = c.scrim,
        contentWindowInsets = { if (fullScreen) WindowInsets.safeDrawing else BottomSheetDefaults.windowInsets },
        properties = ModalBottomSheetProperties(shouldDismissOnClickOutside = !fullScreen),
        dragHandle = {
            val handle = Modifier.size(FinDimens.sheetHandleWidth, FinDimens.sheetHandleHeight)
                .background(c.slate, FinTheme.shapes.tiny)
            if (fullScreen) {
                val closeLabel = stringResource(R.string.ui_close)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinDimens.buttonHeight)
                        .semantics {
                            role = Role.Button
                            contentDescription = closeLabel
                            onClick {
                                dismissFromHandle()
                                true
                            }
                        }
                        .pointerInput(sheetState) {
                            val dismissDistance = 64.dp.toPx()
                            detectVerticalDragGestures(
                                onDragStart = { dragReturn?.cancel() },
                                onDragCancel = { if (!closing) returnHandle() },
                                onDragEnd = {
                                    if (dragOffset >= dismissDistance) dismissFromHandle()
                                    else if (!closing) returnHandle()
                                },
                                onVerticalDrag = { _, amount ->
                                    if (!closing) dragOffset = (dragOffset + amount).coerceAtLeast(0f)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(handle)
                }
            } else {
                Box(Modifier.padding(top = 12.dp, bottom = 4.dp).then(handle))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = FinDimens.screenPadding,
                    end = FinDimens.screenPadding,
                    bottom = if (fullScreen) FinSpacing.l else FinDimens.sheetBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
            content = content,
        )
    }
}
