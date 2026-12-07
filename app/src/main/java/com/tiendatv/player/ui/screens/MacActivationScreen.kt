package com.tiendatv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.buildWhatsAppUrl
import com.tiendatv.player.ui.components.generateQrBitmap
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay

@Composable
fun MacActivationScreen(
    macId: String,
    macStatus: String,
    isBusy: Boolean,
    statusMessage: String?,
    strings: AppStrings,
    onCheckNow: () -> Unit,
    onSecretManualLogin: () -> Unit
) {
    val c = LocalTiendaColors.current
    val checkFocus = remember { FocusRequester() }
    var secretTapCount by remember { mutableIntStateOf(0) }

    val qrUrl = remember(macId) {
        buildWhatsAppUrl("Hola TiendaTV, activa mi televisor por favor. MAC ID: $macId")
    }
    val qrBitmap = remember(qrUrl) { generateQrBitmap(qrUrl, sizePx = 360) }

    // Focus Check button on launch
    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { checkFocus.requestFocus() }
    }

    // Auto-poll every 12 seconds while waiting so TV unlocks automatically once activated in Spaceship
    LaunchedEffect(macId) {
        while (true) {
            delay(12_000L)
            onCheckNow()
        }
    }

    val isPausedOrExpired = macStatus == "paused" || macStatus == "expired"
    val headline = when (macStatus) {
        "paused" -> "Pantalla pausada"
        "expired" -> "Suscripción vencida"
        else -> "Activa tu televisor"
    }
    val subline = when (macStatus) {
        "paused" -> "Esta pantalla fue pausada desde administración. Escanea el QR para contactar a soporte."
        "expired" -> "Tu acceso ha vencido. Escanea el QR para renovar por WhatsApp."
        else -> "Envía este MAC ID a TiendaTV por WhatsApp. En cuanto se active, entrarás automáticamente."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.width(660.dp),
            elevated = true
        ) {
            Row(
                modifier = Modifier.padding(28.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left side: Branding (5-tap secret manual login) + MAC ID + Check Button
                Column(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .tvFocusable(
                                shape = RoundedCornerShape(8.dp),
                                onClick = {
                                    secretTapCount++
                                    if (secretTapCount >= 5) {
                                        secretTapCount = 0
                                        onSecretManualLogin()
                                    }
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TIENDATV PLAYER",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp
                        )
                    }

                    Text(
                        text = headline,
                        color = c.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = subline,
                        color = c.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x26FF5A1F))
                            .border(1.5.dp, c.accent, RoundedCornerShape(14.dp))
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = macId,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp
                        )
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            color = if (isPausedOrExpired) c.danger else c.badgeGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassPillButton(
                            text = if (isBusy) "Verificando..." else "Verificar activación",
                            icon = Icons.Rounded.Refresh,
                            primary = true,
                            modifier = Modifier.focusRequester(checkFocus),
                            onClick = onCheckNow
                        )
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = c.accent
                            )
                        }
                    }
                }

                // Right side: Offline WhatsApp QR
                Column(
                    modifier = Modifier.weight(0.85f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "WhatsApp QR",
                                modifier = Modifier.size(185.dp)
                            )
                        }
                    }
                    Text(
                        text = "Escanea con tu celular\nWhatsApp ${AppConfig.SELLER_WHATSAPP_DISPLAY}",
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}
