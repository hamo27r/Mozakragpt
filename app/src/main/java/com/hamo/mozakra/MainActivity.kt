package com.hamo.mozakra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MozakraApp() }
    }
}

private val Night = Color(0xFF080D16)
private val Emerald = Color(0xFF43D6B0)
private val Ice = Color(0xFF79BFFF)
private val Muted = Color(0xFF9AA9BC)

@Composable
fun MozakraApp() {
    var isArabic by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var assistantOpen by remember { mutableStateOf(true) }

    MaterialTheme {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Night, Color(0xFF101C2B), Color(0xFF07131A), Night)
                    )
                )
        ) {
            val maxW = maxWidth
            val maxH = maxHeight

            Box(
                Modifier
                    .size(230.dp)
                    .align(Alignment.TopEnd)
                    .background(
                        Brush.radialGradient(listOf(Emerald.copy(alpha = .22f), Color.Transparent))
                    )
            )
            Box(
                Modifier
                    .size(260.dp)
                    .align(Alignment.BottomStart)
                    .background(
                        Brush.radialGradient(listOf(Ice.copy(alpha = .16f), Color.Transparent))
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("MOZAKRA", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text(if (isArabic) "مساحة مذاكرتك الذكية" else "Your intelligent study space", color = Muted, fontSize = 13.sp)
                    }
                    GlassPill(
                        text = if (isArabic) "EN  /  AR" else "AR  /  EN",
                        onClick = { isArabic = !isArabic }
                    )
                }

                GlassPanel(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (isArabic) "أهلاً بعودتك 👋" else "Welcome back 👋",
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isArabic) "خلّي مذاكرتك أذكى، خطوة بخطوة." else "Make every study session smarter.",
                            color = Muted,
                            fontSize = 14.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentChip(if (isArabic) "مذاكرة ذكية" else "Smart study", Emerald)
                            AccentChip(if (isArabic) "مساعد AI" else "AI tutor", Ice)
                        }
                    }
                }

                Text(
                    if (isArabic) "ابدأ من هنا" else "Pick up where you left off",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureCard(
                        modifier = Modifier.weight(1f),
                        icon = "✦",
                        title = if (isArabic) "اسأل ملفك" else "Ask your PDF",
                        subtitle = if (isArabic) "إجابات من مصادرك" else "Answers grounded in sources",
                        accent = Emerald
                    )
                    FeatureCard(
                        modifier = Modifier.weight(1f),
                        icon = "▤",
                        title = if (isArabic) "اختبر نفسك" else "Practice exam",
                        subtitle = if (isArabic) "أسئلة بمستوى امتحانك" else "Exam-style questions",
                        accent = Ice
                    )
                }

                GlassPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isArabic) "خطتك اليومية" else "Today's plan", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text(if (isArabic) "ارفع أول محاضرة وابدأ رحلتك." else "Add your first lecture to get started.", color = Muted, fontSize = 13.sp)
                        }
                        Text("↗", color = Emerald, fontSize = 28.sp)
                    }
                }

                Spacer(Modifier.weight(1f))

                FloatingDock(
                    selected = selectedTab,
                    isArabic = isArabic,
                    onSelect = { selectedTab = it }
                )
                Spacer(Modifier.height(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()))
            }

            if (assistantOpen) {
                FloatingAssistant(
                    isArabic = isArabic,
                    onClose = { assistantOpen = false },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 104.dp, end = 20.dp)
                )
            } else {
                GlassPill(
                    text = "✦",
                    onClick = { assistantOpen = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 104.dp, end = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color.White.copy(.13f), Color.White.copy(.045f), Color.White.copy(.075f))))
            .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(.42f), Ice.copy(.16f), Color.White.copy(.06f)))), shape)
            .padding(18.dp)
    ) { content() }
}

@Composable
private fun GlassPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color.White.copy(.10f))
            .border(1.dp, Color.White.copy(.25f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AccentChip(text: String, color: Color) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(color.copy(.13f))
            .border(1.dp, color.copy(.35f), CircleShape)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) { Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun FeatureCard(modifier: Modifier, icon: String, title: String, subtitle: String, accent: Color) {
    GlassPanel(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(icon, color = accent, fontSize = 24.sp)
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun FloatingDock(selected: Int, isArabic: Boolean, onSelect: (Int) -> Unit) {
    val labels = if (isArabic) listOf("الرئيسية", "مكتبتي", "الامتحانات", "تقدمي") else listOf("Home", "Library", "Exams", "Progress")
    val icons = listOf("⌂", "▤", "✎", "◷")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color(0xCC172331))
            .border(1.dp, Color.White.copy(.23f), CircleShape)
            .padding(7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            Box(
                Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) Color.White.copy(.16f) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(icons[index], color = if (active) Emerald else Muted, fontSize = 17.sp)
                    Text(label, color = if (active) Color.White else Muted, fontSize = 9.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun FloatingAssistant(isArabic: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(offsetX, label = "assistant-x")
    val animatedY by animateFloatAsState(offsetY, label = "assistant-y")

    Row(
        modifier
            .offset { IntOffset(animatedX.roundToInt(), animatedY.roundToInt()) }
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Emerald.copy(.92f), Color(0xFF237F83))))
            .border(1.dp, Color.White.copy(.55f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    offsetX += drag.x
                    offsetY += drag.y
                }
            }
            .clickable { /* AI conversation screen will be connected in the next implementation pass. */ }
            .padding(start = 15.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("✦", color = Night, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(if (isArabic) "اسأل Mozakra" else "Ask Mozakra", color = Night, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text("×", color = Night.copy(.75f), fontSize = 18.sp, modifier = Modifier.clickable(onClick = onClose))
    }
}
