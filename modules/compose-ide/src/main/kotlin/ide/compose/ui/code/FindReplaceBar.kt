package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FindReplaceBar(
    findQuery: TextFieldValue,
    onFindQueryChange: (TextFieldValue) -> Unit,
    replaceQuery: TextFieldValue,
    onReplaceQueryChange: (TextFieldValue) -> Unit,
    replaceExpanded: Boolean,
    onToggleReplace: () -> Unit,
    allowReplace: Boolean,
    matchCase: Boolean,
    onToggleMatchCase: () -> Unit,
    matchPosition: Int,
    matchCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplace: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    findFocusRequester: FocusRequester,
) {
    val colors = studioTheme.colors
    Column(
        Modifier.fillMaxWidth()
            .background(colors.Panel)
            .bottomRule(colors.BevelShadow)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (allowReplace) {
                FindBarIcon(
                    label = if (replaceExpanded) "▾" else "▸",
                    onClick = onToggleReplace,
                    active = replaceExpanded,
                )
            } else {
                Spacer(Modifier.width(28.dp))
            }
            FindBarTextField(
                value = findQuery,
                onValueChange = onFindQueryChange,
                placeholder = "Find",
                modifier = Modifier.weight(1f),
                focusRequester = findFocusRequester,
                onPreviewKey = { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            Key.Enter -> {
                                if (event.isShiftPressed) onPrevious() else onNext()
                                true
                            }
                            Key.Escape -> {
                                onClose()
                                true
                            }
                            else -> false
                        }
                    }
                },
            )
            val status = when {
                findQuery.text.isEmpty() -> ""
                matchCount == 0 -> "No results"
                matchPosition >= 0 -> "${matchPosition + 1}/$matchCount"
                else -> "0/$matchCount"
            }
            if (status.isNotEmpty()) {
                Text(
                    status,
                    color = if (matchCount == 0) colors.Error else colors.Text,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            FindBarIcon("↑", onPrevious, enabled = matchCount > 0)
            FindBarIcon("↓", onNext, enabled = matchCount > 0)
            FindBarIcon("Cc", onToggleMatchCase, active = matchCase)
            FindBarIcon("X", onClose)
        }
        if (allowReplace && replaceExpanded) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Spacer(Modifier.width(28.dp))
                FindBarTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceQueryChange,
                    placeholder = "Replace with",
                    modifier = Modifier.weight(1f),
                    onPreviewKey = { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                            onReplace()
                            true
                        } else {
                            false
                        }
                    },
                )
                FindBarTextAction(
                    label = "Replace",
                    onClick = onReplace,
                    enabled = matchCount > 0,
                )
                FindBarTextAction(
                    label = "Replace All",
                    onClick = onReplaceAll,
                    enabled = matchCount > 0,
                    accent = true,
                )
            }
        }
    }
}

@Composable
internal fun FindBarTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onPreviewKey: ((KeyEvent) -> Boolean)? = null,
) {
    val colors = studioTheme.colors
    val focusModifier = if (focusRequester != null) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(focusModifier).onPreviewKeyEvent { event ->
            onPreviewKey?.invoke(event) ?: false
        },
        singleLine = true,
        textStyle = TextStyle(
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(colors.Accent),
        decorationBox = { innerTextField ->
            Box(
                Modifier.fillMaxWidth()
                    .height(26.dp)
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) {
                    Text(
                        placeholder,
                        color = colors.TextMuted,
                        fontFamily = studioTheme.type.mono,
                        fontSize = 14.sp,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
internal fun FindBarIcon(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        !enabled -> Modifier.studioRaisedBevel(colors.Panel, colors, enabled = false)
        active && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        active -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
    }
    Box(
        Modifier.height(26.dp)
            .width(if (label.length > 1) 30.dp else 26.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> colors.TextFaint
                active -> colors.OnSelection
                else -> colors.Text
            },
            fontFamily = studioTheme.type.mono,
            fontSize = if (label == "Cc") 12.sp else 15.sp,
        )
    }
}

@Composable
internal fun FindBarTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    accent: Boolean = false,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        !enabled -> if (accent) {
            Modifier.studioRaisedBevel(colors.Accent, colors, enabled = false, outline = colors.BorderStrong)
        } else {
            Modifier.studioRaisedBevel(colors.Panel, colors, enabled = false)
        }
        accent && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        accent -> Modifier.studioRaisedBevel(
            background = colors.Accent,
            colors = colors,
            outline = colors.BorderStrong,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
    }
    Box(
        Modifier.height(26.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> if (accent) colors.AccentText.copy(alpha = 0.6f) else colors.TextFaint
                accent -> colors.AccentText
                else -> colors.Text
            },
            fontSize = 12.sp,
        )
    }
}
