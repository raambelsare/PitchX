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
            modifier = Modifier.size(38.dp).background(Color(0x28FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(20.dp))
        }
        Box(
            modifier = Modifier.size(38.dp).background(Color.White, CircleShape),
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
            Text(heroTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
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
                Text(value, color = PitchXColors.PitchXVoltGreen, style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"))
                BentoSparkline(sparkline, Modifier.size(width = 48.dp, height = 22.dp))
            }
        }
    }
}

@Composable
private fun StatTileHeader(icon: ImageVector, line1: String, line2: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(36.dp).background(PitchXColors.PitchXCardElevated, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(line1, color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(line2, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, maxLines = 1)
        }
        Icon(PitchXIcons.ChevronRight, contentDescription = null, tint = PitchXColors.PitchXTextSecondary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun BentoSparkline(style: BentoSparklineStyle, modifier: Modifier) {
    val active = PitchXColors.PitchXVoltGreen
    val inactive = PitchXColors.PitchXSparkInactive
    Canvas(modifier = modifier) {
        when (style) {
            BentoSparklineStyle.BARS -> drawMiniBars(active, inactive)
            BentoSparklineStyle.WAVE -> drawSmoothWave(active)
            BentoSparklineStyle.DOTS -> drawDotMatrix(active, inactive)
            BentoSparklineStyle.PULSE -> drawPulseCurve(active)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniBars(active: Color, inactive: Color) {
    val heights = listOf(0.45f, 0.75f, 0.55f, 1.0f, 0.7f)
    val barW = size.width / 8f
    heights.forEachIndexed { idx, frac ->
        val h = size.height * frac
        val x = idx * (barW * 1.6f)
        val c = if (idx == 3) active else inactive
        drawRoundRect(c, Offset(x, size.height - h), Size(barW, h), CornerRadius(3f, 3f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothWave(active: Color) {
    val path = Path().apply {
        moveTo(0f, size.height * 0.7f)
        cubicTo(size.width * 0.3f, size.height * 0.1f, size.width * 0.6f, size.height * 0.9f, size.width, size.height * 0.25f)
    }
    drawPath(path, active, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDotMatrix(activeColor: Color, inactiveColor: Color) {
    for (row in 0..1) {
        for (col in 0..4) {
            val active = (row == 1 && col >= 2) || (row == 0 && col == 4)
            drawCircle(
                color = if (active) activeColor else inactiveColor,
                radius = 3f,
                center = Offset(4f + col * 9.5f, 6f + row * 10f)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPulseCurve(active: Color) {
    val path = Path().apply {
        moveTo(0f, size.height * 0.65f)
        lineTo(size.width * 0.3f, size.height * 0.65f)
        lineTo(size.width * 0.45f, size.height * 0.15f)
        lineTo(size.width * 0.65f, size.height * 0.85f)
        lineTo(size.width * 0.8f, size.height * 0.4f)
        lineTo(size.width, size.height * 0.4f)
    }
    drawPath(path, active, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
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
            Box(modifier = Modifier.size(42.dp).background(PitchXColors.PitchXCardElevated, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                Text(subtitle, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val btnBg = if (accentVolt) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextPrimary
            val arrowTint = if (accentVolt) Color.Black else PitchXColors.PitchXOledBlack
            Box(modifier = Modifier.size(38.dp).background(btnBg, CircleShape), contentAlignment = Alignment.Center) {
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
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, PitchXColors.PitchXNavBarBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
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
        modifier = modifier.clip(RoundedCornerShape(26.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(20.dp))
        Text(tab.label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Box(modifier = Modifier.size(4.dp).background(if (selected) PitchXColors.PitchXVoltGreen else Color.Transparent, CircleShape))
    }
}
