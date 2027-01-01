package com.tiendatv.player.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tiendatv.player.R
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.AppLanguage
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.data.local.ProfileEntity
import com.tiendatv.player.data.local.CatalogSyncFrequency
import com.tiendatv.player.data.local.ResumeBehavior
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.data.local.ViewerProfile
import com.tiendatv.player.data.local.CategoryLanguageFilter
import com.tiendatv.player.data.local.ContentLanguageFilter
import com.tiendatv.player.data.local.WatchStatsStore
import com.tiendatv.player.data.network.NetworkDiagResult
import com.tiendatv.player.data.network.NetworkProbe
import com.tiendatv.player.util.CrashReporter
import com.tiendatv.player.data.network.XtreamAccountDetails
import com.tiendatv.player.player.BufferPreset
import com.tiendatv.player.player.LiveStreamFormat
import com.tiendatv.player.player.SecureDnsMode
import com.tiendatv.player.player.StreamDiagnostics
import com.tiendatv.player.player.VideoAspectMode
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.ArrowPinDialog
import com.tiendatv.player.ui.components.PinEntryDialog
import com.tiendatv.player.ui.components.formatArrowCombo
import androidx.compose.foundation.lazy.LazyRow
import com.tiendatv.player.ui.components.ProfileAvatarBadge
import com.tiendatv.player.ui.components.ProfileAvatarPresets
import com.tiendatv.player.ui.components.resolveProfileAvatar
import com.tiendatv.player.ui.components.WhatsAppQrDialog
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.i18n.BenefitsStrings
import com.tiendatv.player.ui.i18n.benefitsStringsFor
import com.tiendatv.player.ui.theme.AppThemePreset
import com.tiendatv.player.ui.theme.DarkThemePresets
import com.tiendatv.player.ui.theme.LightThemePresets
import com.tiendatv.player.ui.theme.LocalTiendaColors
import com.tiendatv.player.update.AppUpdater
import com.tiendatv.player.update.UpdateState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class SettingsSubScreen {
    MAIN,
    PROFILES,
    MY_PLAYLISTS,
    MY_ACCOUNT,
    MY_BENEFITS,
    LINK_DEVICES,
    DIAGNOSTICS,
    MANAGE_CATEGORIES
}

private enum class SettingsCategoryTab {
    TOOLS,
    THEME,
    PLAYBACK,
    SECURITY,
    BENEFITS
}

