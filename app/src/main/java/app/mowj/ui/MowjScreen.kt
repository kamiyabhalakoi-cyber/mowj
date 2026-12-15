package app.mowj.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mowj.data.ServerNode
import app.mowj.ui.components.GlassSurface
import app.mowj.ui.components.LiquidBackdrop
import app.mowj.ui.components.LiquidOrb
import app.mowj.ui.components.TapRing
import app.mowj.ui.components.Waveform
import app.mowj.ui.components.WavyEdge
import app.mowj.ui.theme.Accent
import app.mowj.ui.theme.LocalMowj
import app.mowj.ui.theme.MowjFont
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt

@Composable
fun MowjScreen(vm: MowjViewModel) {
    val state by vm.ui.collectAsStateWithLifecycle()
    val p = LocalMowj.current
    val scroll = rememberScrollState()

    Box(
        Modifier
            .fillMaxSize()
            .background(p.bgA)
    ) {
        LiquidBackdrop(Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Header(
                dark = state.dark,
                onToggleTheme = vm::toggleTheme
            )

            StatusPill(state.state)

            OrbBlock(
                state = state.state,
                onTap = vm::toggleConnection
            )

            WaveBlock(state.state)

            StatsRow(state)

            ServerCard(
                servers = state.servers,
                selectedId = state.selectedServerId,
                onSelect = vm::selectServer
            )

            QuotaCard(state)

            BottomNav()

            AccentRow(
                current = state.accent,
                onPick = vm::setAccent
            )

            state.error?.let { err ->
                Text(
                    text = err,
                    color = p.third,
                    fontFamily = MowjFont,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.clearError() }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

/* ------------------------------- header ------------------------------- */

@Composable
private fun Header(dark: Boolean, onToggleTheme: () -> Unit) {
    val p = LocalMowj.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(15.dp, 19.dp, 14.dp, 18.dp))
                .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom))),
            contentAlignment = Alignment.Center
        ) {
            WaveGlyph()
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "مَوج", fontFamily = MowjFont, fontWeight = FontWeight.Bold,
                fontSize = 17.sp, color = p.ink
            )
            Text(
                "شبکهٔ آزاد", fontFamily = MowjFont, fontSize = 10.5.sp, color = p.ink3
            )
        }
        Spacer(Modifier.weight(1f))
        IconChip(onClick = onToggleTheme) {
            if (dark) SunIcon(p.ink2) else MoonIcon(p.ink2)
        }
        Spacer(Modifier.width(8.dp))
        IconChip(onClick = {}) { SlidersIcon(p.ink2) }
    }
}

@Composable
private fun IconChip(onClick: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalMowj.current
    val inter = remember { MutableInteractionSource() }
    val pressed by inter.collectIsPressedAsState()
    val scale by animateDpAsState(if (pressed) 36.dp else 40.dp, label = "chip")

    Box(
        Modifier
            .size(scale)
            .clip(RoundedCornerShape(15.dp, 19.dp, 14.dp, 18.dp))
            .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
            .clickable(interactionSource = inter, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/* ----------------------------- status pill ---------------------------- */

@Composable
private fun StatusPill(state: VpnState) {
    val p = LocalMowj.current
    val label = when (state) {
        VpnState.OFFLINE -> "متصل نیست"
        VpnState.CONNECTING -> "در حال اتصال"
        VpnState.ONLINE -> "متصل • تونل امن"
    }
    val tint = when (state) {
        VpnState.OFFLINE -> p.ink3
        VpnState.CONNECTING -> p.second
        VpnState.ONLINE -> p.primary
    }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state != VpnState.OFFLINE) {
            while (true) {
                pulse.snapTo(0f)
                pulse.animateTo(1f, tween(2_400, easing = LinearEasing))
            }
        } else pulse.snapTo(0f)
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
            .padding(horizontal = 15.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (pulse.value > 0f) {
                Box(
                    Modifier
                        .size((7 + 10 * pulse.value).dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.25f * (1f - pulse.value)))
                )
            }
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(label, fontFamily = MowjFont, fontSize = 12.sp, color = tint, fontWeight = FontWeight.Medium)
    }
    }
}

/* -------------------------------- orb -------------------------------- */

