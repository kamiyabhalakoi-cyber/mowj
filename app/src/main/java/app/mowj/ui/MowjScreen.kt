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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mowj.config.Profile
import app.mowj.config.RoutingMode
import app.mowj.config.formatBytes
import app.mowj.ui.components.GlassSurface
import app.mowj.ui.components.LiquidBackdrop
import app.mowj.ui.components.LiquidOrb
import app.mowj.ui.components.TapRing
import app.mowj.ui.components.Waveform
import app.mowj.ui.theme.Accent
import app.mowj.ui.theme.LocalMowj
import app.mowj.ui.theme.MowjFont
import kotlin.math.PI
import kotlin.math.roundToInt

@Composable
fun MowjScreen(vm: MowjViewModel, requestConsent: () -> Unit) {
    val state by vm.ui.collectAsStateWithLifecycle()
    val p = LocalMowj.current
    val scroll = rememberScrollState()
    var tab by remember { mutableIntStateOf(0) }

    // refresh the traffic counters once a second while the tunnel is up
    LaunchedEffect(state.state) {
        if (state.state == VpnState.ONLINE) {
            while (true) {
                vm.tickStats()
                kotlinx.coroutines.delay(1_000)
            }
        }
    }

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
                onToggleTheme = vm::toggleTheme,
                onOpenConfigs = { vm.showConfigs(true) },
                profileCount = state.profiles.size
            )

            StatusPill(state.state)

            OrbBlock(
                state = state.state,
                onTap = {
                    if (state.state == VpnState.OFFLINE) {
                        if (state.profiles.isEmpty()) vm.showConfigs(true)
                        else requestConsent()
                    } else {
                        vm.toggleConnection()
                    }
                }
            )

            WaveBlock(state.state)

            StatsRow(state)

            ActiveProfileCard(
                active = state.active,
                count = state.profiles.size,
                onOpen = { vm.showConfigs(true) }
            )

            RoutingCard(
                mode = state.routingMode,
                bypassPrivate = state.bypassPrivate,
                onMode = vm::setRouting,
                onBypass = vm::setBypassPrivate
            )

            BottomNav(tab = tab, onTab = { tab = it })

            if (tab == 0) {
                AccentRow(
                    current = state.accent,
                    onPick = vm::setAccent
                )
            } else if (tab == 1) {
                // configs tab: the drawer already holds everything, so this
                // just offers a direct way in
                GlassSurface(Modifier.fillMaxWidth(), radius = 20.dp) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "کانفیگ‌ها",
                            fontFamily = MowjFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${state.profiles.size} نود · ${state.subscriptions.size} اشتراک",
                            fontFamily = MowjFont,
                            fontSize = 10.5.sp,
                            color = p.ink3
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.primary.copy(alpha = 0.14f))
                                .clickable { vm.showConfigs(true) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "مدیریت کانفیگ‌ها",
                                fontFamily = MowjFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.primary
                            )
                        }
                    }
                }
            } else {
                SettingsCard(
                    dark = state.dark,
                    onToggleTheme = vm::toggleTheme,
                    routingMode = state.routingMode,
                    bypassPrivate = state.bypassPrivate,
                    onBypass = vm::setBypassPrivate
                )
            }

            state.note?.let { msg ->
                Text(
                    text = msg,
                    color = p.primary,
                    fontFamily = MowjFont,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.clearMessages() }
                        .padding(vertical = 4.dp)
                )
            }

            state.error?.let { err ->
                Text(
                    text = err,
                    color = p.third,
                    fontFamily = MowjFont,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.clearMessages() }
                        .padding(vertical = 4.dp)
                )
            }
        }

        // the config drawer sits above everything
        AnimatedVisibility(
            visible = state.showConfigs,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            ConfigSheet(
                profiles = state.profiles,
                subscriptions = state.subscriptions,
                activeId = state.activeId,
                busy = state.busy,
                error = state.error.orEmpty(),
                onDismiss = { vm.showConfigs(false) },
                onImportText = vm::importText,
                onImportSub = vm::importSubscription,
                onSelect = vm::selectProfile,
                onDeleteProfile = vm::deleteProfile,
                onDeleteSub = vm::deleteSubscription,
                onRefreshSub = vm::refreshSubscription
            )
        }
    }
}

