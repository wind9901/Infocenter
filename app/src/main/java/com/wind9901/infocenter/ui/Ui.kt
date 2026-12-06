package com.wind9901.infocenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 電子紙配色：只用純黑、純白，與一個對比足夠的灰。 */
object Ink {
    val black = Color.Black
    val white = Color.White
    val gray = Color(0xFF595959)
    val corner = RoundedCornerShape(8.dp)
}

/** 數字用窄體，像車站看板。 */
val NumFont: FontFamily = FontFamily.SansSerif

/** 沒有漣漪效果的點擊（電子紙上漣漪只會造成殘影）。 */
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    clickable(
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}

@Composable
fun T(
    text: String,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Ink.black,
    modifier: Modifier = Modifier,
    num: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        style = TextStyle(
            fontSize = size,
            fontWeight = weight,
            color = color,
            fontFamily = if (num) NumFont else FontFamily.Default,
            letterSpacing = if (num) (-0.5).sp else 0.sp,
        ),
    )
}

/** 黑框按鈕；filled = 反白。 */
@Composable
fun InkButton(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: TextUnit = 17.sp,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .heightIn(min = 46.dp)
            .widthIn(min = 46.dp)
            .background(if (filled) Ink.black else Ink.white, Ink.corner)
            .border(2.dp, Ink.black, Ink.corner)
            .tap(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(text, size, FontWeight.ExtraBold, if (filled) Ink.white else Ink.black)
    }
}

/** 分段選擇（例如 15 / 30 / 60 分）。 */
@Composable
fun <V> Segmented(options: List<Pair<V, String>>, selected: V, modifier: Modifier = Modifier, onPick: (V) -> Unit) {
    Row(
        modifier
            .height(IntrinsicSize.Min)
            .border(2.dp, Ink.black, Ink.corner),
    ) {
        options.forEachIndexed { i, (v, label) ->
            val on = v == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .background(if (on) Ink.black else Ink.white)
                    .tap { onPick(v) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                T(label, 15.sp, FontWeight.ExtraBold, if (on) Ink.white else Ink.black, maxLines = 1)
            }
            if (i < options.size - 1) Box(Modifier.size(2.dp, 44.dp).background(Ink.black))
        }
    }
}

/** 勾選框：電子紙上比滑動開關清楚。 */
@Composable
fun CheckRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .tap { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            T(title, 17.sp, FontWeight.ExtraBold)
            if (sub != null) T(sub, 13.sp, color = Ink.gray)
        }
        Box(
            Modifier
                .size(28.dp)
                .background(if (checked) Ink.black else Ink.white, RoundedCornerShape(4.dp))
                .border(2.dp, Ink.black, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) T("✓", 18.sp, FontWeight.Bold, Ink.white)
        }
    }
}

@Composable
fun Tag(text: String, size: TextUnit = 13.sp) {
    Box(Modifier.background(Ink.black, RoundedCornerShape(4.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
        T(text, size, FontWeight.ExtraBold, Ink.white, maxLines = 1)
    }
}

@Composable
fun HRule(thick: Int = 1, modifier: Modifier = Modifier) {
    Box(modifier.height(thick.dp).background(Ink.black).then(Modifier))
}
