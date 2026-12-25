package com.themekit.honorglass

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * Honor Messages (信息) top search input, rebuilt on the native Honor liquid-glass backdrop.
 *
 * Geometry and colors copy HwSearchView's transparency style (Widget.Magic.HwSearchView.
 * Transparency.Base): 38dp capsule, 12dp start / 8dp end padding, 18dp search glyph with 4dp
 * gap, 14sp medium text, 38% black placeholder and a 36dp clear button using Honor's
 * regular close glyph. The editable text layer is a normal Compose BasicTextField so IME,
 * selection, cursor and accessibility behave natively.
 */
@Composable
fun HonorGlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索",
    enabled: Boolean = true,
    height: Dp = 38.dp,
    cornerRadius: Dp = 22.dp,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    showSearchIcon: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    showClearButton: Boolean = true,
    onClear: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions: KeyboardActions? = null,
    textStyle: TextStyle? = null,
    fallbackColor: Int = 0x80FFFFFF.toInt(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val isInDark = isSystemInDarkTheme()
    val primaryText = Color(if (isInDark) 0xE5FFFFFF.toInt() else 0xE5000000.toInt())
    val placeholderText = Color(if (isInDark) 0x61FFFFFF else 0x61000000)
    val glyphColor = Color(if (isInDark) 0x61FFFFFF else 0x61000000)
    val clearColor = Color(if (isInDark) 0x8CFFFFFF.toInt() else 0x8C000000.toInt())
    val cursorColor = MiuixTheme.colorScheme.primary
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val resolvedTextStyle = textStyle ?: TextStyle(
        color = primaryText,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 20.sp,
    )
    val clear: () -> Unit = {
        onValueChange("")
        onClear?.invoke()
    }
    val actions = keyboardActions ?: KeyboardActions(onSearch = { onSearch?.invoke() })

    HonorGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        glassMode = glassMode,
        cornerRadius = cornerRadius,
        shape = shape,
        interactive = false,
        fallbackColor = fallbackColor,
        showShadow = true,
    ) {
        Box(Modifier.fillMaxSize()) {
            // Matches hwsearchview_search_bg_actived's 5% pressed scrim.
            if (pressed) {
                Box(Modifier.fillMaxSize().background(Color(0x0C000000), shape))
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(4.dp))
                } else if (showSearchIcon) {
                    HonorGlyph(
                        vector = HonorSearchGlyph,
                        tint = glyphColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                    singleLine = true,
                    textStyle = resolvedTextStyle,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = actions,
                    interactionSource = interactionSource,
                    cursorBrush = SolidColor(cursorColor),
                    decorationBox = { innerTextField ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = placeholderText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (trailingIcon != null) {
                    trailingIcon()
                }
                if (showClearButton && value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .padding(2.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = enabled,
                                role = Role.Button,
                                onClick = clear,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        HonorGlyph(
                            vector = HonorClearGlyph,
                            tint = clearColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorGlyph(
    vector: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(vector),
        contentDescription = null,
        modifier = modifier,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint),
    )
}

private val HonorSearchGlyph: ImageVector
    get() = Icons.Rounded.Search

private val HonorClearGlyph: ImageVector
    get() = Icons.Rounded.Close
