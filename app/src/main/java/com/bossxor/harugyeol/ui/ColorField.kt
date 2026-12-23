package com.bossxor.harugyeol.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 화면 상단의 원색 면과 장식 (Figma '2차 시안 · 화려하게')

val Sun = Color(0xFFFFD54F)
val Ink = Color(0xFF2C2C2A)

/** 부모의 좌우 여백을 무시하고 화면 끝까지 넓힌다 */
fun Modifier.fullBleed(pad: Dp = 16.dp) = layout { measurable, constraints ->
    val extra = pad.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
fun ColorField(color: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.clipToBounds().background(color)) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.13f), 100.dp.toPx(), Offset(size.width - 40.dp.toPx(), 0f))
            drawCircle(Color.White.copy(alpha = 0.13f), 80.dp.toPx(), Offset(0f, size.height * 0.85f))
            drawCircle(Sun, 14.dp.toPx(), Offset(size.width - 24.dp.toPx(), size.height * 0.5f))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** 색면 위의 흰 알약 */
@Composable
fun Tag(text: String, fill: Color = Color.White, art: String? = null) {
    Row(
        Modifier.background(fill, CircleShape).border(2.dp, Ink, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (art != null) HabitArtIcon(art, Modifier.size(22.dp))
        Text(text, style = HaruType.button, color = Ink)
    }
}

/** 그림과 큰 숫자가 있는 원색 통계 칸 */
@Composable
fun ColorStat(label: String, value: String, art: String, p: HabitPalette, modifier: Modifier = Modifier) {
    PopCard(modifier, fill = p.fill) {
        Box(Modifier.fillMaxWidth().heightIn(min = 112.dp)) {
            HabitArtIcon(art, Modifier.align(Alignment.TopEnd).padding(8.dp).size(52.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                Text(label, style = HaruType.headline, color = p.onFill)
                Text(value, style = HaruType.display, color = p.onFill)
            }
        }
    }
}

/** 색면 위의 뒤로 가기 줄 */
@Composable
fun FieldTopBar(title: String, color: Color, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clickable(onClickLabel = "뒤로", onClick = onBack), contentAlignment = Alignment.Center) {
            Text("←", style = HaruType.title, color = color)
        }
        Text(title, style = HaruType.title, color = color, maxLines = 1, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun ThickBar(progress: Float, fill: Color, modifier: Modifier = Modifier, height: Dp = 16.dp) {
    val shape = RoundedCornerShape(height / 2)
    Box(modifier.fillMaxWidth().height(height).background(Color.White, shape).border(2.dp, Ink, shape)) {
        if (progress > 0f) Box(Modifier.fillMaxWidth(progress.coerceAtMost(1f)).fillMaxHeight().background(fill, shape).border(2.dp, Ink, shape))
    }
}