private fun openWhatsApp(context: Context, message: String) {
    val url = "https://wa.me/${AppConfig.SELLER_WHATSAPP_NUMBER}?text=${Uri.encode(message)}"
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    profiles: List<ProfileEntity>,
    activeProfile: ProfileEntity?,
    accountDetails: XtreamAccountDetails?,
    networkDiag: NetworkDiagResult?,
    runningNetworkDiag: Boolean,
    allRawCategoriesByType: Map<String, List<CategoryEntity>>,
    syncBusy: Boolean,
    syncStatusMessage: String?,
    posterCacheSizeMb: Double,
    strings: AppStrings,
    onSelectTheme: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectBuffer: (BufferPreset) -> Unit,
    onSelectLiveFormat: (LiveStreamFormat) -> Unit = {},
    onSelectSecureDns: (SecureDnsMode) -> Unit = {},
    onToggleSoftwareDecoder: (Boolean) -> Unit,
    onSelectAspectMode: (VideoAspectMode) -> Unit,
    onToggleOpenOnLastChannel: (Boolean) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onSelectStillWatchingHours: (Int) -> Unit = {},
    onToggleRequirePinForPrincipal: (Boolean) -> Unit = {},
    onToggleUseArrowPin: (Boolean) -> Unit = {},
    onUpdateArrowPinCode: (String) -> Unit = {},
    onSelectResumeBehavior: (ResumeBehavior) -> Unit,
    onSelectDefaultAudioLang: (String) -> Unit = {},
    onSelectDefaultSubtitleLang: (String) -> Unit,
    onSelectSubtitleScale: (Float) -> Unit,
    onToggleEpgOnlyWithProgram: (Boolean) -> Unit,
    onToggleUse24HourClock: (Boolean) -> Unit,
    onSelectCatalogSyncFrequency: (CatalogSyncFrequency) -> Unit = {},
    onRefreshEpg: () -> Unit,
    onUpdateParental: (enabled: Boolean, pin: String) -> Unit,
    onClearHistory: () -> Unit,
    onSyncActiveProfile: () -> Unit,
    onSwitchProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (ProfileEntity) -> Unit,
    onOpenAddProfile: () -> Unit,
    onSelectViewerProfile: (ViewerProfile) -> Unit,
    onAddViewerProfile: (name: String, isKids: Boolean, childAge: Int?) -> Unit,
    onDeleteViewerProfile: (ViewerProfile) -> Unit,
    onToggleAskProfileOnLaunch: (Boolean) -> Unit,
    onToggleCategoryHidden: (type: String, categoryId: String) -> Unit,
    onShowAllCategoriesForType: (type: String) -> Unit,
    onSelectContentLanguage: (ContentLanguageFilter) -> Unit = {},
    onRefreshAccount: () -> Unit,
    onRunNetworkDiagnostics: () -> Unit,
    onSetShowStatsOverlay: (Boolean) -> Unit = {},
    onGenerateSyncCode: () -> Unit,
    onLinkWithSyncCode: (String) -> Unit,
    onClearCache: () -> Unit,
    onSetViewerProfilePin: (String) -> Unit = {},
    onSelectViewerAvatar: (Int) -> Unit = {},
    onUpdateViewerProfile: (targetId: String, childAge: Int?, pin: String?) -> Unit = { _, _, _ -> },
    onPreviewExpirationReminder: () -> Unit = {},
    resetToMainTick: Int = 0,
    entryFocusRequester: FocusRequester? = null,
    onExitLeft: (() -> Unit)? = null
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bStrings = remember(settings.language) { benefitsStringsFor(settings.language) }

    var subScreen by remember { mutableStateOf(SettingsSubScreen.MAIN) }
    var selectedCategoryTab by remember { mutableStateOf(SettingsCategoryTab.TOOLS) }
    var lastExitedSubScreen by remember { mutableStateOf<SettingsSubScreen?>(null) }
    val mainListState = rememberLazyListState()
    val profilesRowFocus = remember { FocusRequester() }
    val playlistsRowFocus = remember { FocusRequester() }
    val accountRowFocus = remember { FocusRequester() }
    val benefitsRowFocus = remember { FocusRequester() }
    val linkRowFocus = remember { FocusRequester() }
    val categoriesRowFocus = remember { FocusRequester() }
    val diagnosticsRowFocus = remember { FocusRequester() }

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showSetArrowPinDialog by remember { mutableStateOf(false) }
    var showChangeMyProfilePinDialog by remember { mutableStateOf(false) }
    var pendingKidsPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var kidsPinError by remember { mutableStateOf(false) }

    fun guardKidsProtected(action: () -> Unit) {
        if (settings.isKidsModeActive) {
            kidsPinError = false
            pendingKidsPinAction = action
        } else {
            action()
        }
    }
    var profilePendingDelete by remember { mutableStateOf<ProfileEntity?>(null) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var showUpdateConfirmDialog by remember { mutableStateOf(false) }
    var cacheClearedBanner by remember { mutableStateOf(false) }
    var activeWhatsAppQr by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun returnToMainSettings() {
        if (subScreen != SettingsSubScreen.MAIN) {
            lastExitedSubScreen = subScreen
            subScreen = SettingsSubScreen.MAIN
        }
    }

    LaunchedEffect(resetToMainTick) {
        if (resetToMainTick > 0 && subScreen != SettingsSubScreen.MAIN) {
            returnToMainSettings()
        }
    }

    LaunchedEffect(subScreen, lastExitedSubScreen) {
        val exited = lastExitedSubScreen
        if (subScreen == SettingsSubScreen.MAIN && exited != null) {
            val targetFocus = when (exited) {
                SettingsSubScreen.PROFILES -> profilesRowFocus
                SettingsSubScreen.MY_PLAYLISTS -> playlistsRowFocus
                SettingsSubScreen.MY_ACCOUNT -> accountRowFocus
                SettingsSubScreen.MY_BENEFITS -> benefitsRowFocus
                SettingsSubScreen.LINK_DEVICES -> linkRowFocus
                SettingsSubScreen.MANAGE_CATEGORIES -> categoriesRowFocus
                SettingsSubScreen.DIAGNOSTICS -> diagnosticsRowFocus
                else -> null
            }
            try {
                if (targetFocus != null) {
                    if (runCatching { targetFocus.requestFocus() }.isSuccess) {
                        return@LaunchedEffect
                    }
                    repeat(8) {
                        withFrameNanos { }
                        if (runCatching { targetFocus.requestFocus() }.isSuccess) {
                            return@LaunchedEffect
                        }
                    }
                }
            } finally {
                lastExitedSubScreen = null
            }
        }
    }

    BackHandler(enabled = subScreen != SettingsSubScreen.MAIN) {
        returnToMainSettings()
    }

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

    when (subScreen) {
        SettingsSubScreen.PROFILES -> {
            ProfilesSubScreen(
                settings = settings,
                strings = strings,
                onBack = { returnToMainSettings() },
                onSelectViewer = onSelectViewerProfile,
                onAddViewer = onAddViewerProfile,
                onDeleteViewer = onDeleteViewerProfile,
                onToggleAskOnLaunch = onToggleAskProfileOnLaunch,
                onOpenMyProfilePin = { showChangeMyProfilePinDialog = true },
                onRemoveMyProfilePin = { onSetViewerProfilePin("") },
                onSelectAvatar = onSelectViewerAvatar,
                onUpdateViewer = onUpdateViewerProfile
            )
        }
        SettingsSubScreen.MY_PLAYLISTS -> {
            MyPlaylistsSubScreen(
                profiles = profiles,
                strings = strings,
                onBack = { returnToMainSettings() },
                onSyncActive = onSyncActiveProfile,
                onSwitch = onSwitchProfile,
                onRequestDelete = { profilePendingDelete = it },
                onAddPlaylist = onOpenAddProfile
            )
        }
        SettingsSubScreen.MY_ACCOUNT -> {
            LaunchedEffect(Unit) { onRefreshAccount() }
            MyAccountSubScreen(
                activeProfile = activeProfile,
                accountDetails = accountDetails,
                strings = strings,
                bStrings = bStrings,
                onBack = { returnToMainSettings() },
                onRefresh = onRefreshAccount,
                onOpenBenefits = { selectedCategoryTab = SettingsCategoryTab.BENEFITS; returnToMainSettings() },
                onPreviewExpirationReminder = onPreviewExpirationReminder,
                onOpenWhatsAppQr = { title, msg -> activeWhatsAppQr = title to msg }
            )
        }
        SettingsSubScreen.MY_BENEFITS -> {
            LaunchedEffect(Unit) {
                if (accountDetails == null) onRefreshAccount()
            }
            MyBenefitsSubScreen(
                language = settings.language,
                accountDetails = accountDetails,
                bStrings = bStrings,
                onBack = { returnToMainSettings() }
            )
        }
        SettingsSubScreen.LINK_DEVICES -> {
            LinkDevicesSubScreen(
                currentCode = settings.syncCode,
                syncBusy = syncBusy,
                syncStatusMessage = syncStatusMessage,
                strings = strings,
                onBack = { returnToMainSettings() },
                onGenerateCode = onGenerateSyncCode,
                onLinkCode = onLinkWithSyncCode
            )
        }
        SettingsSubScreen.DIAGNOSTICS -> {
            LaunchedEffect(Unit) {
                if (networkDiag == null && !runningNetworkDiag) onRunNetworkDiagnostics()
            }
            NetworkDiagnosticsSubScreen(
                diag = networkDiag,
                running = runningNetworkDiag,
                showStatsOverlay = settings.showStatsOverlay,
                strings = strings,
                onBack = { returnToMainSettings() },
                onTestAgain = onRunNetworkDiagnostics,
                onToggleStatsOverlay = { onSetShowStatsOverlay(!settings.showStatsOverlay) }
            )
        }
        SettingsSubScreen.MANAGE_CATEGORIES -> {
            ManageCategoriesSubScreen(
                activeProfileId = settings.effectiveUserDataProfileId(activeProfile?.id ?: 0L),
                language = settings.language,
                contentLanguageFilter = settings.contentLanguageFilter,
                hiddenKeys = settings.hiddenCategoryKeys,
                allRawCategoriesByType = allRawCategoriesByType,
                strings = strings,
                onBack = { returnToMainSettings() },
                onSelectContentLanguage = onSelectContentLanguage,
                onToggleHidden = onToggleCategoryHidden,
                onShowAll = onShowAllCategoriesForType
            )
        }
        SettingsSubScreen.MAIN -> {
            val activeViewer = settings.activeViewerProfile
            val daysLeft = accountDetails?.daysLeft
            val isRenewalUrgent = daysLeft != null && daysLeft < 7
            val toolsTabFocus = remember { FocusRequester() }
            val updateBtnFocusMod = Modifier
                .then(if (entryFocusRequester != null) Modifier.focusRequester(entryFocusRequester) else Modifier)
                .focusProperties {
                    canFocus = (lastExitedSubScreen == null)
                    down = profilesRowFocus
                }
                .onPreviewKeyEvent { ev ->
                    if (onExitLeft != null && ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft) {
                        onExitLeft()
                        true
                    } else false
                }

            LazyColumn(
                state = mainListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 40.dp, start = 14.dp, end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Big Settings Title
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.settingsTitle,
                            color = c.textPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${AppConfig.APP_NAME} v${AppConfig.APP_VERSION}",
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 1. PROFILES Card (with Check for Updates pill to the right of My Profile)
                item {
                    SettingsGroupCard(title = strings.profilesSection.uppercase()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatarBadge(
                                avatarId = activeViewer.avatarId,
                                fallbackSlot = activeViewer.slotIndex,
                                size = 44.dp,
                                iconSize = 24.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeViewer.name,
                                    color = c.textPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (activeViewer.isKids) {
                                    Text(
                                        text = strings.kidsBadge,
                                        color = c.accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            when (val st = updateState) {
                                is UpdateState.Available -> {
                                    GlassPillButton(
                                        text = strings.downloadAndInstall,
                                        icon = Icons.Rounded.SystemUpdate,
                                        primary = true,
                                        modifier = updateBtnFocusMod,
                                        onClick = { startUpdateDownload(st.apkUrl) }
                                    )
                                }
                                is UpdateState.ReadyToInstall -> {
                                    GlassPillButton(
                                        text = strings.installUpdate,
                                        icon = Icons.Rounded.SystemUpdate,
                                        primary = true,
                                        modifier = updateBtnFocusMod,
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
                                        modifier = updateBtnFocusMod,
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
                                        modifier = updateBtnFocusMod,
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
                            UpdateState.Checking -> Text(strings.checkingUpdates, color = c.textSecondary, fontSize = 13.sp)
                            UpdateState.UpToDate -> Text(strings.upToDate, color = c.success, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            is UpdateState.Available -> Text("${strings.updateAvailable} v${st.versionName}", color = c.accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            is UpdateState.Downloading -> {
                                Text("${strings.downloadingUpdate} ${(st.progress * 100).toInt()}%", color = c.textSecondary, fontSize = 13.sp)
                                LinearProgressIndicator(
                                    progress = { st.progress.coerceIn(0f, 1f) },
                                    color = c.accent,
                                    trackColor = c.glassBorder,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                            is UpdateState.PermissionRequired -> Text(strings.allowInstallPermission, color = c.accentLight, fontSize = 13.sp)
                            is UpdateState.Error -> Text("${strings.updateError} ${st.message}", color = c.danger, fontSize = 13.sp)
                            else -> Unit
                        }
                        SettingsChevronRow(
                            icon = Icons.Rounded.Group,
                            title = strings.manageProfiles,
                            modifier = Modifier
                                .focusRequester(profilesRowFocus)
                                .focusProperties {
                                    canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.PROFILES)
                                    down = toolsTabFocus
                                }
                                .onPreviewKeyEvent { ev ->
                                    if (onExitLeft != null && ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft) {
                                        onExitLeft()
                                        true
                                    } else false
                                },
                            onClick = { subScreen = SettingsSubScreen.PROFILES }
                        )
                    }
                }

                // 2. Horizontal Settings Category Tabs (no more endless up/down scrolling!)
                item {
                    fun formatTabLabel(raw: String): String =
                        raw.lowercase(Locale.getDefault())
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) }

                    val benefitsTabLabel = when (settings.language) {
                        AppLanguage.ES -> "Ahorro"
                        AppLanguage.PT -> "Economia"
                        AppLanguage.EN -> "Benefits"
                    }
                    val tabs = listOf(
                        Triple(SettingsCategoryTab.TOOLS, Icons.Rounded.Tune, formatTabLabel(strings.toolsSection)),
                        Triple(SettingsCategoryTab.THEME, Icons.Rounded.Palette, formatTabLabel(strings.themeSection)),
                        Triple(SettingsCategoryTab.PLAYBACK, Icons.Rounded.PlayCircle, formatTabLabel(strings.playbackSection)),
                        Triple(SettingsCategoryTab.SECURITY, Icons.Rounded.Lock, formatTabLabel(strings.securitySection)),
                        Triple(SettingsCategoryTab.BENEFITS, Icons.Rounded.Verified, benefitsTabLabel)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(tabs, key = { it.first.name }) { (tab, icon, label) ->
                            GlassPillButton(
                                text = label,
                                icon = icon,
                                primary = selectedCategoryTab == tab,
                                horizontalPadding = 16.dp,
                                verticalPadding = 10.dp,
                                modifier = (if (tab == SettingsCategoryTab.TOOLS) {
                                    Modifier
                                        .focusRequester(toolsTabFocus)
                                        .then(
                                            if (onExitLeft != null) {
                                                Modifier.onPreviewKeyEvent { ev ->
                                                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft) {
                                                        onExitLeft()
                                                        true
                                                    } else false
                                                }
                                            } else Modifier
                                        )
                                } else Modifier).focusProperties { canFocus = (lastExitedSubScreen == null) },
                                onClick = { selectedCategoryTab = tab }
                            )
                        }
                    }
                }

                when (selectedCategoryTab) {
                    SettingsCategoryTab.TOOLS -> {
                        // 3. TOOLS Card (My playlists, My account, Link devices, Edit/hide categories, Diagnostics)
                        item {
                            SettingsGroupCard(title = strings.toolsSection) {
                                SettingsChevronRow(
                                    icon = Icons.Rounded.AccountCircle,
                                    title = strings.myAccount,
                                    subtitle = accountDetails?.expiresFormatted?.takeIf { it.isNotBlank() && it != "-" }
                                        ?.let { "${strings.expiresLabel} $it" },
                                    modifier = Modifier
                                        .focusRequester(accountRowFocus)
                                        .focusProperties { canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.MY_ACCOUNT) },
                                    onClick = { subScreen = SettingsSubScreen.MY_ACCOUNT }
                                )

                                SettingsChevronRow(
                                    icon = Icons.Rounded.ListAlt,
                                    title = strings.myPlaylists,
                                    modifier = Modifier
                                        .focusRequester(playlistsRowFocus)
                                        .focusProperties { canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.MY_PLAYLISTS) },
                                    onClick = { subScreen = SettingsSubScreen.MY_PLAYLISTS }
                                )
                                SettingsChevronRow(
                                    icon = Icons.Rounded.Link,
                                    title = strings.linkDevices,
                                    subtitle = settings.syncCode.takeIf { it.isNotBlank() },
                                    modifier = Modifier
                                        .focusRequester(linkRowFocus)
                                        .focusProperties { canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.LINK_DEVICES) },
                                    onClick = { subScreen = SettingsSubScreen.LINK_DEVICES }
                                )
                                SettingsChevronRow(
                                    icon = Icons.Rounded.Tune,
                                    title = strings.manageCategories,
                                    modifier = Modifier
                                        .focusRequester(categoriesRowFocus)
                                        .focusProperties { canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.MANAGE_CATEGORIES) },
                                    onClick = { subScreen = SettingsSubScreen.MANAGE_CATEGORIES }
                                )
                                SettingsChevronRow(
                                    icon = Icons.Rounded.MonitorHeart,
                                    title = strings.diagnosticsMenu,
                                    modifier = Modifier
                                        .focusRequester(diagnosticsRowFocus)
                                        .focusProperties { canFocus = (lastExitedSubScreen == null || lastExitedSubScreen == SettingsSubScreen.DIAGNOSTICS) },
                                    onClick = { subScreen = SettingsSubScreen.DIAGNOSTICS }
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.catalogSyncFreqLabel,
                                        color = c.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    GlassPillButton(
                                        text = strings.syncCatalog,
                                        icon = Icons.Rounded.Refresh,
                                        horizontalPadding = 14.dp,
                                        verticalPadding = 7.dp,
                                        onClick = onSyncActiveProfile
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        CatalogSyncFrequency.AUTO to strings.syncFreqAuto,
                                        CatalogSyncFrequency.DAILY to strings.syncFreqDaily,
                                        CatalogSyncFrequency.EVERY_2_DAYS to strings.syncFreqEvery2Days,
                                        CatalogSyncFrequency.WEEKLY to strings.syncFreqWeekly
                                    ).forEach { (freq, lbl) ->
                                        GlassPillButton(
                                            text = lbl,
                                            primary = settings.catalogSyncFrequency == freq,
                                            horizontalPadding = 12.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectCatalogSyncFrequency(freq) }
                                        )
                                    }
                                }
                            }
                        }

                    }
                    SettingsCategoryTab.THEME -> {
                        // 4. LANGUAGE Card (ES / EN / PT with flags)
                        item {
                            SettingsGroupCard(title = strings.languageLabel.uppercase()) {
                                Text(
                                    text = strings.languageSubtitle,
                                    color = c.textSecondary,
                                    fontSize = 13.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassPillButton(
                                        text = "🇪🇸 Español",
                                        primary = settings.language == AppLanguage.ES,
                                        onClick = { onSelectLanguage(AppLanguage.ES) }
                                    )
                                    GlassPillButton(
                                        text = "🇺🇸 English",
                                        primary = settings.language == AppLanguage.EN,
                                        onClick = { onSelectLanguage(AppLanguage.EN) }
                                    )
                                    GlassPillButton(
                                        text = "🇧🇷 Português",
                                        primary = settings.language == AppLanguage.PT,
                                        onClick = { onSelectLanguage(AppLanguage.PT) }
                                    )
                                }
                            }
                        }

                        // 5. THEME Picker Card (8 Light + 8 Dark with coloured dots; Dark Noche default)
                        item {
                            SettingsGroupCard(title = strings.themeSection) {
                                Text(
                                    text = strings.themeLight,
                                    color = c.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                ThemeSwatchGrid(
                                    presets = LightThemePresets,
                                    selectedThemeId = settings.themeId,
                                    onSelectTheme = onSelectTheme
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.themeDark,
                                    color = c.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                ThemeSwatchGrid(
                                    presets = DarkThemePresets,
                                    selectedThemeId = settings.themeId,
                                    onSelectTheme = onSelectTheme
                                )
                            }
                        }

                    }
                    SettingsCategoryTab.PLAYBACK -> {
                        // 6. PLAYBACK & WATCHING Card
                        item {
                            SettingsGroupCard(title = strings.playbackSection.uppercase()) {
                                SettingsToggleRow(
                                    title = strings.openOnLastChannel,
                                    subtitle = "",
                                    checked = settings.openOnLastChannel,
                                    onCheckedChange = onToggleOpenOnLastChannel
                                )
                                SettingsToggleRow(
                                    title = strings.playNextEpisode,
                                    subtitle = "",
                                    checked = settings.autoPlayNextEpisode,
                                    onCheckedChange = onToggleAutoPlayNext
                                )

                                // "Are you still watching?" Idle Check: Off / 2h / 3h / 4h / 6h
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.stillWatchingLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(strings.stillWatchingSubtitle, color = c.textSecondary, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(0 to strings.off, 2 to "2h", 3 to "3h", 4 to "4h", 6 to "6h").forEach { (hrs, lbl) ->
                                            GlassPillButton(
                                                text = lbl,
                                                primary = settings.stillWatchingHours == hrs,
                                                horizontalPadding = 14.dp,
                                                verticalPadding = 8.dp,
                                                onClick = { onSelectStillWatchingHours(hrs) }
                                            )
                                        }
                                    }
                                }

                                // Resume choice: Ask / Always resume / Start over
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.resumeChoiceLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassPillButton(
                                            text = strings.resumeAsk,
                                            primary = settings.resumeBehavior == ResumeBehavior.ASK,
                                            horizontalPadding = 14.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectResumeBehavior(ResumeBehavior.ASK) }
                                        )
                                        GlassPillButton(
                                            text = strings.resumeAlways,
                                            primary = settings.resumeBehavior == ResumeBehavior.ALWAYS_RESUME,
                                            horizontalPadding = 14.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectResumeBehavior(ResumeBehavior.ALWAYS_RESUME) }
                                        )
                                        GlassPillButton(
                                            text = strings.resumeStartOver,
                                            primary = settings.resumeBehavior == ResumeBehavior.START_OVER,
                                            horizontalPadding = 14.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectResumeBehavior(ResumeBehavior.START_OVER) }
                                        )
                                    }
                                }

                                // Buffer Size (preserved)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.bufferSizeLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassPillButton(text = strings.bufferLow, primary = settings.bufferPreset == BufferPreset.LOW, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectBuffer(BufferPreset.LOW) })
                                        GlassPillButton(text = strings.bufferBalanced, primary = settings.bufferPreset == BufferPreset.BALANCED, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectBuffer(BufferPreset.BALANCED) })
                                        GlassPillButton(text = strings.bufferHigh, primary = settings.bufferPreset == BufferPreset.HIGH, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectBuffer(BufferPreset.HIGH) })
                                        GlassPillButton(text = strings.bufferMax, primary = settings.bufferPreset == BufferPreset.MAX, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectBuffer(BufferPreset.MAX) })
                                    }
                                }

                                // Live TV Stream Format (Auto / MPEG-TS / HLS)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.liveFormatLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassPillButton(text = strings.autoLabel, primary = settings.liveStreamFormat == LiveStreamFormat.AUTO, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectLiveFormat(LiveStreamFormat.AUTO) })
                                        GlassPillButton(text = strings.liveFormatTs, primary = settings.liveStreamFormat == LiveStreamFormat.TS, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectLiveFormat(LiveStreamFormat.TS) })
                                        GlassPillButton(text = strings.liveFormatHls, primary = settings.liveStreamFormat == LiveStreamFormat.HLS, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectLiveFormat(LiveStreamFormat.HLS) })
                                    }
                                }

                                // Secure DNS (DoH: Normal Auto / Cloudflare 1.1.1.1 / Google 8.8.8.8 / AdGuard)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val isEs = settings.language == AppLanguage.ES
                                    Text(
                                        text = if (isEs) "DNS seguro (DoH)" else "Secure DNS (DoH)",
                                        color = c.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isEs) {
                                            "Evita bloqueos del proveedor de internet. «Normal» usa el del equipo y cambia solo si falla."
                                        } else {
                                            "Bypasses ISP DNS blocks. Normal uses device DNS and auto-switches if it fails."
                                        },
                                        color = c.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassPillButton(
                                            text = if (isEs) "Normal (Auto)" else "Normal (Auto)",
                                            primary = settings.secureDnsMode == SecureDnsMode.AUTO,
                                            horizontalPadding = 12.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectSecureDns(SecureDnsMode.AUTO) }
                                        )
                                        GlassPillButton(
                                            text = "Cloudflare 1.1.1.1",
                                            primary = settings.secureDnsMode == SecureDnsMode.CLOUDFLARE,
                                            horizontalPadding = 12.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectSecureDns(SecureDnsMode.CLOUDFLARE) }
                                        )
                                        GlassPillButton(
                                            text = "Google 8.8.8.8",
                                            primary = settings.secureDnsMode == SecureDnsMode.GOOGLE,
                                            horizontalPadding = 12.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectSecureDns(SecureDnsMode.GOOGLE) }
                                        )
                                        GlassPillButton(
                                            text = "AdGuard",
                                            primary = settings.secureDnsMode == SecureDnsMode.ADGUARD,
                                            horizontalPadding = 12.dp,
                                            verticalPadding = 8.dp,
                                            onClick = { onSelectSecureDns(SecureDnsMode.ADGUARD) }
                                        )
                                    }
                                }

                                // Software Decoder (preserved)
                                SettingsToggleRow(
                                    title = strings.softwareDecoderLabel,
                                    subtitle = strings.softwareDecoderSubtitle,
                                    checked = settings.preferSoftwareDecoder,
                                    onCheckedChange = onToggleSoftwareDecoder
                                )

                                // Default Aspect Ratio (preserved)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.defaultAspectLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassPillButton(text = strings.aspectFit, primary = settings.defaultAspectMode == VideoAspectMode.FIT, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectAspectMode(VideoAspectMode.FIT) })
                                        GlassPillButton(text = strings.aspectZoom, primary = settings.defaultAspectMode == VideoAspectMode.ZOOM, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectAspectMode(VideoAspectMode.ZOOM) })
                                        GlassPillButton(text = strings.aspectFill, primary = settings.defaultAspectMode == VideoAspectMode.FILL, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectAspectMode(VideoAspectMode.FILL) })
                                        GlassPillButton(text = strings.aspectWidth, primary = settings.defaultAspectMode == VideoAspectMode.FIXED_WIDTH, horizontalPadding = 12.dp, verticalPadding = 8.dp, onClick = { onSelectAspectMode(VideoAspectMode.FIXED_WIDTH) })
                                    }
                                }

                                // Default Audio Language (independent from App UI language)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.audioLangLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("auto" to strings.autoLabel, "es" to "Español", "en" to "English", "pt" to "Português").forEach { (code, lbl) ->
                                            GlassPillButton(
                                                text = lbl,
                                                primary = settings.defaultAudioLang.equals(code, ignoreCase = true),
                                                horizontalPadding = 12.dp,
                                                verticalPadding = 8.dp,
                                                onClick = { onSelectDefaultAudioLang(code) }
                                            )
                                        }
                                    }
                                }

                                // Subtitle Defaults (Language + Size)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.subtitleLangLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("off" to strings.off, "es" to "Español", "en" to "English", "pt" to "Português").forEach { (code, lbl) ->
                                            GlassPillButton(
                                                text = lbl,
                                                primary = settings.defaultSubtitleLang.equals(code, ignoreCase = true),
                                                horizontalPadding = 12.dp,
                                                verticalPadding = 8.dp,
                                                onClick = { onSelectDefaultSubtitleLang(code) }
                                            )
                                        }
                                    }
                                    Text(strings.subtitleSizeLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(0.85f to strings.sizeSmall, 1.0f to strings.sizeNormal, 1.3f to strings.sizeLarge).forEach { (sc, lbl) ->
                                            GlassPillButton(
                                                text = lbl,
                                                primary = kotlin.math.abs(settings.subtitleScale - sc) < 0.05f,
                                                horizontalPadding = 14.dp,
                                                verticalPadding = 8.dp,
                                                onClick = { onSelectSubtitleScale(sc) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 7. EPG & CLOCK Card
                        item {
                            SettingsGroupCard(title = strings.epgSection) {
                                SettingsToggleRow(
                                    title = strings.epgOnlyWithInfo,
                                    subtitle = "",
                                    checked = settings.epgOnlyWithProgram,
                                    onCheckedChange = onToggleEpgOnlyWithProgram
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(strings.clockFormatLabel, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                        GlassPillButton(
                                            text = "12h",
                                            primary = !settings.use24HourClock,
                                            horizontalPadding = 14.dp,
                                            verticalPadding = 7.dp,
                                            onClick = { onToggleUse24HourClock(false) }
                                        )
                                        GlassPillButton(
                                            text = "24h",
                                            primary = settings.use24HourClock,
                                            horizontalPadding = 14.dp,
                                            verticalPadding = 7.dp,
                                            onClick = { onToggleUse24HourClock(true) }
                                        )
                                    }
                                    GlassPillButton(
                                        text = strings.refreshEpg,
                                        icon = Icons.Rounded.Refresh,
                                        horizontalPadding = 14.dp,
                                        verticalPadding = 8.dp,
                                        onClick = onRefreshEpg
                                    )
                                }
                            }
                        }

                    }
                    SettingsCategoryTab.SECURITY -> {
                        // 8. SECURITY & PARENTAL CONTROL Card (Adult switch & Master PIN hidden in Kids profiles)
                        item {
                            SettingsGroupCard(
                                title = if (settings.isKidsModeActive) strings.securitySection else "${strings.securitySection} • ${strings.parentalSection.uppercase()}"
                            ) {
                                if (!settings.isKidsModeActive) {
                                    SettingsToggleRow(
                                        title = strings.hideAdultContent,
                                        subtitle = "${strings.parentalPinLabel}: ${settings.parentalPin}",
                                        checked = settings.parentalEnabled,
                                        onCheckedChange = { enabled -> onUpdateParental(enabled, settings.parentalPin) }
                                    )
                                    SettingsToggleRow(
                                        title = strings.requirePinForPrincipalLabel,
                                        subtitle = strings.requirePinForPrincipalSubtitle,
                                        checked = settings.requirePinForPrincipal,
                                        onCheckedChange = onToggleRequirePinForPrincipal
                                    )
                                    SettingsToggleRow(
                                        title = strings.arrowPinToggleLabel,
                                        subtitle = "${strings.arrowPinToggleSubtitle} (${formatArrowCombo(settings.arrowPinCode)})",
                                        checked = settings.useArrowPin,
                                        onCheckedChange = onToggleUseArrowPin
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!settings.isKidsModeActive) {
                                        GlassPillButton(
                                            text = strings.changePin,
                                            icon = Icons.Rounded.Lock,
                                            onClick = { showChangePinDialog = true }
                                        )
                                        GlassPillButton(
                                            text = strings.setArrowPinButton,
                                            icon = Icons.Rounded.Lock,
                                            onClick = { showSetArrowPinDialog = true }
                                        )
                                    }
                                    GlassPillButton(
                                        text = strings.clearWatchHistory,
                                        icon = Icons.Rounded.Delete,
                                        onClick = onClearHistory
                                    )
                                }
                            }
                        }

                        // 10. SUPPORT & STORAGE Card
                        item {
                            SettingsGroupCard(title = "${strings.supportSection} • ${strings.storageSection}") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = "${strings.storageSection}: ${String.format(Locale.US, "%.1f", posterCacheSizeMb)} MB",
                                            color = c.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    GlassPillButton(
                                        text = if (cacheClearedBanner) strings.cacheCleared else strings.clearCache,
                                        icon = Icons.Rounded.Delete,
                                        horizontalPadding = 14.dp,
                                        verticalPadding = 8.dp,
                                        onClick = {
                                            onClearCache()
                                            cacheClearedBanner = true
                                        }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassPillButton(
                                        text = strings.messageMySeller,
                                        icon = Icons.Rounded.SupportAgent,
                                        onClick = {
                                            activeWhatsAppQr = strings.messageMySeller to "Hola TiendaTV, necesito ayuda con mi cuenta (${activeProfile?.username.orEmpty()})."
                                        }
                                    )
                                    GlassPillButton(
                                        text = strings.reportProblem,
                                        icon = Icons.Rounded.BugReport,
                                        onClick = {
                                            val snap = StreamDiagnostics.snapshot.value
                                            val report = buildString {
                                                append("TiendaTV Problem Report (v${AppConfig.APP_VERSION})\n")
                                                append("User: ${activeProfile?.username.orEmpty()}\n")
                                                if (snap.title.isNotBlank()) {
                                                    append("Stream: ${snap.title} | Server: ${snap.serverHost.ifBlank { "-" }} | Buf: ${snap.bufferPreset}\n")
                                                    append("Video: ${snap.videoInfo} | Audio: ${snap.audioInfo} | Dec: ${snap.decoderName}\n")
                                                    append("Speed: ${String.format(Locale.US, "%.1f", snap.lastSpeedMbps)} Mbps (peak ${String.format(Locale.US, "%.1f", snap.peakSpeedMbps)}) | Stalls: ${snap.stallCount} | Reconnects: ${snap.reconnectCount} | Dropped: ${snap.droppedFrames}\n")
                                                    append(snap.events.take(5).joinToString("\n"))
                                                }
                                            }
                                            activeWhatsAppQr = strings.reportProblem to report
                                        }
                                    )
                                }
                            }
                        }

                    }
                    SettingsCategoryTab.BENEFITS -> {
                        item {
                            LaunchedEffect(Unit) {
                                if (accountDetails == null) onRefreshAccount()
                            }
                            BenefitsAndSavingsCards(
                                language = settings.language,
                                accountDetails = accountDetails,
                                bStrings = bStrings
                            )
                        }
                    }
                }
            }
        }
    }

    // Change PIN Dialog
    activeWhatsAppQr?.let { (qrTitle, qrMsg) ->
        WhatsAppQrDialog(
            title = qrTitle,
            message = qrMsg,
            strings = strings,
            onDismiss = { activeWhatsAppQr = null }
        )
    }

    if (pendingKidsPinAction != null) {
        PinEntryDialog(
            title = strings.kidsPinRequired,
            strings = strings,
            errorText = if (kidsPinError) strings.wrongPin else null,
            onConfirm = { entered ->
                if (entered == settings.parentalPin) {
                    val action = pendingKidsPinAction
                    pendingKidsPinAction = null
                    kidsPinError = false
                    action?.invoke()
                } else {
                    kidsPinError = true
                }
            },
            onDismiss = {
                pendingKidsPinAction = null
                kidsPinError = false
            }
        )
    }

    if (showChangeMyProfilePinDialog) {
        PinEntryDialog(
            title = if (!settings.activeViewerProfile.pin.isNullOrBlank()) strings.changeMyProfilePin else strings.setMyProfilePin,
            strings = strings,
            onConfirm = { newPin ->
                onSetViewerProfilePin(newPin)
                showChangeMyProfilePinDialog = false
            },
            onDismiss = { showChangeMyProfilePinDialog = false }
        )
    }

    if (showSetArrowPinDialog) {
        ArrowPinDialog(
            title = strings.setArrowPinButton,
            strings = strings,
            showEnteredArrows = true,
            onConfirm = { newCombo ->
                onUpdateArrowPinCode(newCombo)
                onToggleUseArrowPin(true)
                showSetArrowPinDialog = false
            },
            onDismiss = { showSetArrowPinDialog = false }
        )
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

    // Delete Playlist Warning Dialog (preserved)
    val pendingDelete = profilePendingDelete
    if (pendingDelete != null) {
        val cancelFocus = remember { FocusRequester() }
        LaunchedEffect(pendingDelete.id) { runCatching { cancelFocus.requestFocus() } }
        Dialog(onDismissRequest = { profilePendingDelete = null }) {
            GlassCard(modifier = Modifier.width(440.dp), elevated = true) {
                Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFF6B5B), modifier = Modifier.size(26.dp))
                        Text(strings.deleteProfileWarningTitle, color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("${pendingDelete.name}: ${strings.deleteProfileWarningBody}", color = c.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        GlassPillButton(text = strings.cancel, primary = true, modifier = Modifier.focusRequester(cancelFocus), onClick = { profilePendingDelete = null })
                        GlassPillButton(text = strings.deleteProfile, icon = Icons.Rounded.Delete, onClick = {
                            val target = pendingDelete
                            profilePendingDelete = null
                            onDeleteProfile(target)
                        })
                    }
                }
            }
        }
    }

    // Update Available Yes/No Popup (preserved)
    val availableUpdate = updateState as? UpdateState.Available
    if (showUpdateConfirmDialog && availableUpdate != null) {
        val yesFocus = remember { FocusRequester() }
        LaunchedEffect(availableUpdate.versionName) { runCatching { yesFocus.requestFocus() } }
        Dialog(onDismissRequest = { showUpdateConfirmDialog = false }) {
            GlassCard(modifier = Modifier.width(420.dp), elevated = true) {
                Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
                        Text("${strings.updateAvailable} v${availableUpdate.versionName}", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(strings.installUpdatePrompt, color = c.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        GlassPillButton(text = strings.noLabel, onClick = { showUpdateConfirmDialog = false })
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

// ==============================================================================
// SUB-SCREEN 1: PROFILES (People Profiles + Kids PIN Lock)
// ==============================================================================
@Composable
private fun ProfilesSubScreen(
    settings: UserSettings,
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectViewer: (ViewerProfile) -> Unit,
    onAddViewer: (String, Boolean, Int?) -> Unit,
    onDeleteViewer: (ViewerProfile) -> Unit,
    onToggleAskOnLaunch: (Boolean) -> Unit,
    onOpenMyProfilePin: () -> Unit,
    onRemoveMyProfilePin: () -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onUpdateViewer: (targetId: String, childAge: Int?, pin: String?) -> Unit
) {
    val c = LocalTiendaColors.current
    var newName by remember { mutableStateOf("") }
    var newIsKids by remember { mutableStateOf(false) }
    var newChildAgeText by remember { mutableStateOf("") }
    var viewerPendingDelete by remember { mutableStateOf<ViewerProfile?>(null) }
    var viewerPendingEdit by remember { mutableStateOf<ViewerProfile?>(null) }
    val isPrincipal = settings.activeViewerProfile.id == "principal" 

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(title = strings.profilesSection, subtitle = strings.profilesSubtitle, onBack = onBack)
        }
        items(settings.viewerProfiles, key = { it.id }) { vp ->
            val isActive = vp.id == settings.activeViewerProfileId
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (isActive) c.accentSoft else c.glassSurface)
                    .border(1.dp, if (isActive) c.accent else c.glassBorder, shape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusable(shape = RoundedCornerShape(12.dp), focusScale = 1.01f, onClick = { onSelectViewer(vp) })
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatarBadge(
                        avatarId = vp.avatarId,
                        fallbackSlot = vp.slotIndex,
                        size = 44.dp,
                        iconSize = 24.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vp.name, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        val meta = buildList {
                            if (isActive) add(strings.activeProfile)
                            if (vp.isKids && vp.childAge != null) add("${vp.childAge}y")
                        }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (vp.isKids) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.accent.copy(alpha = 0.22f))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(strings.kidsBadge, color = c.accentLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (isPrincipal && vp.id != "principal") {
                    GlassPillButton(
                        text = strings.editAction,
                        horizontalPadding = 12.dp,
                        verticalPadding = 7.dp,
                        onClick = { viewerPendingEdit = vp }
                    )
                    GlassPillButton(
                        text = strings.deleteProfile,
                        horizontalPadding = 12.dp,
                        verticalPadding = 7.dp,
                        onClick = { viewerPendingDelete = vp }
                    )
                }
            }
        }
        item {
            val activeVp = settings.activeViewerProfile
            val selectedAvId = resolveProfileAvatar(activeVp.avatarId, activeVp.slotIndex).id
            SettingsGroupCard(title = "${strings.chooseAvatar.uppercase()} (${activeVp.name})") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(ProfileAvatarPresets, key = { it.id }) { preset ->
                        val isPicked = preset.id == selectedAvId
                        Box(
                            modifier = Modifier
                                .tvFocusable(
                                    shape = CircleShape,
                                    focusScale = 1.12f,
                                    focusBorderColor = Color.White,
                                    onClick = { onSelectAvatar(preset.id) }
                                )
                                .clip(CircleShape)
                                .border(
                                    width = if (isPicked) 2.5.dp else 1.dp,
                                    color = if (isPicked) c.accent else Color(0x33FFFFFF),
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                        ) {
                            ProfileAvatarBadge(
                                avatarId = preset.id,
                                fallbackSlot = preset.id,
                                size = 44.dp,
                                iconSize = 22.dp
                            )
                        }
                    }
                }
            }
        }
        if (!isPrincipal) {
            item {
                val hasOwnPin = !settings.activeViewerProfile.pin.isNullOrBlank()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPillButton(
                        text = if (hasOwnPin) strings.changeMyProfilePin else strings.setMyProfilePin,
                        icon = Icons.Rounded.Lock,
                        primary = true,
                        onClick = onOpenMyProfilePin
                    )
                    if (hasOwnPin) {
                        GlassPillButton(
                            text = strings.removeMyProfilePin,
                            icon = Icons.Rounded.Delete,
                            onClick = onRemoveMyProfilePin
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvClickToEditField(
                        value = newName,
                        placeholder = strings.newProfilePlaceholder,
                        onValueChange = { newName = it },
                        modifier = Modifier.weight(1f)
                    )
                    GlassPillButton(
                        text = strings.kidsBadge,
                        primary = newIsKids,
                        onClick = {
                            newIsKids = !newIsKids
                            if (!newIsKids) newChildAgeText = ""
                        }
                    )
                    if (newIsKids) {
                        TvClickToEditField(
                            value = newChildAgeText,
                            placeholder = strings.childAgePlaceholder,
                            onValueChange = { raw -> newChildAgeText = raw.filter { it.isDigit() }.take(2) },
                            modifier = Modifier.width(128.dp)
                        )
                    }
                    GlassPillButton(
                        text = "+ ${strings.addButton}",
                        primary = true,
                        onClick = {
                            if (newName.isNotBlank()) {
                                val parsedAge = newChildAgeText.toIntOrNull()?.takeIf { it in 1..17 }
                                onAddViewer(newName.trim(), newIsKids, parsedAge)
                                newName = ""
                                newIsKids = false
                                newChildAgeText = ""
                            }
                        }
                    )
                }
            }
            item {
                SettingsToggleRow(
                    title = strings.askOnLaunch,
                    subtitle = "",
                    checked = settings.askProfileOnLaunch,
                    onCheckedChange = onToggleAskOnLaunch
                )
            }
        }
    }

    viewerPendingEdit?.let { targetVp ->
        var editAge by remember(targetVp.id) { mutableStateOf(targetVp.childAge?.toString().orEmpty()) }
        var editPin by remember(targetVp.id) { mutableStateOf(targetVp.pin.orEmpty()) }
        Dialog(onDismissRequest = { viewerPendingEdit = null }) {
            GlassCard(modifier = Modifier.width(400.dp), elevated = true) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = targetVp.name,
                        color = c.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (targetVp.isKids) {
                        TvClickToEditField(
                            value = editAge,
                            placeholder = strings.childAgePlaceholder,
                            onValueChange = { raw -> editAge = raw.filter { it.isDigit() }.take(2) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TvClickToEditField(
                        value = editPin,
                        placeholder = "PIN (4 digits, blank = none)",
                        onValueChange = { raw -> editPin = raw.filter { it.isDigit() }.take(4) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = strings.cancel,
                            darkGlass = true,
                            modifier = Modifier.weight(1f),
                            onClick = { viewerPendingEdit = null }
                        )
                        GlassPillButton(
                            text = strings.confirm,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val parsedAge = editAge.toIntOrNull()?.takeIf { it in 1..17 }
                                val validPin = editPin.takeIf { it.length == 4 }
                                onUpdateViewer(targetVp.id, parsedAge, validPin)
                                viewerPendingEdit = null
                            }
                        )
                    }
                }
            }
        }
    }

    viewerPendingDelete?.let { targetVp ->
        val cancelDelFocus = remember { FocusRequester() }
        LaunchedEffect(targetVp.id) {
            delay(60L)
            runCatching { cancelDelFocus.requestFocus() }
        }
        Dialog(onDismissRequest = { viewerPendingDelete = null }) {
            GlassCard(modifier = Modifier.width(360.dp), elevated = true) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "${strings.deleteViewerConfirm} (${targetVp.name})",
                        color = c.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = strings.cancel,
                            darkGlass = true,
                            modifier = Modifier.weight(1f).focusRequester(cancelDelFocus),
                            onClick = { viewerPendingDelete = null }
                        )
                        GlassPillButton(
                            text = strings.deleteProfile,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDeleteViewer(targetVp)
                                viewerPendingDelete = null
                            }
                        )
                    }
                }
            }
        }
    }
}