/* ------------------------------- header ------------------------------- */

@Composable
private fun Header(
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenConfigs: () -> Unit,
    profileCount: Int
) {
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
                if (profileCount == 0) "هنوز کانفیگی نیست"
                else "$profileCount کانفیگ آماده",
                fontFamily = MowjFont, fontSize = 10.5.sp, color = p.ink3
            )
        }
        Spacer(Modifier.weight(1f))
        IconChip(onClick = onToggleTheme) {
            if (dark) SunIcon(p.ink2) else MoonIcon(p.ink2)
        }
        Spacer(Modifier.width(8.dp))
        IconChip(onClick = onOpenConfigs) { SlidersIcon(p.ink2) }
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
            Text(
                label,
                fontFamily = MowjFont,
                fontSize = 12.sp,
                color = tint,
                fontWeight = FontWeight.Medium
            )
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
        Waveform(
            state = idx,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        )
    }
}

/* ------------------------------- stats -------------------------------- */

@Composable
private fun StatsRow(state: UiState) {
    val p = LocalMowj.current
    val online = state.state != VpnState.OFFLINE
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        StatCard(
            Modifier.weight(1f),
            label = "پینگ",
            value = if (!online) "—" else "${state.pingMs}",
            unit = "ms",
            tint = p.primary
        )
        StatCard(
            Modifier.weight(1f),
            label = "دریافت",
            value = if (!online) "—" else formatBytes(state.downBytes),
            unit = "",
            tint = p.second
        )
        StatCard(
            Modifier.weight(1f),
            label = "ارسال",
            value = if (!online) "—" else formatBytes(state.upBytes),
            unit = "",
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
                    fontSize = 13.sp, color = p.ink, maxLines = 1
                )
                if (unit.isNotBlank()) {
                    Spacer(Modifier.width(2.dp))
                    Text(unit, fontFamily = MowjFont, fontSize = 9.sp, color = p.ink3)
                }
            }
        }
    }
}

/* --------------------------- active profile ---------------------------- */

@Composable
private fun ActiveProfileCard(active: Profile?, count: Int, onOpen: () -> Unit) {
    val p = LocalMowj.current
    GlassSurface(Modifier.fillMaxWidth(), radius = 22.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(p.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                SlidersIcon(p.primary)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    active?.name?.ifBlank { active.host } ?: "کانفیگی انتخاب نشده",
                    fontFamily = MowjFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.ink,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (active == null) "برای افزودن لمس کنید"
                    else "${active.summary} · ${active.endpoint}",
                    fontFamily = MowjFont,
                    fontSize = 10.5.sp,
                    color = p.ink3,
                    maxLines = 1
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(p.primary.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    if (count == 0) "افزودن" else "$count",
                    fontFamily = MowjFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.primary
                )
            }
        }
    }
}

/* ------------------------------- routing ------------------------------- */