@Composable
private fun OrbBlock(state: VpnState, onTap: () -> Unit) {
    val p = LocalMowj.current
    val idx = when (state) {
        VpnState.OFFLINE -> 0
        VpnState.CONNECTING -> 1
        VpnState.ONLINE -> 2
    }
    val scale = remember { Animatable(1f) }
    val ripple = remember { Animatable(0f) }
    var taps by remember { mutableIntStateOf(0) }

    LaunchedEffect(taps) {
        if (taps > 0) {
            scale.snapTo(0.95f)
            scale.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 420f))
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(1_100, easing = LinearEasing))
        }
    }

    val title = when (state) {
        VpnState.OFFLINE -> "اتصال"
        VpnState.CONNECTING -> "اتصال…"
        VpnState.ONLINE -> "قطع"
    }
    val sub = when (state) {
        VpnState.OFFLINE -> "یک لمس تا آزادی"
        VpnState.CONNECTING -> "در حال برقراری تونل"
        VpnState.ONLINE -> "تونل امن فعال است"
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(238.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    taps++
                    onTap()
                },
            contentAlignment = Alignment.Center
        ) {
            LiquidOrb(state = idx, modifier = Modifier.fillMaxSize())
            TapRing(progress = ripple.value, color = p.primaryHigh, modifier = Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    title,
                    fontFamily = MowjFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    color = Color.White
                )
                Text(
                    sub,
                    fontFamily = MowjFont,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}

/* -------------------------------- wave -------------------------------- */

@Composable
private fun WaveBlock(state: VpnState) {
    val p = LocalMowj.current
    val idx = when (state) {
        VpnState.OFFLINE -> 0
        VpnState.CONNECTING -> 1
        VpnState.ONLINE -> 2
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ترافیک لحظه‌ای", fontFamily = MowjFont, fontSize = 10.sp, color = p.ink3)
            Text(
                when (state) {
                    VpnState.OFFLINE -> "بی‌حرکت"
                    VpnState.CONNECTING -> "همگام‌سازی"
                    VpnState.ONLINE -> "زنده"
                },
                fontFamily = MowjFont, fontSize = 10.sp, color = p.ink3
            )
        }
        Waveform(state = idx, modifier = Modifier
            .fillMaxWidth()
            .height(64.dp))
    }
}

/* ------------------------------- stats -------------------------------- */

@Composable
private fun StatsRow(state: UiState) {
    val p = LocalMowj.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        StatCard(
            Modifier.weight(1f),
            label = "پینگ",
            value = if (state.state == VpnState.OFFLINE) "—" else "${state.pingMs}",
            unit = "ms",
            tint = p.primary
        )
        StatCard(
            Modifier.weight(1f),
            label = "دانلود",
            value = if (state.state == VpnState.OFFLINE) "—"
            else String.format(Locale.US, "%.1f", state.downMbps),
            unit = "MB/s",
            tint = p.second
        )
        StatCard(
            Modifier.weight(1f),
            label = "آپلود",
            value = if (state.state == VpnState.OFFLINE) "—"
            else String.format(Locale.US, "%.1f", state.upMbps),
            unit = "MB/s",
            tint = p.third
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    label: String,
    value: String,
    unit: String,
    tint: Color
) {
    val p = LocalMowj.current
    GlassSurface(modifier = modifier, radius = 18.dp) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(tint)
                )
                Spacer(Modifier.width(5.dp))
                Text(label, fontFamily = MowjFont, fontSize = 10.sp, color = p.ink3)
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value, fontFamily = MowjFont, fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp, color = p.ink
                )
                Spacer(Modifier.width(2.dp))
                Text(unit, fontFamily = MowjFont, fontSize = 9.sp, color = p.ink3)
            }
        }
    }
}

/* ---------------------------- server picker --------------------------- */

