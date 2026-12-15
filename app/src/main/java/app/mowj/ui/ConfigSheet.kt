package app.mowj.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mowj.config.Profile
import app.mowj.config.Subscription
import app.mowj.ui.components.WavyEdge
import app.mowj.ui.components.rememberWavePhase
import app.mowj.ui.theme.LocalMowj
import app.mowj.ui.theme.MowjFont
import app.mowj.ui.theme.MowjPalette
import kotlinx.coroutines.launch

/**
 * The "manage configs" surface: paste a link, import a subscription,
 * pick a profile, delete things. Same liquid-glass vocabulary as the home
 * screen so it doesn't feel bolted on.
 */
@Composable
fun ConfigSheet(
    profiles: List<Profile>,
    subscriptions: List<Subscription>,
    activeId: String,
    busy: Boolean,
    error: String,
    onDismiss: () -> Unit,
    onImportText: (String) -> Unit,
    onImportSub: (String) -> Unit,
    onSelect: (Profile) -> Unit,
    onDeleteProfile: (Profile) -> Unit,
    onDeleteSub: (String) -> Unit,
    onRefreshSub: (Subscription) -> Unit
) {
    val p = LocalMowj.current
    var tab by remember { mutableStateOf(0) }
    var input by remember { mutableStateOf("") }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 740.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(p.bgA)
                .border(
                    width = 1.dp,
                    color = p.glassLine,
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(44.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.ink3.copy(alpha = 0.35f))
            )
            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "کانفیگ‌ها",
                    fontFamily = MowjFont,
                    color = p.ink,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Pill("${profiles.size}", p)
            }
            Spacer(Modifier.height(14.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.glassSoft)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("افزودن", "اشتراک‌ها (${subscriptions.size})").forEachIndexed { i, label ->
                    val on = tab == i
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (on) p.glassTop else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { tab = i }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontFamily = MowjFont,
                            color = if (on) p.ink else p.ink3,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            if (error.isNotBlank()) {
                NoteBox(error, true, p)
                Spacer(Modifier.height(10.dp))
            }

            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                if (tab == 0) {
                    GlassCard(p) {
                        Text(
                            "افزودن از لینک",
                            fontFamily = MowjFont,
                            color = p.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "vless://  vmess://  trojan://  ss://\nمی‌توانید چند لینک را یک‌جا بچسبانید، یا آدرس اشتراک بگذارید.",
                            fontFamily = MowjFont,
                            color = p.ink3,
                            fontSize = 11.sp,
                            lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))

                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 170.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.glassTop)
                                .border(1.dp, p.glassLine, RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            if (input.isBlank()) {
                                Text(
                                    "لینک را اینجا بچسبانید…",
                                    fontFamily = MowjFont,
                                    color = p.ink3,
                                    fontSize = 12.sp
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = { input = it },
                                textStyle = TextStyle(
                                    color = p.ink,
                                    fontFamily = MowjFont,
                                    fontSize = 12.sp,
                                                    lineHeight = 18.sp
                                ),
                                cursorBrush = SolidColor(p.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WaveCta(
                                label = if (busy) "در حال افزودن…" else "افزودن",
                                enabled = input.isNotBlank() && !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                val txt = input.trim()
                                if (looksLikeUrl(txt) && !looksLikeShareLink(txt)) onImportSub(txt)
                                else onImportText(txt)
                                input = ""
                            }
                            GhostButton("پاک کردن", p) { input = "" }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (profiles.isEmpty()) {
                        EmptyState(p)
                    } else {
                        Text(
                            "پروفایل‌های شما",
                            fontFamily = MowjFont,
                            color = p.ink3,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                        )
                        profiles.forEach { prof ->
                            ProfileRow(prof, prof.id == activeId, p, onSelect, onDeleteProfile)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                } else {
                    GlassCard(p) {
                        Text(
                            "افزودن اشتراک",
                            fontFamily = MowjFont,
                            color = p.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "آدرس اشتراک (http یا https). سهمیهٔ پنل با هدر subscription-userinfo خوانده می‌شود.",
                            fontFamily = MowjFont,
                            color = p.ink3,
                            fontSize = 11.sp,
                            lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(p.glassTop)
                                    .border(1.dp, p.glassLine, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                if (input.isBlank()) {
                                    Text(
                                        "https://panel.example/sub/xxxx",
                                        fontFamily = MowjFont,
                                        color = p.ink3,
                                        fontSize = 12.sp
                                    )
                                }
                                BasicTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    textStyle = TextStyle(
                                        color = p.ink,
                                        fontFamily = MowjFont,
                                        fontSize = 12.sp,
                                                        ),
                                    cursorBrush = SolidColor(p.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            WaveCta(
                                label = if (busy) "…" else "افزودن",
                                enabled = input.isNotBlank() && !busy,
                                compact = true
                            ) {
                                onImportSub(input.trim())
                                input = ""
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (subscriptions.isEmpty()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(p.glassSoft)
                                .padding(vertical = 26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "هنوز اشتراکی اضافه نشده",
                                fontFamily = MowjFont,
                                color = p.ink3,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        subscriptions.forEach { sub ->
                            SubscriptionRow(sub, p, onRefreshSub, onDeleteSub)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: Profile,
    selected: Boolean,
    palette: MowjPalette,
    onSelect: (Profile) -> Unit,
    onDelete: (Profile) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) palette.primary.copy(alpha = 0.12f) else palette.glassSoft)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary.copy(alpha = 0.65f) else palette.glassLine,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onSelect(profile) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) palette.primary else Color.Transparent)
                .border(
                    1.5.dp,
                    if (selected) palette.primary else palette.ink3,
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                profile.name.ifBlank { profile.host },
                fontFamily = MowjFont,
                color = palette.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${profile.summary} · ${profile.endpoint}",
                fontFamily = MowjFont,
                color = palette.ink3,
                fontSize = 10.5.sp,
                maxLines = 1
            )
        }

        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDelete(profile) }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text("حذف", fontFamily = MowjFont, color = palette.third, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SubscriptionRow(
    sub: Subscription,
    palette: MowjPalette,
    onRefresh: (Subscription) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.glassSoft)
            .border(1.dp, palette.glassLine, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    sub.name.ifBlank { "اشتراک" },
                    fontFamily = MowjFont,
                    color = palette.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    sub.url.removePrefix("https://").removePrefix("http://").take(42),
                    fontFamily = MowjFont,
                    color = palette.ink3,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Pill("${sub.count}", palette)
        }
        if (sub.error.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                sub.error,
                fontFamily = MowjFont,
                color = palette.third,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("به‌روزرسانی", palette, Modifier.weight(1f)) { onRefresh(sub) }
            GhostButton("حذف", palette, danger = true) { onDelete(sub.id) }
        }
    }
}

@Composable
private fun EmptyState(p: MowjPalette) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(p.glassSoft)
            .border(1.dp, p.glassLine, RoundedCornerShape(20.dp))
            .padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "بدون کانفیگ",
            fontFamily = MowjFont,
            color = p.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "یک لینک vless یا vmess بچسبانید\nیا آدرس اشتراک خود را اضافه کنید",
            fontFamily = MowjFont,
            color = p.ink3,
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NoteBox(text: String, isError: Boolean, palette: MowjPalette) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isError) palette.third.copy(alpha = 0.12f) else palette.glassSoft)
            .border(
                1.dp,
                if (isError) palette.third.copy(alpha = 0.5f) else palette.glassLine,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text,
            fontFamily = MowjFont,
            color = if (isError) palette.third else palette.ink,
            fontSize = 11.5.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
fun GlassCard(p: MowjPalette, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(p.glassSoft)
            .border(1.dp, p.glassLine, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) { content() }
}

@Composable
fun Pill(text: String, p: MowjPalette) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.primary.copy(alpha = 0.15f))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            fontFamily = MowjFont,
            color = p.primary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** The wavy CTA — flattens on press, springs back. */
@Composable
fun WaveCta(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalMowj.current
    val phase = rememberWavePhase(6_000, "cta")
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier
            .heightIn(min = if (compact) 44.dp else 48.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (enabled) 1f else 0.45f
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled
            ) {
                scope.launch {
                    scale.snapTo(0.94f)
                    scale.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 480f))
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        WavyEdge(phase = phase, selected = true, modifier = Modifier.fillMaxSize())
        Text(
            label,
            fontFamily = MowjFont,
            color = p.ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GhostButton(
    label: String,
    p: MowjPalette,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (danger) p.third.copy(alpha = 0.10f) else p.glassSoft)
            .border(
                1.dp,
                if (danger) p.third.copy(alpha = 0.4f) else p.glassLine,
                RoundedCornerShape(14.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = MowjFont,
            color = if (danger) p.third else p.ink,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

fun looksLikeUrl(s: String) = s.startsWith("http://") || s.startsWith("https://")
fun looksLikeShareLink(s: String) = listOf("vless://", "vmess://", "trojan://", "ss://", "socks://")
    .any { s.startsWith(it) }