@Composable
private fun RoutingCard(
    mode: RoutingMode,
    bypassPrivate: Boolean,
    onMode: (RoutingMode) -> Unit,
    onBypass: (Boolean) -> Unit
) {
    val p = LocalMowj.current
    var open by remember { mutableStateOf(false) }

    GlassSurface(Modifier.fillMaxWidth(), radius = 22.dp) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { open = !open }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "مسیر عبور ترافیک",
                        fontFamily = MowjFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.ink
                    )
                    Text(
                        mode.label + if (bypassPrivate) " · ایران مستقیم" else "",
                        fontFamily = MowjFont,
                        fontSize = 10.5.sp,
                        color = p.ink3,
                        maxLines = 1
                    )
                }
                Box(
                    Modifier
                        .rotate(if (open) 180f else 0f)
                        .size(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌄", color = p.ink3, fontSize = 14.sp)
                }
            }

            AnimatedVisibility(
                visible = open,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    RoutingMode.entries.forEach { m ->
                        val sel = m == mode
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) p.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { onMode(m) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) p.primary else p.ink3.copy(alpha = 0.4f))
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                m.label,
                                fontFamily = MowjFont,
                                fontSize = 12.sp,
                                color = if (sel) p.ink else p.ink2
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onBypass(!bypassPrivate) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(34.dp, 20.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (bypassPrivate) p.primary.copy(alpha = 0.85f) else p.ink3.copy(alpha = 0.3f)),
                            contentAlignment = if (bypassPrivate) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(
                                Modifier
                                    .padding(horizontal = 2.5.dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text(
                                "سایت‌های ایران مستقیم",
                                fontFamily = MowjFont,
                                fontSize = 12.sp,
                                color = p.ink2
                            )
                            Text(
                                "domain:ir و geoip:ir از تانل رد شوند",
                                fontFamily = MowjFont,
                                fontSize = 9.5.sp,
                                color = p.ink3
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/* ------------------------------- bottom nav ---------------------------- */

@Composable
private fun BottomNav(tab: Int, onTab: (Int) -> Unit) {
    val p = LocalMowj.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        listOf("سرعت", "کانفیگ", "تنظیمات").forEachIndexed { i, label ->
            val sel = i == tab
            GlassSurface(Modifier.weight(1f), radius = 16.dp) {
                Text(
                    label,
                    fontFamily = MowjFont,
                    fontSize = 11.sp,
                    color = if (sel) p.primary else p.ink3,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTab(i) }
                        .padding(vertical = 11.dp)
                )
            }
        }
    }
}

/* ------------------------------- settings ------------------------------- */

@Composable
private fun SettingsCard(
    dark: Boolean,
    onToggleTheme: () -> Unit,
    routingMode: RoutingMode,
    bypassPrivate: Boolean,
    onBypass: (Boolean) -> Unit
) {
    val p = LocalMowj.current
    GlassSurface(Modifier.fillMaxWidth(), radius = 20.dp) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "تنظیمات",
                fontFamily = MowjFont,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.ink
            )
            Spacer(Modifier.height(10.dp))

            // theme
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleTheme
                    )
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (dark) "تم تیره" else "تم روشن",
                    fontFamily = MowjFont,
                    fontSize = 12.sp,
                    color = p.ink2,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(34.dp, 20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (dark) p.primary.copy(alpha = 0.85f) else p.ink3.copy(alpha = 0.3f)),
                    contentAlignment = if (dark) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(
                        Modifier
                            .padding(horizontal = 2.5.dp)
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }

            // iran bypass
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onBypass(!bypassPrivate) }
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "سایت‌های ایران مستقیم",
                        fontFamily = MowjFont,
                        fontSize = 12.sp,
                        color = p.ink2
                    )
                    Text(
                        routingMode.label,
                        fontFamily = MowjFont,
                        fontSize = 9.5.sp,
                        color = p.ink3
                    )
                }
                Box(
                    Modifier
                        .size(34.dp, 20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (bypassPrivate) p.primary.copy(alpha = 0.85f) else p.ink3.copy(alpha = 0.3f)),
                    contentAlignment = if (bypassPrivate) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(
                        Modifier
                            .padding(horizontal = 2.5.dp)
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                "مَوج ۱.۱.۰ · هستهٔ Xray 26.11.9",
                fontFamily = MowjFont,
                fontSize = 9.5.sp,
                color = p.ink3
            )
        }
    }
}

/* ------------------------------- accents ------------------------------- */

@Composable
private fun AccentRow(current: Accent, onPick: (Accent) -> Unit) {
    val p = LocalMowj.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        Accent.entries.forEach { a ->
            val sel = a == current
            val tint = when (a) {
                Accent.TEAL -> Color(0xFF0FA98B)
                Accent.LIME -> Color(0xFF6FB918)
                Accent.MANGO -> Color(0xFFF0951B)
                Accent.MAGENTA -> Color(0xFFE7478F)
                Accent.BLUE -> Color(0xFF2E7BE8)
            }
            Box(
                Modifier
                    .size(if (sel) 26.dp else 22.dp)
                    .clip(CircleShape)
                    .background(tint)
                    .border(
                        width = if (sel) 2.dp else 0.dp,
                        color = if (sel) p.glassLine else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onPick(a) }
            )
        }
    }
}

