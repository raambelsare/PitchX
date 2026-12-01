package com.pitchx.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons

enum class BentoSparklineStyle { BARS, WAVE, DOTS, PULSE }

data class BentoNavTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun BentoHeroCard(
    eyebrow: String,
    heroTitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val brush = Brush.linearGradient(
        listOf(PitchXColors.PitchXMeshEmerald, PitchXColors.PitchXMeshTeal, PitchXColors.PitchXMeshEnd)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(brush)
            .border(1.dp, PitchXColors.PitchXHairlineBorder, RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        HeroTopRow(icon)
        HeroBottomRow(eyebrow, heroTitle)
    }
}

@Composable
private fun HeroTopRow(icon: ImageVector) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(40.dp).background(Color(0x28FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(22.dp))
        }
        Box(
            modifier = Modifier.size(40.dp).background(Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(PitchXIcons.ArrowUpRight, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HeroBottomRow(eyebrow: String, heroTitle: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(eyebrow, color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(heroTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        }
        FiveDotScale()
    }
}

@Composable
private fun FiveDotScale() {
    val sizes = listOf(4.dp, 5.dp, 6.dp, 7.dp, 8.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        sizes.forEachIndexed { idx, sz ->
            val color = if (idx == 4) PitchXColors.PitchXVoltGreen else Color(0x55FFFFFF)
            Box(modifier = Modifier.size(sz).background(color, CircleShape))
        }
    }
}

@Composable
fun BentoStatTile(
    titleLine1: String,
    titleLine2: String,
    value: String,
    icon: ImageVector,
    sparkline: BentoSparklineStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Surface(
        color = PitchXColors.PitchXCardSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatTileHeader(icon, titleLine1, titleLine2)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(value, color = PitchXColors.PitchXVoltGreen, style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                BentoSparkline(sparkline)
            }
        }
    }
}

@Composable
private fun StatTileHeader(icon: ImageVector, line1: String, line2: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(38.dp).background(PitchXColors.PitchXCardElevated, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(line1, color = PitchXColors.PitchXTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line2, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(PitchXIcons.ChevronRight, contentDescription = null, tint = PitchXColors.PitchXTextSecondary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun BentoSparkline(style: BentoSparklineStyle) {
    when (style) {
        BentoSparklineStyle.BARS -> SparklineBars()
        BentoSparklineStyle.DOTS -> SparklineDots()
        BentoSparklineStyle.WAVE -> SparklineCanvas(wave = true)
        BentoSparklineStyle.PULSE -> SparklineCanvas(wave = false)
    }
}

@Composable
private fun SparklineBars() {
    val active = PitchXColors.PitchXVoltGreen
    val inactive = PitchXColors.PitchXSparkInactive
    val heights = listOf(10.dp, 16.dp, 12.dp, 22.dp, 15.dp)
    Row(modifier = Modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEachIndexed { idx, h ->
            Box(modifier = Modifier.width(5.dp).height(h).clip(RoundedCornerShape(2.dp)).background(if (idx == 3) active else inactive))
        }
    }
}

@Composable
private fun SparklineDots() {
    val activeColor = PitchXColors.PitchXVoltGreen
    val inactiveColor = PitchXColors.PitchXSparkInactive
    Column(modifier = Modifier.size(width = 41.dp, height = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0..4) {
                    val active = (row == 1 && col >= 2) || (row == 0 && col == 4)
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (active) activeColor else inactiveColor))
                }
            }
        }
    }
}

@Composable
private fun SparklineCanvas(wave: Boolean) {
    val active = PitchXColors.PitchXVoltGreen
    Canvas(modifier = Modifier.size(width = 44.dp, height = 20.dp)) {
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            if (wave) {
                moveTo(0f, size.height * 0.72f)
                cubicTo(size.width * 0.3f, size.height * 0.1f, size.width * 0.65f, size.height * 0.9f, size.width, size.height * 0.22f)
            } else {
                moveTo(0f, size.height * 0.65f); lineTo(size.width * 0.3f, size.height * 0.65f)
                lineTo(size.width * 0.45f, size.height * 0.15f); lineTo(size.width * 0.65f, size.height * 0.85f)
                lineTo(size.width * 0.8f, size.height * 0.4f); lineTo(size.width, size.height * 0.4f)
            }
        }
        drawPath(path, active, style = stroke)
    }
}

@Composable
fun BentoWideActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentVolt: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = PitchXColors.PitchXCardSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(44.dp).background(PitchXColors.PitchXCardElevated, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
                Text(subtitle, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val btnBg = if (accentVolt) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextPrimary
            val arrowTint = if (accentVolt) Color.Black else PitchXColors.PitchXOledBlack
            Box(modifier = Modifier.size(40.dp).background(btnBg, CircleShape), contentAlignment = Alignment.Center) {
                Icon(PitchXIcons.ArrowUpRight, contentDescription = null, tint = arrowTint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FloatingPillNavBar(
    tabs: List<BentoNavTab>,
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Surface(
            color = PitchXColors.PitchXNavBarSurface,
            shape = RoundedCornerShape(34.dp),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, PitchXColors.PitchXNavBarBorder),
            modifier = Modifier.fillMaxWidth().height(68.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { tab ->
                    FloatingPillItem(tab, selected = currentRoute == tab.route, onClick = { onSelectRoute(tab.route) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FloatingPillItem(tab: BentoNavTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val bg = if (selected) PitchXColors.PitchXCardElevated else Color.Transparent
    val tint = if (selected) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextSecondary
    Column(
        modifier = modifier.fillMaxHeight().clip(RoundedCornerShape(28.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(tab.label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Box(modifier = Modifier.size(4.dp).background(if (selected) PitchXColors.PitchXVoltGreen else Color.Transparent, CircleShape))
    }
}
