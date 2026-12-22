package com.mozakra.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF080D19)
private val Ice = Color(0xFF91B9FF)
private val Aqua = Color(0xFF72E0F5)
private val Purple = Color(0xFFA18CFF)
private val SecondaryText = Color(0xFFA8B4C9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 25)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 25)
        setContent { MozakraApp() }
    }
}

@Composable
private fun MozakraApp() {
    var tab by remember { mutableIntStateOf(0) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Ice, secondary = Aqua, background = Night)) {
        Box(Modifier.fillMaxSize().background(Night)) {
            AmbientGlow()
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = { NavigationBar(containerColor = Color(0xDD101A2B)) {
                    val items = listOf("الرئيسية", "المكتبة", "إنجازي", "الإعدادات")
                    val icons = listOf(Icons.Rounded.Home, Icons.Rounded.MenuBook, Icons.Rounded.Insights, Icons.Rounded.Settings)
                    items.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Ice, selectedTextColor = Ice, indicatorColor = Ice.copy(.13f), unselectedIconColor = SecondaryText, unselectedTextColor = SecondaryText)
                        )
                    }
                } }
            ) { padding ->
                when (tab) {
                    0 -> HomeScreen(Modifier.padding(padding))
                    1 -> SimplePage("مكتبة المواد", "كل محاضراتك وملفاتك في مكان واحد", Icons.Rounded.MenuBook, Modifier.padding(padding))
                    2 -> SimplePage("إنجازك", "تابع تقدمك ونقاط قوتك", Icons.Rounded.Insights, Modifier.padding(padding))
                    else -> SimplePage("الإعدادات", "خصص تجربة مذاكرتك", Icons.Rounded.Settings, Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
private fun AmbientGlow() {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.offset((-100).dp, 60.dp).size(260.dp).blur(90.dp).background(Ice.copy(.19f), CircleShape))
        Box(Modifier.align(Alignment.TopEnd).offset(100.dp, 280.dp).size(260.dp).blur(100.dp).background(Purple.copy(.17f), CircleShape))
        Box(Modifier.align(Alignment.BottomCenter).offset(y = 100.dp).size(230.dp).blur(90.dp).background(Aqua.copy(.12f), CircleShape))
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.shadow(20.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF304461).copy(.72f), Color(0xFF18263C).copy(.72f), Color(0xFF111A2B).copy(.82f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.38f), Ice.copy(.16f), Color.White.copy(.06f))), RoundedCornerShape(28.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("أهلاً بيك 👋", color = SecondaryText, fontSize = 14.sp)
                Text("جاهز تذاكر؟", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Ice.copy(.45f), Purple.copy(.35f)))).border(1.dp, Color.White.copy(.3f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Person, null, tint = Color.White)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("هدفك اليوم", color = SecondaryText, fontSize = 13.sp)
                    Text("كل جلسة بتقربك لهدفك", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("أنجزت 2 من 4 جلسات", color = SecondaryText, fontSize = 12.sp)
                }
                Box(Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(.07f)).border(5.dp, Aqua.copy(.8f), CircleShape), contentAlignment = Alignment.Center) {
                    Text("50%", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(15.dp))
            LinearProgressIndicator(progress = { .5f }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Aqua, trackColor = Color.White.copy(.1f))
        }
        Text("كمّل مذاكرتك", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Ice.copy(.17f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Biotech, null, tint = Ice, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Biochemistry", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Carbohydrates · 35 min", color = SecondaryText, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Ice)
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Ice.copy(.18f), contentColor = Color.White), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Text("كمّل من حيث توقفت")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowForward, null)
            }
        }
        Text("أدوات المذاكرة", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTool("اسأل ملفك", Icons.Rounded.PictureAsPdf, Modifier.weight(1f))
            QuickTool("فلاش كارد", Icons.Rounded.Style, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTool("اختبر نفسك", Icons.Rounded.Quiz, Modifier.weight(1f))
            QuickTool("خطة مذاكرة", Icons.Rounded.CalendarMonth, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickTool(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Icon(icon, null, tint = Aqua, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
}

@Composable
private fun SimplePage(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        GlassCard(Modifier.fillMaxWidth()) {
            Icon(icon, null, tint = Aqua, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text(subtitle, color = SecondaryText, fontSize = 14.sp)
        }
    }
}
