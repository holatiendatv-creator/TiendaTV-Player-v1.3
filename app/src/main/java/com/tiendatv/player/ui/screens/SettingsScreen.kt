package com.tiendatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.AppLanguage
import com.tiendatv.player.data.local.ProfileEntity
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.player.BufferPreset
import com.tiendatv.player.player.StreamDiagnostics
import com.tiendatv.player.player.VideoAspectMode
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.PinEntryDialog
import com.tiendatv.player.ui.components.SectionHeader
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import com.tiendatv.player.update.AppUpdater
import com.tiendatv.player.update.UpdateState
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: UserSettings,
    profiles: List<ProfileEntity>,
    strings: AppStrings,
    onToggleDarkCinema: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectBuffer: (BufferPreset) -> Unit,
    onToggleSoftwareDecoder: (Boolean) -> Unit,
    onSelectAspectMode: (VideoAspectMode) -> Unit,
    onUpdateParental: (enabled: Boolean, pin: String) -> Unit,
    onClearHistory: () -> Unit,
    onSyncActiveProfile: () -> Unit,
    onSwitchProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (ProfileEntity) -> Unit,
    onOpenAddProfile: () -> Unit
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showChangePinDialog by remember { mutableStateOf(false) }
    var profilePendingDelete by remember { mutableStateOf<ProfileEntity?>(null) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var showUpdateConfirmDialog by remember { mutableStateOf(false) }

    fun startUpdateDownload(apkUrl: String) {
        scope.launch {
            updateState = UpdateState.Downloading(0f)
            val res = AppUpdater.downloadApk(context, apkUrl) { frac ->
                updateState = UpdateState.Downloading(frac)
            }
            updateState = res.fold(
                onSuccess = { file ->
                    if (AppUpdater.installApk(context, file)) {
                        UpdateState.ReadyToInstall(file)
                    } else {
                        UpdateState.PermissionRequired(file)
                    }
                },
                onFailure = { err ->
                    UpdateState.Error(err.localizedMessage ?: "Download failed")
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 36.dp, start = 8.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.settingsTitle,
                    color = c.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${AppConfig.APP_NAME} v${AppConfig.APP_VERSION}",
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 0. App Updates (In-app check + download + install)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader(title = strings.updatesSection)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${AppConfig.APP_NAME} v${AppConfig.APP_VERSION} (${AppConfig.VERSION_CODE})",
                                color = c.textSecondary,
                                fontSize = 13.sp
                            )
                        }

                        when (val st = updateState) {
                            is UpdateState.Available -> {
                                GlassPillButton(
                                    text = strings.downloadAndInstall,
                                    icon = Icons.Rounded.SystemUpdate,
                                    primary = true,
                                    onClick = { startUpdateDownload(st.apkUrl) }
                                )
                            }
                            is UpdateState.ReadyToInstall -> {
                                GlassPillButton(
                                    text = strings.installUpdate,
                                    icon = Icons.Rounded.SystemUpdate,
                                    primary = true,
                                    onClick = {
                                        if (!AppUpdater.installApk(context, st.apkFile)) {
                                            updateState = UpdateState.PermissionRequired(st.apkFile)
                                        }
                                    }
                                )
                            }
                            is UpdateState.PermissionRequired -> {
                                GlassPillButton(
                                    text = strings.installUpdate,
                                    icon = Icons.Rounded.SystemUpdate,
                                    primary = true,
                                    onClick = {
                                        if (AppUpdater.installApk(context, st.apkFile)) {
                                            updateState = UpdateState.ReadyToInstall(st.apkFile)
                                        }
                                    }
                                )
                            }
                            is UpdateState.Checking, is UpdateState.Downloading -> Unit
                            else -> {
                                GlassPillButton(
                                    text = strings.checkForUpdates,
                                    icon = Icons.Rounded.SystemUpdate,
                                    primary = true,
                                    onClick = {
                                        scope.launch {
                                            updateState = UpdateState.Checking
                                            val result = AppUpdater.checkForUpdate()
                                            updateState = result
                                            if (result is UpdateState.Available) {
                                                showUpdateConfirmDialog = true
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    when (val st = updateState) {
                        UpdateState.Checking -> {
                            Text(
                                text = strings.checkingUpdates,
                                color = c.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                        UpdateState.UpToDate -> {
                            Text(
                                text = strings.upToDate,
                                color = c.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        is UpdateState.Available -> {
                            Text(
                                text = "${strings.updateAvailable} v${st.versionName}",
                                color = c.accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        is UpdateState.Downloading -> {
                            val pct = (st.progress * 100).toInt()
                            Text(
                                text = "${strings.downloadingUpdate} $pct%",
                                color = c.textSecondary,
                                fontSize = 13.sp
                            )
                            LinearProgressIndicator(
                                progress = { st.progress.coerceIn(0f, 1f) },
                                color = c.accent,
                                trackColor = c.glassBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                        is UpdateState.PermissionRequired -> {
                            Text(
                                text = strings.allowInstallPermission,
                                color = c.accentLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        is UpdateState.Error -> {
                            Text(
                                text = "${strings.updateError} ${st.message}",
                                color = c.accentLight,
                                fontSize = 13.sp
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // 1. Appearance & Language (Dark Cinema Mode + ES / EN toggle)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SectionHeader(title = strings.appearanceSection)

                    SettingsToggleRow(
                        title = strings.darkCinemaMode,
                        subtitle = strings.darkCinemaSubtitle,
                        checked = settings.darkCinemaMode,
                        onCheckedChange = onToggleDarkCinema
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.languageLabel,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                text = "Español (ES)",
                                primary = settings.language == AppLanguage.ES,
                                onClick = { onSelectLanguage(AppLanguage.ES) }
                            )
                            GlassPillButton(
                                text = "English (EN)",
                                primary = settings.language == AppLanguage.EN,
                                onClick = { onSelectLanguage(AppLanguage.EN) }
                            )
                        }
                    }
                }
            }
        }

        // 2. Playback & Stability
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SectionHeader(title = strings.playbackSection)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.bufferSizeLabel,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                text = strings.bufferLow,
                                primary = settings.bufferPreset == BufferPreset.LOW,
                                onClick = { onSelectBuffer(BufferPreset.LOW) }
                            )
                            GlassPillButton(
                                text = strings.bufferBalanced,
                                primary = settings.bufferPreset == BufferPreset.BALANCED,
                                onClick = { onSelectBuffer(BufferPreset.BALANCED) }
                            )
                            GlassPillButton(
                                text = strings.bufferHigh,
                                primary = settings.bufferPreset == BufferPreset.HIGH,
                                onClick = { onSelectBuffer(BufferPreset.HIGH) }
                            )
                            GlassPillButton(
                                text = strings.bufferMax,
                                primary = settings.bufferPreset == BufferPreset.MAX,
                                onClick = { onSelectBuffer(BufferPreset.MAX) }
                            )
                        }
                    }

                    SettingsToggleRow(
                        title = strings.softwareDecoderLabel,
                        subtitle = strings.softwareDecoderSubtitle,
                        checked = settings.preferSoftwareDecoder,
                        onCheckedChange = onToggleSoftwareDecoder
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.defaultAspectLabel,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                text = strings.aspectFit,
                                primary = settings.defaultAspectMode == VideoAspectMode.FIT,
                                onClick = { onSelectAspectMode(VideoAspectMode.FIT) }
                            )
                            GlassPillButton(
                                text = strings.aspectZoom,
                                primary = settings.defaultAspectMode == VideoAspectMode.ZOOM,
                                onClick = { onSelectAspectMode(VideoAspectMode.ZOOM) }
                            )
                            GlassPillButton(
                                text = strings.aspectFill,
                                primary = settings.defaultAspectMode == VideoAspectMode.FILL,
                                onClick = { onSelectAspectMode(VideoAspectMode.FILL) }
                            )
                            GlassPillButton(
                                text = strings.aspectWidth,
                                primary = settings.defaultAspectMode == VideoAspectMode.FIXED_WIDTH,
                                onClick = { onSelectAspectMode(VideoAspectMode.FIXED_WIDTH) }
                            )
                        }
                    }
                }
            }
        }

        // Stream Diagnostics (Forensic snapshot of last playback session)
        item {
            val diag by StreamDiagnostics.snapshot.collectAsState()
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = strings.diagnosticsSection)
                        if (diag.title.isNotBlank()) {
                            GlassPillButton(
                                text = strings.clearLog,
                                horizontalPadding = 12.dp,
                                verticalPadding = 6.dp,
                                onClick = { StreamDiagnostics.clear() }
                            )
                        }
                    }

                    if (diag.title.isBlank()) {
                        Text(
                            text = strings.diagnosticsEmpty,
                            color = c.textSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        val lastSpd = String.format(Locale.US, "%.1f", diag.lastSpeedMbps)
                        val peakSpd = String.format(Locale.US, "%.1f", diag.peakSpeedMbps)
                        Text(
                            text = "${diag.title}  |  Host: ${diag.serverHost.ifBlank { "-" }}  |  Buffer: ${diag.bufferPreset}",
                            color = c.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Video: ${diag.videoInfo.ifBlank { "-" }}  |  Audio: ${diag.audioInfo.ifBlank { "-" }}",
                            color = c.textSecondary,
                            fontSize = 12.5.sp
                        )
                        Text(
                            text = "Decoder: ${diag.decoderName.ifBlank { "-" }}  |  RAM: ${diag.heapUsedMb}/${diag.heapMaxMb} MB",
                            color = c.textSecondary,
                            fontSize = 12.5.sp
                        )
                        Text(
                            text = "Speed: ${lastSpd} Mbps (peak ${peakSpd} Mbps)  |  Stalls: ${diag.stallCount}  |  Net Errors: ${diag.loadErrorCount}  |  Dropped: ${diag.droppedFrames}",
                            color = c.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (diag.events.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.glassSurface)
                                    .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                diag.events.take(8).forEach { line ->
                                    Text(
                                        text = line,
                                        color = c.textPrimary.copy(alpha = 0.9f),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Parental Control PIN & History
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SectionHeader(title = strings.parentalSection)

                    SettingsToggleRow(
                        title = strings.parentalEnabledLabel,
                        subtitle = "${strings.parentalPinLabel}: ••••",
                        checked = settings.parentalEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateParental(enabled, settings.parentalPin)
                        }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassPillButton(
                            text = strings.changePin,
                            icon = Icons.Rounded.Lock,
                            onClick = { showChangePinDialog = true }
                        )
                        GlassPillButton(
                            text = strings.clearWatchHistory,
                            icon = Icons.Rounded.Delete,
                            onClick = onClearHistory
                        )
                    }
                }
            }
        }

        // 4. Profiles & Playlists
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = strings.profilesSection)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                text = strings.syncCatalog,
                                icon = Icons.Rounded.Refresh,
                                onClick = onSyncActiveProfile
                            )
                            GlassPillButton(
                                text = strings.addProfile,
                                icon = Icons.Rounded.Add,
                                primary = true,
                                onClick = onOpenAddProfile
                            )
                        }
                    }

                    profiles.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (profile.isActive) c.accentSoft else c.glassSurface)
                                .border(
                                    1.dp,
                                    if (profile.isActive) c.accent else c.glassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (profile.expirationDate.isNotBlank()) "${strings.expiresLabel} ${profile.expirationDate}" else profile.username,
                                    color = c.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!profile.isActive) {
                                    GlassPillButton(
                                        text = strings.switchProfile,
                                        primary = true,
                                        horizontalPadding = 12.dp,
                                        verticalPadding = 7.dp,
                                        onClick = { onSwitchProfile(profile) }
                                    )
                                } else {
                                    Text(
                                        text = strings.activeProfile,
                                        color = c.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                }
                                GlassPillButton(
                                    text = strings.deleteProfile,
                                    horizontalPadding = 12.dp,
                                    verticalPadding = 7.dp,
                                    onClick = { profilePendingDelete = profile }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        PinEntryDialog(
            title = strings.enterNewPinTitle,
            strings = strings,
            onConfirm = { newPin ->
                onUpdateParental(true, newPin)
                showChangePinDialog = false
            },
            onDismiss = { showChangePinDialog = false }
        )
    }

    val pendingDelete = profilePendingDelete
    if (pendingDelete != null) {
        val cancelFocus = remember { FocusRequester() }
        LaunchedEffect(pendingDelete.id) {
            runCatching { cancelFocus.requestFocus() }
        }
        Dialog(onDismissRequest = { profilePendingDelete = null }) {
            GlassCard(
                modifier = Modifier.width(440.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFF6B5B),
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = strings.deleteProfileWarningTitle,
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "${pendingDelete.name}: ${strings.deleteProfileWarningBody}",
                        color = c.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                    ) {
                        GlassPillButton(
                            text = strings.cancel,
                            primary = true,
                            modifier = Modifier.focusRequester(cancelFocus),
                            onClick = { profilePendingDelete = null }
                        )
                        GlassPillButton(
                            text = strings.deleteProfile,
                            icon = Icons.Rounded.Delete,
                            onClick = {
                                val target = pendingDelete
                                profilePendingDelete = null
                                onDeleteProfile(target)
                            }
                        )
                    }
                }
            }
        }
    }

    val availableUpdate = updateState as? UpdateState.Available
    if (showUpdateConfirmDialog && availableUpdate != null) {
        val yesFocus = remember { FocusRequester() }
        LaunchedEffect(availableUpdate.versionName) {
            runCatching { yesFocus.requestFocus() }
        }
        Dialog(onDismissRequest = { showUpdateConfirmDialog = false }) {
            GlassCard(
                modifier = Modifier.width(420.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "${strings.updateAvailable} v${availableUpdate.versionName}",
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = strings.installUpdatePrompt,
                        color = c.textSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                    ) {
                        GlassPillButton(
                            text = strings.noLabel,
                            onClick = { showUpdateConfirmDialog = false }
                        )
                        GlassPillButton(
                            text = strings.yesLabel,
                            icon = Icons.Rounded.SystemUpdate,
                            primary = true,
                            modifier = Modifier.focusRequester(yesFocus),
                            onClick = {
                                showUpdateConfirmDialog = false
                                startUpdateDownload(availableUpdate.apkUrl)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalTiendaColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(
                shape = shape,
                focusScale = 1.01f,
                onClick = { onCheckedChange(!checked) }
            )
            .clip(shape)
            .background(c.glassSurface)
            .border(1.dp, c.glassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accent
            )
        )
    }
}