// ==============================================================================
// SUB-SCREEN 2: MY PLAYLISTS
// ==============================================================================
@Composable
private fun MyPlaylistsSubScreen(
    profiles: List<ProfileEntity>,
    strings: AppStrings,
    onBack: () -> Unit,
    onSyncActive: () -> Unit,
    onSwitch: (ProfileEntity) -> Unit,
    onRequestDelete: (ProfileEntity) -> Unit,
    onAddPlaylist: () -> Unit
) {
    val c = LocalTiendaColors.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        repeat(6) {
            withFrameNanos { }
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(title = strings.myPlaylists, subtitle = null, onBack = onBack, autoFocusBack = false)
        }
        itemsIndexed(profiles, key = { _, p -> p.id }) { idx, profile ->
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (profile.isActive) c.accentSoft else c.glassSurface)
                    .border(1.dp, if (profile.isActive) c.accent else c.glassBorder, shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (profile.isActive) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.name, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = profile.type.uppercase(),
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val primaryBtnMod = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier
                if (!profile.isActive) {
                    GlassPillButton(text = strings.switchProfile, primary = true, horizontalPadding = 12.dp, verticalPadding = 7.dp, modifier = primaryBtnMod, onClick = { onSwitch(profile) })
                } else {
                    GlassPillButton(text = strings.syncCatalog, icon = Icons.Rounded.Refresh, horizontalPadding = 12.dp, verticalPadding = 7.dp, modifier = primaryBtnMod, onClick = onSyncActive)
                }
                GlassPillButton(text = strings.deleteProfile, horizontalPadding = 12.dp, verticalPadding = 7.dp, onClick = { onRequestDelete(profile) })
            }
        }
        item {
            GlassPillButton(
                text = "+ ${strings.addAnotherPlaylist}",
                primary = true,
                modifier = if (profiles.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier,
                onClick = onAddPlaylist
            )
        }
    }
}