@Composable
private fun ServerCard(
    servers: List<ServerNode>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    val p = LocalMowj.current
    var open by remember { mutableStateOf(false) }
    val selected = servers.firstOrNull { it.id == selectedId }

    GlassSurface(Modifier.fillMaxWidth(), radius = 22.dp) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { open = !open }
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(14.dp, 17.dp, 13.dp, 16.dp))
                        .background(Brush.linearGradient(listOf(p.primaryLow, p.primary))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        selected?.countryCode ?: "··",
                        fontFamily = MowjFont, fontWeight = FontWeight.Bold,
                        fontSize = 11.sp, color = Color.White
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("سرور انتخابی", fontFamily = MowjFont, fontSize = 11.sp, color = p.ink3)
                    Text(
                        selected?.let { "${it.city} • ${it.country}" } ?: "در حال بارگذاری",
                        fontFamily = MowjFont, fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp, color = p.ink, maxLines = 1
                    )
                }
                SignalBars(selected?.loadPercent ?: 0)
                Spacer(Modifier.width(4.dp))
                Box(Modifier.rotate(if (open) 180f else 0f)) { ChevronIcon(p.ink3) }
            }

            AnimatedVisibility(
                visible = open,
                enter = expandVertically(tween(320)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(240)) + fadeOut(tween(160))
            ) {
                Column {
                    servers.forEach { s ->
                        ServerRow(
                            node = s,
                            selected = s.id == selectedId,
                            onClick = {
                                onSelect(s.id)
                                open = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerRow(node: ServerNode, selected: Boolean, onClick: () -> Unit) {
    val p = LocalMowj.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (selected) Brush.linearGradient(listOf(p.primaryLow, p.primary))
                    else Brush.verticalGradient(listOf(p.glassTop, p.glassBottom))
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                node.countryCode, fontFamily = MowjFont, fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else p.ink2
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "${node.city} • ${node.country}",
            fontFamily = MowjFont, fontSize = 12.5.sp,
            color = if (selected) p.primary else p.ink2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${node.latencyMs}ms",
            fontFamily = MowjFont, fontSize = 10.5.sp,
            color = if (selected) p.primary else p.ink3
        )
    }
}

@Composable
private fun SignalBars(loadPercent: Int) {
    val p = LocalMowj.current
    Row(
        Modifier.height(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        val heights = listOf(5, 9, 13, 16)
        heights.forEachIndexed { i, h ->
            val active = loadPercent > i * 25
            Box(
                Modifier
                    .width(3.dp)
                    .height(h.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.primary.copy(alpha = if (active) 0.35f + i * 0.18f else 0.15f))
            )
        }
    }
}

/* -------------------------------- quota ------------------------------- */

@Composable
private fun QuotaCard(state: UiState) {
    val p = LocalMowj.current
    val quota = if (state.quotaBytes > 0) state.quotaBytes else 10L * 1024 * 1024 * 1024
    val ratio = (state.usedBytes.toFloat() / quota).coerceIn(0f, 1f)

    GlassSurface(Modifier.fillMaxWidth(), radius = 20.dp) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("مصرف امروز", fontFamily = MowjFont, fontSize = 11.sp, color = p.ink3)
                Text(
                    "${fmtBytes(state.usedBytes)} از ${fmtBytes(quota)}",
                    fontFamily = MowjFont, fontSize = 11.sp, color = p.ink2
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(p.ink3.copy(alpha = 0.15f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(p.primaryLow, p.primaryHigh, p.second)))
                )
            }
        }
    }
}

private fun fmtBytes(b: Long): String {
    if (b <= 0) return "0 MB"
    val gb = b / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1) return String.format(Locale.US, "%.2f GB", gb)
    return String.format(Locale.US, "%.0f MB", b / (1024.0 * 1024.0))
}

/* ------------------------------ bottom nav ---------------------------- */

@Composable
private fun BottomNav() {
    val p = LocalMowj.current
    var selected by remember { mutableIntStateOf(0) }
    val labels = listOf("خانه", "سرورها", "آمار", "تنظیمات")
    val phase = rememberWavePhaseFor(9_000)
    val animPos = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        animPos.animateTo(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = 300f))
    }

    GlassSurface(Modifier.fillMaxWidth(), radius = 26.dp) {
        BoxWithConstraints(Modifier.padding(6.dp)) {
            val itemW = maxWidth / 4
            Box(
                Modifier
                    .offset(x = itemW * animPos.value)
                    .width(itemW)
                    .height(52.dp)
            ) {
                WavyEdge(phase = phase, selected = true, modifier = Modifier.fillMaxSize(), amplitudeDp = 1.8f)
            }
            Row(Modifier.fillMaxWidth()) {
                labels.forEachIndexed { i, label ->
                    Column(
                        Modifier
                            .width(itemW)
                            .height(52.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { selected = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        NavIcon(i, if (i == selected) p.primary else p.ink3)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            label, fontFamily = MowjFont, fontSize = 9.5.sp,
                            color = if (i == selected) p.primary else p.ink3,
                            fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberWavePhaseFor(period: Int): Float =
    app.mowj.ui.components.rememberWavePhase(period, "nav")

/* ----------------------------- accent row ----------------------------- */

@Composable
private fun AccentRow(current: Accent, onPick: (Accent) -> Unit) {
    val p = LocalMowj.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("رنگ شاد", fontFamily = MowjFont, fontSize = 10.sp, color = p.ink3)
        Spacer(Modifier.width(10.dp))
        Accent.entries.forEach { a ->
            val tint = remember(a, p) { accentSwatch(a, p.isDark) }
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (a == current) 20.dp else 18.dp)
                    .clip(CircleShape)
                    .background(tint)
                    .clickable { onPick(a) },
                contentAlignment = Alignment.Center
            ) {
                if (a == current) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f))
                    )
                }
            }
        }
    }
}

private fun accentSwatch(a: Accent, dark: Boolean): Color {
    val shift = a.hue - 168f
    val hsv = floatArrayOf(((168f + shift) % 360f + 360f) % 360f, 0.78f, if (dark) 0.85f else 0.62f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