// ==============================================================================
// SUB-SCREEN 3: MY ACCOUNT
// ==============================================================================
@Composable
private fun MyAccountSubScreen(
    activeProfile: ProfileEntity?,
    accountDetails: XtreamAccountDetails?,
    strings: AppStrings,
    bStrings: BenefitsStrings,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenBenefits: () -> Unit,
    onPreviewExpirationReminder: () -> Unit,
    onOpenWhatsAppQr: (title: String, message: String) -> Unit
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val daysLeft = accountDetails?.daysLeft
    val urgent = daysLeft != null && daysLeft < 7
    val acctStats = remember { WatchStatsStore.load(context) }
    val acctSavings = remember(acctStats, accountDetails) {
        WatchStatsStore.computeSavings(
            snapshot = acctStats,
            maxConnections = accountDetails?.maxConnections ?: 1,
            createdAtEpochSec = accountDetails?.createdAtEpochSec
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { SubScreenHeader(title = strings.myAccount, subtitle = null, onBack = onBack) }
        item {
            SettingsGroupCard(title = strings.deviceSection) {
                KeyValueRow(strings.username, activeProfile?.username?.ifBlank { "-" } ?: "-")
                KeyValueRow(strings.planLabel, accountDetails?.planName ?: "Personal (1)")
                KeyValueRow(strings.statusLabel, accountDetails?.status ?: "Active", valueColor = c.success)
                KeyValueRow(strings.expiresLabel.trimEnd(':'), accountDetails?.expiresFormatted ?: activeProfile?.expirationDate?.ifBlank { "-" } ?: "-")
                KeyValueRow(
                    strings.connectionsLabel,
                    "${accountDetails?.activeConnections ?: 0} / ${accountDetails?.maxConnections ?: 1}"
                )
                KeyValueRow(
                    strings.daysLeftLabel,
                    daysLeft?.toString() ?: "-",
                    valueColor = if (urgent) c.danger else c.textPrimary
                )
                if (urgent) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.danger.copy(alpha = 0.14f))
                            .border(1.dp, c.danger.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.renewalWarning} ($daysLeft d)",
                            color = c.danger,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        GlassPillButton(
                            text = strings.renewButton,
                            primary = true,
                            horizontalPadding = 14.dp,
                            verticalPadding = 7.dp,
                            onClick = {
                                val msg = "Hola TiendaTV, quiero renovar mi cuenta: ${activeProfile?.username.orEmpty()} (${accountDetails?.planName.orEmpty()})."
                                onOpenWhatsAppQr(strings.renewButton, msg)
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.success.copy(alpha = 0.12f))
                        .border(1.dp, c.success.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            focusScale = 1.015f,
                            onClick = onOpenBenefits
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = c.success,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = bStrings.myBenefitsTitle,
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${WatchStatsStore.formatCad(acctSavings.yearlySavingsCad)}/yr  •  ${WatchStatsStore.formatWatchTime(acctStats.totalWatchSeconds)}",
                                color = c.success,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .tvFocusable(
                            shape = RoundedCornerShape(10.dp),
                            focusScale = 1.02f,
                            onClick = {
                                val msg = "TiendaTV Account — User: ${activeProfile?.username.orEmpty()} | Plan: ${accountDetails?.planName.orEmpty()} | Expires: ${accountDetails?.expiresFormatted.orEmpty()}"
                                onOpenWhatsAppQr(strings.sendToMySeller, msg)
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        tint = c.success,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${strings.sendToMySeller} (${AppConfig.SELLER_WHATSAPP_DISPLAY})",
                        color = c.success,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPillButton(text = strings.reloadPortal, icon = Icons.Rounded.Refresh, onClick = onRefresh)
                GlassPillButton(
                    text = strings.renewButton,
                    icon = Icons.Rounded.Send,
                    primary = urgent,
                    onClick = {
                        onOpenWhatsAppQr(strings.renewButton, "Hola TiendaTV, consulta sobre mi cuenta: ${activeProfile?.username.orEmpty()}.")
                    }
                )
            }
        }
        item {
            SettingsGroupCard(title = strings.aboutSection) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            focusScale = 1.01f,
                            onClick = onPreviewExpirationReminder
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_fg),
                        contentDescription = AppConfig.APP_NAME,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text(
                            text = AppConfig.APP_NAME,
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "v${AppConfig.APP_VERSION} (Build ${AppConfig.VERSION_CODE})",
                            color = c.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }
    }
}


// ==============================================================================
// SUB-SCREEN 3B: MY BENEFITS & SAVINGS (YouTube Premium style + tiendatv.net CAD calculator)
// ==============================================================================
@Composable
private fun MyBenefitsSubScreen(
    language: AppLanguage,
    accountDetails: XtreamAccountDetails?,
    bStrings: BenefitsStrings,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SubScreenHeader(
                title = bStrings.myBenefitsTitle,
                subtitle = bStrings.myBenefitsSubtitle,
                onBack = onBack
            )
        }
        item {
            BenefitsAndSavingsCards(
                language = language,
                accountDetails = accountDetails,
                bStrings = bStrings
            )
        }
    }
}

@Composable
private fun BenefitsAndSavingsCards(
    language: AppLanguage,
    accountDetails: XtreamAccountDetails?,
    bStrings: BenefitsStrings
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 720
    var stats by remember { mutableStateOf(WatchStatsStore.load(context)) }
    val savings = remember(stats, accountDetails) {
        WatchStatsStore.computeSavings(
            snapshot = stats,
            maxConnections = accountDetails?.maxConnections ?: 1,
            createdAtEpochSec = accountDetails?.createdAtEpochSec
        )
    }

    val monthsRounded = savings.activeMonths.toInt().coerceAtLeast(1)
    val durationSubtitle = when (language) {
        AppLanguage.ES -> if (monthsRounded <= 1) "1er mes (${savings.planTierName})" else "$monthsRounded meses (${savings.planTierName})"
        AppLanguage.PT -> if (monthsRounded <= 1) "1º mês (${savings.planTierName})" else "$monthsRounded meses (${savings.planTierName})"
        AppLanguage.EN -> if (monthsRounded <= 1) "1st month (${savings.planTierName})" else "$monthsRounded months (${savings.planTierName})"
    }
    val savePct = if (savings.replacedYearlyCad > 0.0) {
        ((savings.yearlySavingsCad / savings.replacedYearlyCad) * 100.0).toInt().coerceIn(0, 99)
    } else 0
    val savePctLabel = when (language) {
        AppLanguage.ES -> "Ahorras $savePct%"
        AppLanguage.PT -> "Economize $savePct%"
        AppLanguage.EN -> "Save $savePct%"
    }
    val yearlyBonusLabel = when (language) {
        AppLanguage.ES -> "Ahorra ${WatchStatsStore.formatCad(savings.yearlyPlanBonusSavingsCad)}/año más con el plan Anual"
        AppLanguage.PT -> "Economize ${WatchStatsStore.formatCad(savings.yearlyPlanBonusSavingsCad)}/ano a mais no plano Anual"
        AppLanguage.EN -> "Save ${WatchStatsStore.formatCad(savings.yearlyPlanBonusSavingsCad)}/yr more on the Yearly plan"
    }
    val dayOneTitle = when (language) {
        AppLanguage.ES -> "Tu resumen de actividad aparecerá aquí"
        AppLanguage.PT -> "Seu resumo de atividade aparecerá aqui"
        AppLanguage.EN -> "Your watch activity will appear here"
    }
    val dayOneSubtitle = when (language) {
        AppLanguage.ES -> "Empieza a ver TV, películas o series para medir tus horas, intros saltadas y ahorro frente a rentas de \$4.99 CAD."
        AppLanguage.PT -> "Comece a assistir TV, filmes ou séries para acompanhar suas horas, intros puladas e economia vs. aluguéis de \$4.99 CAD."
        AppLanguage.EN -> "Start watching Live TV, movies, or series to track your hours, intros skipped, and \$4.99 movie rental savings."
    }
    val hasWatchActivity = stats.totalWatchSeconds > 0L ||
        stats.moviesWatchedCount > 0 ||
        stats.episodesWatchedCount > 0 ||
        stats.skipIntroCount > 0

    val leftSummaryColumn: @Composable (Modifier) -> Unit = { colMod ->
        Column(
            modifier = colMod,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Savings Card with visual comparison bars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                c.success.copy(alpha = 0.22f),
                                c.accent.copy(alpha = 0.14f),
                                c.glassSurface.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .border(1.dp, c.success.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${bStrings.estYearlySavingsLabel.uppercase()} · CAD",
                            color = c.success,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        if (savePct > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.success.copy(alpha = 0.22f))
                                    .border(1.dp, c.success.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = savePctLabel,
                                    color = c.success,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "${WatchStatsStore.formatCad(savings.yearlySavingsCad)}/yr",
                                color = c.textPrimary,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${WatchStatsStore.formatCad(savings.monthlySavingsCad)}/mo · $durationSubtitle",
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = bStrings.estSavingsSoFarLabel,
                                color = c.textSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                text = WatchStatsStore.formatCad(savings.estimatedSavingsSoFarCad),
                                color = c.success,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Visual 2-Bar Comparison
                    val barMax = maxOf(savings.replacedYearlyCad, savings.tiendaYearlyCad, 1.0)
                    val elsewhereFrac = (savings.replacedYearlyCad / barMax).toFloat().coerceIn(0.05f, 1f)
                    val tiendaFrac = (savings.tiendaYearlyCad / barMax).toFloat().coerceIn(0.06f, 1f)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = bStrings.whatYoudPayElsewhere,
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${WatchStatsStore.formatCad(savings.replacedYearlyCad)}/yr",
                                color = c.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.glassBorder.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(elsewhereFrac)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.danger.copy(alpha = 0.65f))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = bStrings.withTiendaTvLabel,
                                color = c.success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${WatchStatsStore.formatCad(savings.tiendaYearlyCad)}/yr",
                                color = c.success,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.glassBorder.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(tiendaFrac)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.success)
                            )
                        }
                    }

                    if (!stats.useYearlyPlanRate && savings.yearlyPlanBonusSavingsCad > 0.0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.success.copy(alpha = 0.14f))
                                .border(1.dp, c.success.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = yearlyBonusLabel,
                                color = c.success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Watch Activity 2x2 KPI Grid (or friendly Day-1 state)
            SettingsGroupCard(title = bStrings.benefitsEnjoyedHeader) {
                if (!hasWatchActivity) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = dayOneTitle,
                                color = c.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = dayOneSubtitle,
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    val liveHrs = WatchStatsStore.formatWatchTime(stats.liveWatchSeconds)
                    val vodHrs = WatchStatsStore.formatWatchTime(stats.movieWatchSeconds + stats.seriesWatchSeconds)
                    val rentalSub = if (stats.moviesWatchedCount > 0) {
                        val rentalValue = WatchStatsStore.formatCad(stats.moviesWatchedCount * 4.99)
                        when (language) {
                            AppLanguage.ES -> "~$rentalValue vs. rentas \$4.99"
                            AppLanguage.PT -> "~$rentalValue vs. \$4.99"
                            AppLanguage.EN -> "~$rentalValue vs. \$4.99 rentals"
                        }
                    } else {
                        "—"
                    }
                    val skipVal = if (stats.skipIntroCount > 0) {
                        WatchStatsStore.formatWatchTime(stats.skipIntroSecondsSaved)
                    } else "0 min"
                    val skipSub = if (stats.skipIntroCount > 0) "${stats.skipIntroCount}x" else "Auto Skip"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BenefitsKpiTile(
                            label = bStrings.totalWatchTimeLabel,
                            value = WatchStatsStore.formatWatchTime(stats.totalWatchSeconds),
                            subtitle = "Live $liveHrs · VOD $vodHrs",
                            valueColor = c.accent,
                            modifier = Modifier.weight(1f)
                        )
                        BenefitsKpiTile(
                            label = bStrings.moviesWatchedLabel,
                            value = stats.moviesWatchedCount.toString(),
                            subtitle = rentalSub,
                            valueColor = if (stats.moviesWatchedCount > 0) c.success else c.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BenefitsKpiTile(
                            label = bStrings.episodesWatchedLabel,
                            value = stats.episodesWatchedCount.toString(),
                            subtitle = "Series",
                            valueColor = c.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        BenefitsKpiTile(
                            label = bStrings.introsSkippedLabel,
                            value = skipVal,
                            subtitle = skipSub,
                            valueColor = c.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    val rightCalculatorColumn: @Composable (Modifier) -> Unit = { colMod ->
        Column(modifier = colMod) {
            SettingsGroupCard(title = bStrings.servicesReplacedHeader) {
                Text(
                    text = bStrings.servicesReplacedHint,
                    color = c.textSecondary,
                    fontSize = 12.5.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                val yearlyPlanPrice = when (savings.screenCount) {
                    3 -> "\$400/yr"
                    2 -> "\$300/yr"
                    else -> "\$200/yr"
                }
                val monthlyPlanPrice = when (savings.screenCount) {
                    3 -> "\$50/mo"
                    2 -> "\$40/mo"
                    else -> "\$25/mo"
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(
                        text = "${bStrings.planRateYearly} ($yearlyPlanPrice)",
                        primary = stats.useYearlyPlanRate,
                        horizontalPadding = 12.dp,
                        verticalPadding = 7.dp,
                        onClick = { stats = WatchStatsStore.setUseYearlyPlanRate(context, true) }
                    )
                    GlassPillButton(
                        text = "${bStrings.planRateMonthly} ($monthlyPlanPrice)",
                        primary = !stats.useYearlyPlanRate,
                        horizontalPadding = 12.dp,
                        verticalPadding = 7.dp,
                        onClick = { stats = WatchStatsStore.setUseYearlyPlanRate(context, false) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                val serviceRows = if (isWideScreen) {
                    WatchStatsStore.SAVINGS_SERVICES.chunked(2)
                } else {
                    WatchStatsStore.SAVINGS_SERVICES.map { listOf(it) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    serviceRows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { svc ->
                                val checked = stats.selectedServiceIds.contains(svc.id)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (checked) c.accent.copy(alpha = 0.14f) else c.glassSurface.copy(alpha = 0.45f))
                                        .border(
                                            width = 1.dp,
                                            color = if (checked) c.accent.copy(alpha = 0.50f) else c.glassBorder,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .tvFocusable(
                                            shape = RoundedCornerShape(12.dp),
                                            focusScale = 1.02f,
                                            onClick = { stats = WatchStatsStore.toggleService(context, svc.id) }
                                        )
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = c.success,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, c.textSecondary.copy(alpha = 0.55f), CircleShape)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = svc.localizedName(language),
                                            color = c.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = svc.localizedSubtitle(language),
                                            color = c.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = String.format(Locale.US, "\$%.2f", svc.monthlyCad),
                                        color = if (checked) c.textPrimary else c.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (isWideScreen && pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bStrings.savingsReferenceNote,
                    color = c.textSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (isWideScreen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            leftSummaryColumn(Modifier.weight(0.47f))
            rightCalculatorColumn(Modifier.weight(0.53f))
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            leftSummaryColumn(Modifier.fillMaxWidth())
            rightCalculatorColumn(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BenefitsKpiTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.glassSurface.copy(alpha = 0.55f))
            .border(1.dp, c.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = c.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = c.textSecondary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ==============================================================================
// SUB-SCREEN 4: LINK DEVICES (Cross-Device Sync)
// ==============================================================================
@Composable
private fun LinkDevicesSubScreen(
    currentCode: String,
    syncBusy: Boolean,
    syncStatusMessage: String?,
    strings: AppStrings,
    onBack: () -> Unit,
    onGenerateCode: () -> Unit,
    onLinkCode: (String) -> Unit
) {
    val c = LocalTiendaColors.current
    var inputCode by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { SubScreenHeader(title = strings.linkDevices, subtitle = strings.linkSubtitle, onBack = onBack) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left card: Generate code
                GlassCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = strings.showCodeHeader,
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        if (currentCode.isNotBlank()) {
                            Text(
                                text = currentCode,
                                color = c.accent,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 4.sp
                            )
                        }
                        GlassPillButton(
                            text = if (syncBusy) "..." else strings.generateCode,
                            icon = Icons.Rounded.QrCode2,
                            primary = true,
                            onClick = onGenerateCode
                        )
                    }
                }
                // Right card: Enter code + Link
                GlassCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = strings.alreadyHaveCode,
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        TvClickToEditField(
                            value = inputCode,
                            placeholder = strings.codePlaceholder,
                            onValueChange = { inputCode = it.uppercase(Locale.ROOT).take(8) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassPillButton(
                            text = if (syncBusy) "..." else strings.linkButton,
                            icon = Icons.Rounded.Link,
                            primary = true,
                            onClick = { if (inputCode.isNotBlank()) onLinkCode(inputCode) }
                        )
                    }
                }
            }
        }
        if (!syncStatusMessage.isNullOrBlank()) {
            item {
                Text(
                    text = syncStatusMessage,
                    color = c.accent,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ==============================================================================
// SUB-SCREEN 5: NETWORK DIAGNOSTICS (4-Card Live Latency Check)
// ==============================================================================
@Composable
private fun NetworkDiagnosticsSubScreen(
    diag: NetworkDiagResult?,
    running: Boolean,
    showStatsOverlay: Boolean,
    strings: AppStrings,
    onBack: () -> Unit,
    onTestAgain: () -> Unit,
    onToggleStatsOverlay: () -> Unit
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val testAgainFocus = remember { FocusRequester() }
    val streamDiag by StreamDiagnostics.snapshot.collectAsState()
    var netInfo by remember { mutableStateOf(NetworkProbe.inspect(context)) }
    var lastCrash by remember { mutableStateOf(CrashReporter.readLastCrash(context)) }

    LaunchedEffect(running) {
        if (!running) {
            netInfo = NetworkProbe.inspect(context)
        }
    }

    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { testAgainFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 14.dp, bottom = 14.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned Header Row: Back + Title on left, Stats HUD toggle + Test Again pinned on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SubScreenHeader(title = strings.diagnosticsMenu, subtitle = strings.diagSubtitle, onBack = onBack)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassPillButton(
                    text = if (showStatsOverlay) "Stats HUD: ON" else "Stats HUD: OFF",
                    horizontalPadding = 12.dp,
                    verticalPadding = 8.dp,
                    onClick = onToggleStatsOverlay
                )
                GlassPillButton(
                    text = if (running) "..." else strings.testAgain,
                    icon = Icons.Rounded.Refresh,
                    primary = true,
                    modifier = Modifier.focusRequester(testAgainFocus),
                    onClick = {
                        netInfo = NetworkProbe.inspect(context)
                        onTestAgain()
                    }
                )
            }
        }

        // Compact 4-Column Status Strip (Ping + Jitter + Plan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val inetSub = when {
                running -> "..."
                diag != null && diag.internetJitterMs > 0L -> "${diag.internetMs}ms (±${diag.internetJitterMs})"
                diag != null -> "${diag.internetMs} ms"
                else -> "-"
            }
            val playlistSub = when {
                running -> "..."
                diag != null && diag.playlistJitterMs > 0L -> "${diag.playlistMs}ms (±${diag.playlistJitterMs})"
                diag != null -> "${diag.playlistMs} ms"
                else -> "-"
            }
            DiagStatusCard(
                icon = Icons.Rounded.Wifi,
                title = strings.internetCheck,
                subtitle = inetSub,
                ok = diag?.internetOk == true,
                modifier = Modifier.weight(1f)
            )
            DiagStatusCard(
                icon = Icons.Rounded.Cloud,
                title = strings.tiendatvServerCheck,
                subtitle = if (running) "..." else if (diag != null) "${diag.tiendatvMs} ms" else "-",
                ok = diag?.tiendatvOk == true,
                modifier = Modifier.weight(1f)
            )
            DiagStatusCard(
                icon = Icons.Rounded.Dns,
                title = strings.playlistServerCheck,
                subtitle = playlistSub,
                ok = diag?.playlistOk == true,
                modifier = Modifier.weight(1f)
            )
            DiagStatusCard(
                icon = Icons.Rounded.Verified,
                title = strings.planCheck,
                subtitle = if (running) "..." else diag?.planSummary ?: "-",
                ok = diag?.planOk == true,
                modifier = Modifier.weight(1f)
            )
        }

        // Compact Hardware Network & Throughput Strip (Wi-Fi 2.4/5GHz, Signal dBm, VPN ON/OFF, Download Mbps)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.glassSurface)
                .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Network: ${netInfo.formattedSummary()}",
                color = if (netInfo.vpnActive) c.accent else c.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val backupPart = when {
                diag != null && diag.backupServerMs > 0L -> "  |  Backup DNS: ${diag.backupServerMs}ms"
                else -> ""
            }
            val dlText = when {
                running -> "Speed: ..."
                diag != null && diag.downloadMbps > 0.1 -> "Speed: ${String.format(Locale.US, "%.1f", diag.downloadMbps)} Mbps$backupPart"
                else -> "Speed: -$backupPart"
            }
            Text(
                text = dlText,
                color = c.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Scrollable Forensic Area: Stream Diagnostics + optional Crash Black-Box
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SettingsGroupCard(title = strings.diagnosticsSection.uppercase()) {
                    if (streamDiag.title.isBlank()) {
                        Text(strings.diagnosticsEmpty, color = c.textSecondary, fontSize = 13.sp)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val engLabel = streamDiag.engineFormat.ifBlank { "ExoPlayer" }
                            Text(
                                text = "${streamDiag.title} | $engLabel | ${streamDiag.serverHost.ifBlank { "-" }} | Buffer: ${streamDiag.bufferPreset}",
                                color = c.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            GlassPillButton(
                                text = strings.clearLog,
                                horizontalPadding = 12.dp,
                                verticalPadding = 6.dp,
                                onClick = { StreamDiagnostics.clear() }
                            )
                        }
                        val fpsText = if (streamDiag.videoFps > 0) " @${streamDiag.videoFps}fps" else ""
                        val streamBrText = if (streamDiag.streamBitrateMbps > 0.1) " (${String.format(Locale.US, "%.1f", streamDiag.streamBitrateMbps)} Mbps)" else ""
                        Text(
                            text = "Video: ${streamDiag.videoInfo.ifBlank { "-" }}$fpsText$streamBrText | Audio: ${streamDiag.audioInfo.ifBlank { "-" }}",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Decoder: ${streamDiag.decoderName.ifBlank { "-" }} | RAM: ${streamDiag.heapUsedMb}/${streamDiag.heapMaxMb} MB",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Net: ${String.format(Locale.US, "%.1f", streamDiag.lastSpeedMbps)} Mbps (peak ${String.format(Locale.US, "%.1f", streamDiag.peakSpeedMbps)} Mbps) | Stalls: ${streamDiag.stallCount} | Reconnects: ${streamDiag.reconnectCount} | Net Err: ${streamDiag.loadErrorCount} | Drop: ${streamDiag.droppedFrames}",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (streamDiag.events.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.glassSurface)
                                    .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                streamDiag.events.take(12).forEach { line ->
                                    Text(
                                        text = line,
                                        color = c.textPrimary.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (lastCrash != null) {
                item {
                    SettingsGroupCard(title = "LAST CRASH BLACK-BOX") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lastCrash.orEmpty(),
                                color = c.danger,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            GlassPillButton(
                                text = strings.clearAction,
                                horizontalPadding = 12.dp,
                                verticalPadding = 6.dp,
                                onClick = {
                                    CrashReporter.clearLastCrash(context)
                                    lastCrash = null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagStatusCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (ok) Color(0xFF10B981) else c.danger)
            )
        }
    }
}

// ==============================================================================
// SUB-SCREEN 6: EDIT / HIDE CATEGORIES (Live TV / Movies / Series)
// ==============================================================================
@Composable
private fun ManageCategoriesSubScreen(
    activeProfileId: Long,
    language: AppLanguage,
    contentLanguageFilter: ContentLanguageFilter,
    hiddenKeys: Set<String>,
    allRawCategoriesByType: Map<String, List<CategoryEntity>>,
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectContentLanguage: (ContentLanguageFilter) -> Unit,
    onToggleHidden: (type: String, categoryId: String) -> Unit,
    onShowAll: (type: String) -> Unit
) {
    val c = LocalTiendaColors.current
    var selectedType by remember { mutableStateOf(MediaType.LIVE) }
    val cats = allRawCategoriesByType[selectedType].orEmpty()

    val filterTitle = when (language) {
        AppLanguage.ES -> "Idioma de canales en vivo"
        AppLanguage.PT -> "Idioma dos canais ao vivo"
        AppLanguage.EN -> "Live TV channel language"
    }
    val filterHint = when (language) {
        AppLanguage.ES -> "Aplica solo a TV en vivo (Películas y Series priorizan tu idioma arriba automáticamente)."
        AppLanguage.PT -> "Aplica-se apenas à TV ao vivo (Filmes e Séries priorizam seu idioma no topo)."
        AppLanguage.EN -> "Applies to Live TV only (Movies & Series stay visible and prioritize your language at the top)."
    }
    val optAll = when (language) {
        AppLanguage.ES -> "Todos"
        AppLanguage.PT -> "Todos"
        AppLanguage.EN -> "All"
    }
    val optEs = when (language) {
        AppLanguage.ES -> "Solo Español"
        AppLanguage.PT -> "Só Espanhol"
        AppLanguage.EN -> "Spanish Only"
    }
    val optEn = when (language) {
        AppLanguage.ES -> "Solo Inglés"
        AppLanguage.PT -> "Só Inglês"
        AppLanguage.EN -> "English Only"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 18.dp, bottom = 20.dp, start = 14.dp, end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = strings.manageCategories,
            subtitle = strings.categoriesManageSubtitle,
            onBack = onBack
        )
        SettingsGroupCard(title = filterTitle.uppercase()) {
            Text(
                text = filterHint,
                color = c.textSecondary,
                fontSize = 12.5.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPillButton(
                    text = optAll,
                    primary = contentLanguageFilter == ContentLanguageFilter.ALL,
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp,
                    onClick = { onSelectContentLanguage(ContentLanguageFilter.ALL) }
                )
                GlassPillButton(
                    text = optEs,
                    primary = contentLanguageFilter == ContentLanguageFilter.ES,
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp,
                    onClick = { onSelectContentLanguage(ContentLanguageFilter.ES) }
                )
                GlassPillButton(
                    text = optEn,
                    primary = contentLanguageFilter == ContentLanguageFilter.EN,
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp,
                    onClick = { onSelectContentLanguage(ContentLanguageFilter.EN) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(text = strings.navLive, primary = selectedType == MediaType.LIVE, onClick = { selectedType = MediaType.LIVE })
                GlassPillButton(text = strings.navMovies, primary = selectedType == MediaType.MOVIE, onClick = { selectedType = MediaType.MOVIE })
                GlassPillButton(text = strings.navSeries, primary = selectedType == MediaType.SERIES, onClick = { selectedType = MediaType.SERIES })
            }
            GlassPillButton(
                text = strings.showAllCategories,
                horizontalPadding = 14.dp,
                verticalPadding = 8.dp,
                onClick = { onShowAll(selectedType) }
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(cats, key = { it.uid }) { cat ->
                val key = "$activeProfileId|$selectedType|${cat.categoryId}"
                val isLangFiltered = selectedType == MediaType.LIVE && !CategoryLanguageFilter.isCategoryAllowed(cat.name, contentLanguageFilter)
                val isHidden = hiddenKeys.contains(key) || isLangFiltered
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            shape = shape,
                            focusScale = 1.01f,
                            onClick = { onToggleHidden(selectedType, cat.categoryId) }
                        )
                        .clip(shape)
                        .background(if (isHidden) c.glassSurface.copy(alpha = 0.45f) else c.glassSurface)
                        .border(1.dp, if (isHidden) c.glassBorder else c.accent.copy(alpha = 0.45f), shape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (isHidden) c.textSecondary else c.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    val displayCatName = if (language == AppLanguage.EN && selectedType != MediaType.LIVE) {
                        CategoryLanguageFilter.localizeVodCategoryToEnglish(cat.name)
                    } else {
                        cat.name
                    }
                    Text(
                        text = displayCatName,
                        color = if (isHidden) c.textSecondary else c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = if (isHidden) FontWeight.Normal else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = !isHidden,
                        onCheckedChange = { onToggleHidden(selectedType, cat.categoryId) },
                        modifier = Modifier.focusProperties { canFocus = false },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                    )
                }
            }
        }
    }
}

// ==============================================================================
// SHARED SAFEONE-STYLE SETTINGS COMPONENTS
// ==============================================================================
@Composable
private fun SubScreenHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    autoFocusBack: Boolean = true
) {
    val c = LocalTiendaColors.current
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(autoFocusBack) {
        if (autoFocusBack) {
            if (runCatching { backFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            repeat(6) {
                withFrameNanos { }
                if (runCatching { backFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(backFocus)
                    .tvFocusable(shape = CircleShape, focusScale = 1.08f, onClick = onBack)
                    .clip(CircleShape)
                    .background(c.glassSurfaceElevated)
                    .border(1.dp, c.glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.textPrimary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = c.textSecondary,
                fontSize = 13.5.sp
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val c = LocalTiendaColors.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                color = c.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            content()
        }
    }
}

@Composable
private fun SettingsChevronRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalTiendaColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(shape = shape, focusScale = 1.01f, onClick = onClick)
            .clip(shape)
            .background(c.glassSurface)
            .border(1.dp, c.glassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            color = c.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = c.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = c.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ThemeSwatchGrid(
    presets: List<AppThemePreset>,
    selectedThemeId: String,
    onSelectTheme: (String) -> Unit
) {
    val c = LocalTiendaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.chunked(4).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPresets.forEach { preset ->
                    val selected = preset.id.equals(selectedThemeId, ignoreCase = true)
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusable(shape = shape, focusScale = 1.03f, onClick = { onSelectTheme(preset.id) })
                            .clip(shape)
                            .background(if (selected) c.accentSoft else c.glassSurface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) c.accent else c.glassBorder,
                                shape = shape
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (preset.isDark) Color(0xFF0E1016) else Color.White)
                                .padding(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(preset.dotColor)
                            )
                        }
                        Text(
                            text = preset.label,
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color? = null
) {
    val c = LocalTiendaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.textSecondary, fontSize = 14.sp)
        Text(value, color = valueColor ?: c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = shape, focusScale = 1.01f, onClick = { onCheckedChange(!checked) })
            .clip(shape)
            .background(c.glassSurface)
            .border(1.dp, c.glassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = c.textSecondary, fontSize = 12.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.focusProperties { canFocus = false },
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
        )
    }
}

@Composable
private fun TvClickToEditField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    var isEditing by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    var returnFocus by remember { mutableStateOf(false) }
    val pillFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current

    LaunchedEffect(isEditing, returnFocus) {
        if (isEditing) {
            hadFocus = false
            delay(40L)
            runCatching { fieldFocus.requestFocus() }
            kb?.show()
        } else {
            kb?.hide()
            if (returnFocus) {
                delay(50L)
                runCatching { pillFocus.requestFocus() }
                returnFocus = false
            }
        }
    }

    val shape = RoundedCornerShape(14.dp)
    if (!isEditing) {
        Row(
            modifier = modifier
                .focusRequester(pillFocus)
                .tvFocusable(shape = shape, focusScale = 1.01f, onClick = { isEditing = true })
                .clip(shape)
                .background(c.glassSurfaceElevated)
                .border(1.dp, c.glassBorder, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value.ifEmpty { placeholder },
                color = if (value.isEmpty()) c.textSecondary else c.textPrimary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(c.glassSurfaceElevated)
                .border(2.dp, c.accent, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = c.textSecondary, fontSize = 14.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        kb?.hide()
                        returnFocus = true
                        isEditing = false
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .onFocusChanged { st ->
                        if (st.isFocused) hadFocus = true else if (hadFocus) isEditing = false
                    }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.key == Key.DirectionDown || ev.key == Key.Back)
                        ) {
                            kb?.hide()
                            returnFocus = true
                            isEditing = false
                            true
                        } else false
                    }
            )
        }
    }
}
