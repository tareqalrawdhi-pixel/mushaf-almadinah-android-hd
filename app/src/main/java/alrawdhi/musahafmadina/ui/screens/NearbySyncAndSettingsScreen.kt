package alrawdhi.musahafmadina.ui.screens

import alrawdhi.musahafmadina.BuildConfig
import alrawdhi.musahafmadina.data.local.UserPreferences
import alrawdhi.musahafmadina.data.model.PageFrameStyle
import alrawdhi.musahafmadina.data.model.ReadingDisplayMode
import alrawdhi.musahafmadina.data.model.ReadingThemeMode
import alrawdhi.musahafmadina.sync.NearbySyncStatus
import alrawdhi.musahafmadina.sync.NearbySyncUiState
import alrawdhi.musahafmadina.ui.MushafViewModel
import alrawdhi.musahafmadina.ui.components.IslamicGeometricWatermark
import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import alrawdhi.musahafmadina.ui.theme.themePreviewColors
import alrawdhi.musahafmadina.update.AppUpdateManager
import alrawdhi.musahafmadina.update.AppUpdateUiState
import alrawdhi.musahafmadina.update.UpdateDownloadStatus
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private const val WEB_APP_URL = AppUpdateManager.OFFICIAL_SITE_URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbySyncAndSettingsScreen(
    viewModel: MushafViewModel,
    preferences: UserPreferences,
    nearbySyncState: NearbySyncUiState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMushafTokens.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val reciterSummaries by viewModel.reciterStorageSummaries.collectAsStateWithLifecycle()
    val migrationProgress by viewModel.migrationProgress.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val updateDownloadProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
    val companionLookupBusy by viewModel.companionLookupBusy.collectAsStateWithLifecycle()

    var showStorageSheet by remember { mutableStateOf(false) }
    var showAllRecitersSheet by remember { mutableStateOf(false) }
    var pendingNearbyCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val nearbyPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }.toTypedArray()
    }

    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingNearbyCallback?.invoke()
        pendingNearbyCallback = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateDailyReminder(true, preferences.reminderHour, preferences.reminderMinute)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importSyncFile(context, uri)
        }
    }

    val importAudioZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAudioZipFromUri(context, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "الإعدادات والتخزين والمزامنة",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.pageBackground)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            IslamicGeometricWatermark()

            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                // Quick-Jump Category Pills Bar for instant visual navigation
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(0) } },
                            leadingIcon = { Icon(Icons.Rounded.ColorLens, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("المظهر والتصفح") }
                        )
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(1) } },
                            leadingIcon = { Icon(Icons.Rounded.SdStorage, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("التخزين والتلاوات") }
                        )
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(2) } },
                            leadingIcon = { Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("المزامنة والنقل القريب") }
                        )
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(3) } },
                            leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("التنبيهات") }
                        )
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(4) } },
                            leadingIcon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("التحديثات") }
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    // 0. Reading Appearance & Swipe Behavior
                    item(key = "appearance") {
                        SectionCard(
                            title = "مظهر المصحف والتصفح",
                            subtitle = "ألوان القراءة، وضع العرض، البرواز، واتجاه السحب",
                            icon = Icons.Rounded.ColorLens,
                            accentColor = MaterialTheme.colorScheme.primary
                        ) {
                            Text("اختر ثيم القراءة المفضل:", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ReadingThemeMode.entries.forEach { mode ->
                                    val selected = preferences.themeMode == mode
                                    val preview = themePreviewColors(mode)
                                    Surface(
                                        onClick = { viewModel.setThemeMode(mode) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        border = BorderStroke(
                                            width = if (selected) 1.8.dp else 0.9.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else tokens.frameGold.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .width(108.dp)
                                            .testTag("theme_option_${mode.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(preview.paper)
                                                    .border(1.5.dp, preview.accent, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(preview.accent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (selected) {
                                                        Icon(
                                                            Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = preview.paper,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = mode.arabicLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (mode.isDark) "ليلي" else "نهاري",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            Text("وضع عرض الآيات:", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReadingDisplayMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.displayMode == mode,
                                        onClick = { viewModel.setDisplayMode(mode) },
                                        label = { Text(mode.arabicLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(2.dp))
                            Text("برواز صفحة المصحف:", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PageFrameStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = preferences.pageFrameStyle == style,
                                        onClick = { viewModel.setPageFrameStyle(style) },
                                        label = { Text(style.shortLabel) }
                                    )
                                }
                            }

                            if (preferences.displayMode == ReadingDisplayMode.FLEXIBLE_TEXT) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "حجم الخط في الوضع المرن: ${preferences.flexibleFontSizeSp.roundToInt()} sp",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Slider(
                                    value = preferences.flexibleFontSizeSp,
                                    onValueChange = { viewModel.setFlexibleFontSize(it) },
                                    valueRange = 18f..36f
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            SettingsSwitchRow(
                                title = "اتجاه السحب في الوضع الطولي",
                                subtitle = if (!preferences.reversePortraitSwipe) {
                                    "الافتراضي: السحب لليمين يتقدم، ولليسار يرجع"
                                } else {
                                    "معكوس: السحب لليسار يتقدم، ولليمين يرجع"
                                },
                                checked = preferences.reversePortraitSwipe,
                                onCheckedChange = { viewModel.setReversePortraitSwipe(it) }
                            )
                        }
                    }

                    // 1. Storage Location, Migration & Offline Playback
                    item(key = "storage") {
                        val activeStats = storageStats.firstOrNull { it.mode == preferences.audioStorageMode }
                        val totalStoredBytes = reciterSummaries.sumOf { it.totalBytes }
                        SectionCard(
                            title = "التخزين والتلاوات والتشغيل أوفلاين",
                            subtitle = "تحديد مكان حفظ الملفات الصوتية، نقلها، وحماية الباقة",
                            icon = Icons.Rounded.SdStorage,
                            accentColor = Color(0xFF0E7A4B)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0E7A4B).copy(alpha = 0.08f),
                                border = BorderStroke(0.9.dp, Color(0xFF0E7A4B).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "مسار الحفظ النشط حالياً:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF0E7A4B),
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (activeStats != null && activeStats.availableBytes > 0L) {
                                            Text(
                                                text = "المتاح: ${formatBytesCompact(activeStats.availableBytes)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${preferences.audioStorageMode.arabicLabel} • ${activeStats?.pathLabel ?: preferences.audioStorageMode.subtitle}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (migrationProgress.isMigrating) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "جاري النقل (${migrationProgress.movedCount}/${migrationProgress.totalCount}): ${migrationProgress.statusText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        val prog = if (migrationProgress.totalCount > 0) {
                                            migrationProgress.movedCount.toFloat() / migrationProgress.totalCount.toFloat()
                                        } else 0f
                                        LinearProgressIndicator(
                                            progress = { prog.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Button(
                                        onClick = { showStorageSheet = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 46.dp)
                                            .testTag("settings_open_storage_migration_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("تغيير مكان الحفظ / نقل التلاوات المحفوظة")
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            SettingsSwitchRow(
                                title = "التنزيل عبر الواي فاي فقط",
                                subtitle = "تأجيل تحميل التلاوات الجديدة حتى الاتصال بشبكة Wi-Fi",
                                icon = Icons.Rounded.Wifi,
                                checked = preferences.downloadWifiOnly,
                                onCheckedChange = { viewModel.setDownloadWifiOnly(it) },
                                testTag = "settings_wifi_only_switch"
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            SettingsSwitchRow(
                                title = "وضع عدم الاتصال فقط (إيقاف البث)",
                                subtitle = "تشغيل السور والآيات المحفوظة على الجهاز فقط دون سحب بيانات إنترنت",
                                icon = Icons.Rounded.OfflinePin,
                                checked = preferences.offlineOnlyPlayback,
                                onCheckedChange = { viewModel.setOfflineOnlyPlayback(it) },
                                testTag = "settings_offline_only_switch"
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "مساحة كل القراء المحملين (${reciterSummaries.size})",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = if (reciterSummaries.isEmpty()) {
                                            "لا توجد تلاوات محملة حالياً"
                                        } else {
                                            "الحجم الإجمالي: ${formatBytesCompact(totalStoredBytes)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showAllRecitersSheet = true },
                                    modifier = Modifier.testTag("settings_manage_reciters_storage_button")
                                ) {
                                    Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إدارة / حذف")
                                }
                            }
                        }
                    }

                    // 2. Nearby Device Sync Only (Data + Audio Bundles)
                    item(key = "nearby") {
                        SectionCard(
                            title = "المزامنة والنقل القريب (بدون إنترنت)",
                            subtitle = "نقل العلامات والملاحظات أو السور والتلاوات الصوتية مباشرة بين أجهزتك",
                            icon = Icons.Rounded.Devices,
                            accentColor = tokens.frameGold
                        ) {
                            val statusText = when (val st = nearbySyncState.status) {
                                NearbySyncStatus.Idle -> "جاهز للإرسال أو الاستقبال القريب (بيانات أو تلاوات)"
                                NearbySyncStatus.Advertising -> "جاري البث للأجهزة القريبة... افتح «استقبال قريب» في الجهاز الآخر"
                                NearbySyncStatus.Discovering -> "جاري البحث عن أجهزة قريبة..."
                                is NearbySyncStatus.Connecting -> "جاري الاتصال بـ ${st.deviceName}..."
                                is NearbySyncStatus.Connected -> "متصل بـ ${st.deviceName}"
                                is NearbySyncStatus.Success -> st.message
                                is NearbySyncStatus.Error -> st.message
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(statusText, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (!nearbySyncState.activeTransferDescription.isNullOrBlank()) {
                                        Text(
                                            text = nearbySyncState.activeTransferDescription,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    val pct = nearbySyncState.transferProgressPercent
                                    if (pct != null) {
                                        LinearProgressIndicator(
                                            progress = { pct / 100f },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "جاري النقل: $pct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            if (nearbySyncState.status is NearbySyncStatus.Error) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "تأكد من تشغيل أجهزة الراديو في التابلت والهاتف:",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "يلزم تفعيل الواي فاي والبلوتوث و«الموقع الجغرافي GPS» في أندرويد لكي يتصل الجهازان ببعضهما، أو يمكنك استخدام خيار مشاركة/استيراد الملفات أدناه.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("ضبط الموقع", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("ضبط الواي فاي", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        pendingNearbyCallback = { viewModel.startNearbySend() }
                                        nearbyPermissionLauncher.launch(nearbyPermissions)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("nearby_send_button")
                                ) {
                                    Text("إرسال العلامات")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingNearbyCallback = { viewModel.startNearbyReceive() }
                                        nearbyPermissionLauncher.launch(nearbyPermissions)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("nearby_receive_button")
                                ) {
                                    Text("استقبال قريب")
                                }
                            }

                            if (nearbySyncState.status !is NearbySyncStatus.Idle) {
                                OutlinedButton(
                                    onClick = { viewModel.stopNearbySync() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("إيقاف الاتصال القريب")
                                }
                            }

                            nearbySyncState.discoveredDevices.forEach { device ->
                                Surface(
                                    onClick = { viewModel.connectNearbyDevice(device) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(device.name, style = MaterialTheme.typography.titleSmall)
                                        Text("اتصال", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("أو عبر مشاركة/استيراد الملفات (Quick Share / واتساب / ملفات):", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.exportSyncFile(context) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تصدير العلامات")
                                }
                                OutlinedButton(
                                    onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("استيراد العلامات")
                                }
                            }
                            OutlinedButton(
                                onClick = { importAudioZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_import_audio_zip_button")
                            ) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("استيراد حزمة تلاوات صوتية (.zip) من جهاز آخر")
                            }
                        }
                    }

                    // 3. Daily Reading Reminders
                    item(key = "reminders") {
                        SectionCard(
                            title = "التنبيهات اليومية والورد",
                            subtitle = "تنبيه يومي للورد وتذكير سورة الكهف يوم الجمعة",
                            icon = Icons.Rounded.NotificationsActive,
                            accentColor = MaterialTheme.colorScheme.secondary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تذكير الورد اليومي", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "الساعة %02d:%02d يومياً",
                                            preferences.reminderHour,
                                            preferences.reminderMinute
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Switch(
                                    checked = preferences.dailyReminderEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.updateDailyReminder(enabled, preferences.reminderHour, preferences.reminderMinute)
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_reminder_switch")
                                )
                            }

                            if (preferences.dailyReminderEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextHour = (preferences.reminderHour + 1) % 24
                                            viewModel.updateDailyReminder(true, nextHour, preferences.reminderMinute)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("الساعة: ${preferences.reminderHour}")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val nextMin = (preferences.reminderMinute + 15) % 60
                                            viewModel.updateDailyReminder(true, preferences.reminderHour, nextMin)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("الدقيقة: ${preferences.reminderMinute}")
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            SettingsSwitchRow(
                                title = "تذكير سورة الكهف (يوم الجمعة)",
                                subtitle = "إشعار صباح كل جمعة لفتح صفحة سورة الكهف",
                                checked = preferences.fridayKahfReminderEnabled,
                                onCheckedChange = { viewModel.updateFridayKahfReminder(it) }
                            )
                        }
                    }

                    // 4. App Version, In-App Updates & Companion Edition
                    item(key = "updates") {
                        SectionCard(
                            title = "تحديث التطبيق والإصدارات",
                            subtitle = "الإصدار الحالي لنسخة HD: ${BuildConfig.VERSION_NAME} (بناء ${BuildConfig.VERSION_CODE})",
                            icon = Icons.Rounded.SystemUpdate,
                            accentColor = Color(0xFF0E7A4B)
                        ) {
                            val isCompanionDownload = updateDownloadProgress.targetTitle == AppUpdateManager.COMPANION_APP_TITLE
                            if (!isCompanionDownload) {
                            when (updateDownloadProgress.status) {
                                UpdateDownloadStatus.DOWNLOADING -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "جاري تنزيل ${updateDownloadProgress.targetTitle} (v${updateDownloadProgress.versionName}) — ${updateDownloadProgress.progressPercent}%",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            LinearProgressIndicator(
                                                progress = { (updateDownloadProgress.progressPercent / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            if (updateDownloadProgress.totalBytes > 0L) {
                                                Text(
                                                    text = "${formatBytesCompact(updateDownloadProgress.downloadedBytes)} / ${formatBytesCompact(updateDownloadProgress.totalBytes)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                UpdateDownloadStatus.COMPLETED -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF0E7A4B).copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, Color(0xFF0E7A4B).copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "اكتمل تنزيل ${updateDownloadProgress.targetTitle} (v${updateDownloadProgress.versionName}) وهو جاهز للتثبيت",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color(0xFF0E7A4B)
                                            )
                                            Button(
                                                onClick = { viewModel.installDownloadedUpdate() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("install_downloaded_update_button")
                                            ) {
                                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("تثبيت ${updateDownloadProgress.targetTitle} الآن")
                                            }
                                        }
                                    }
                                }

                                UpdateDownloadStatus.FAILED -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = updateDownloadProgress.errorMessage ?: "تعذر إكمال تنزيل ملف التحديث.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                UpdateDownloadStatus.IDLE -> Unit
                            }
                            }

                            when (val st = appUpdateState) {
                                AppUpdateUiState.Idle -> {
                                    Text(
                                        text = "اضغط للتحقق من توفر إصدار أحدث لنسخة «القرآن الكريم ـ دقة HD» وتنزيله مباشرة داخل التطبيق.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AppUpdateUiState.Checking -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.4.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "جاري البحث عن تحديثات نسخة HD...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                is AppUpdateUiState.UpToDate -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF0E7A4B).copy(alpha = 0.10f),
                                        border = BorderStroke(0.9.dp, Color(0xFF0E7A4B).copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF0E7A4B),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "التطبيق محدث إلى أحدث إصدار (v${st.currentVersionName})",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color(0xFF0E7A4B)
                                            )
                                        }
                                    }
                                }

                                is AppUpdateUiState.UpdateAvailable -> {
                                    val rel = st.release
                                    val hasDirectApk = AppUpdateManager.isTrustedHttpsUrl(rel.apkUrl) ||
                                        AppUpdateManager.isTrustedHttpsUrl(rel.alternateApkUrl)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = tokens.frameGold.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, tokens.frameGold.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.NewReleases,
                                                    contentDescription = null,
                                                    tint = tokens.frameGold
                                                )
                                                Text(
                                                    text = "يتوفر تحديث جديد: v${rel.versionName}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (rel.releaseNotes.isNotBlank()) {
                                                Text(
                                                    text = rel.releaseNotes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (!rel.sha256.isNullOrBlank()) {
                                                Text(
                                                    text = "SHA-256: ${rel.sha256.take(16)}...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (updateDownloadProgress.status != UpdateDownloadStatus.DOWNLOADING &&
                                                updateDownloadProgress.status != UpdateDownloadStatus.COMPLETED
                                            ) {
                                                Button(
                                                    onClick = {
                                                        if (hasDirectApk) {
                                                            viewModel.startInAppUpdateDownload(rel)
                                                        } else if (AppUpdateManager.isTrustedHttpsUrl(rel.releasePageUrl)) {
                                                            runCatching {
                                                                context.startActivity(
                                                                    Intent(Intent.ACTION_VIEW, Uri.parse(rel.releasePageUrl))
                                                                )
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("download_app_update_button")
                                                ) {
                                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        if (hasDirectApk) "تنزيل وتحديث داخل التطبيق (v${rel.versionName})"
                                                        else "فتح صفحة التحديث (v${rel.versionName})"
                                                    )
                                                }
                                            }
                                            if (AppUpdateManager.isTrustedHttpsUrl(rel.releasePageUrl)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(rel.releasePageUrl))
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 46.dp)
                                                        .testTag("open_release_page_button")
                                                ) {
                                                    Text("عرض صفحة الإصدار على GitHub")
                                                }
                                            }
                                        }
                                    }
                                }

                                is AppUpdateUiState.Error -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = st.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.checkForAppUpdate() },
                                enabled = appUpdateState !is AppUpdateUiState.Checking,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("check_app_update_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("البحث عن تحديث لنسخة HD")
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            // Companion Edition Card: القرآن الكريم ـ المدينة المنورة
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                                border = BorderStroke(0.9.dp, tokens.frameGold.copy(alpha = 0.42f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoStories,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "النسخة الأخرى: ${AppUpdateManager.COMPANION_APP_TITLE}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "يمكنك تثبيت تطبيق «${AppUpdateManager.COMPANION_APP_TITLE}» كتطبيق مستقل تماماً على جهازك إذا كنت تفضل رسم المصحف الآخر في القراءة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { viewModel.downloadCompanionEditionDirectly() },
                                            enabled = !companionLookupBusy &&
                                                updateDownloadProgress.status != UpdateDownloadStatus.DOWNLOADING,
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .heightIn(min = 48.dp)
                                                .testTag("download_companion_direct_button")
                                        ) {
                                            if (companionLookupBusy) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("جاري التحضير...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            } else {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("تنزيل مباشر (APK)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateManager.COMPANION_RELEASES_URL))
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .heightIn(min = 48.dp)
                                                .testTag("download_companion_github_button")
                                        ) {
                                            Text("صفحة الإصدار", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (isCompanionDownload) {
                                        when (updateDownloadProgress.status) {
                                            UpdateDownloadStatus.DOWNLOADING -> {
                                                Text(
                                                    text = "جاري تنزيل ${AppUpdateManager.COMPANION_APP_TITLE} (${updateDownloadProgress.progressPercent}%)",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                LinearProgressIndicator(
                                                    progress = { (updateDownloadProgress.progressPercent / 100f).coerceIn(0f, 1f) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            UpdateDownloadStatus.COMPLETED -> {
                                                Button(
                                                    onClick = { viewModel.installDownloadedUpdate() },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("install_companion_apk_button")
                                                ) {
                                                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("تثبيت ${AppUpdateManager.COMPANION_APP_TITLE} الآن")
                                                }
                                            }
                                            UpdateDownloadStatus.FAILED -> {
                                                Text(
                                                    text = updateDownloadProgress.errorMessage ?: "تعذر تنزيل النسخة الأخرى.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                            UpdateDownloadStatus.IDLE -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. About, Dedication & Contact Card
                    item(key = "about") {
                        SectionCard(
                            title = "عن التطبيق والتواصل",
                            subtitle = "القرآن الكريم ـ دقة HD • برواية حفص عن عاصم • بدون إعلانات",
                            icon = Icons.Rounded.Email,
                            accentColor = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "بدون إعلانات نهائياً",
                                    "صفحات HD فائقة الوضوح",
                                    "تلاوات أوفلاين دائمة"
                                ).forEach { badge ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF0E7A4B).copy(alpha = 0.11f),
                                        border = BorderStroke(0.8.dp, Color(0xFF0E7A4B).copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF0E7A4B),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, tokens.frameGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("about_dedication_card")
                            ) {
                                Text(
                                    text = "أهدي هذا العمل إلى جميع المسلمين صدقة جارية\n" +
                                        "إلى والدي الحبيب والغالي، أسأل الله له الشفاء العاجل.\n" +
                                        "إلى روح والدتي، رحمها الله رحمة واسعة\n\n" +
                                        "أسأل الله أن يجعل هذا العمل خالصًا لوجهه الكريم\n\n" +
                                        "انشر التطبيق لنتشارك الأجر ولا تجعله يقف عندك.\n" +
                                        "أبلغونا عن أي ملاحظات أو تصحيح ليتم تضمينها في الإصدارات القادمة",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = AmiriFontFamily,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openSupportEmail(context) }
                                    .padding(vertical = 6.dp)
                                    .testTag("settings_contact_email_row")
                            ) {
                                Icon(
                                    Icons.Rounded.Email,
                                    contentDescription = "إيميل التواصل",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "al.rawdhiappdev@gmail.com",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WEB_APP_URL)))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_official_site_button")
                            ) {
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("زوروا صفحتنا")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(AppUpdateManager.GITHUB_RELEASES_PAGE_URL)
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_all_releases_button")
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("إصدارات نسخة HD الرسمية (GitHub)")
                            }
                        }
                    }

                    // 6. Sources & Official Credits Card
                    item(key = "sources_credits") {
                        SectionCard(
                            title = "المصادر والمراجع المعتمدة",
                            subtitle = "الجهات والمشاريع المفتوحة المستخدمة في المصحف والتفسير والتلاوة",
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            accentColor = tokens.frameGold
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.testTag("sources_credits_card")
                            ) {
                                SourceCreditRow(
                                    title = "صفحات المصحف الشريف وإحداثيات الآيات (quran-svg)",
                                    description = "طبعة مجمع الملك فهد لطباعة المصحف الشريف بالمدينة المنورة برواية حفص عن عاصم (hafs/kfqc) وإحداثيات كل آية سطراً بسطر (CC BY 4.0).",
                                    url = "https://github.com/quran-ws/quran-svg/tree/main/mushafs/hafs/kfqc",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                                SourceCreditRow(
                                    title = "زخارف عناوين السور وإطارات مصحف المدينة (quran-assets)",
                                    description = "برواز أسماء السور الملوّن وإطار الصفحة الافتتاحية من سلسلة مصحف المدينة الممتازة (mushaf-hafs-madinah-mumtaza).",
                                    url = "https://github.com/quran-ws/quran-assets",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                                SourceCreditRow(
                                    title = "التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف",
                                    description = "التفسير الميسر المعتمد مع الرسم العثماني برواية حفص عن عاصم ومواضع السجدات والأحزاب.",
                                    url = "https://qurancomplex.gov.sa/",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                                SourceCreditRow(
                                    title = "تفسير الجلالين",
                                    description = "تفسير الجلالين المعتمد لعرض التفسير المختصر لكل آية.",
                                    url = "https://quranpedia.net/book/14637",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                                SourceCreditRow(
                                    title = "السراج في بيان غريب القرآن",
                                    description = "بيان معاني الكلمات الغريبة للشيخ د. محمد بن عبدالعزيز الخضيري.",
                                    url = "https://tafsir.net/authors/4088",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                                SourceCreditRow(
                                    title = "التلاوات الصوتية (EveryAyah)",
                                    description = "تلاوات قرآنية مجودة ومرتلة مقسمة آية بآية لأشهر القراء بجودات متعددة.",
                                    url = "https://everyayah.com",
                                    onOpenUrl = { link ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStorageSheet) {
        StorageLocationAndMigrationBottomSheet(
            currentMode = preferences.audioStorageMode,
            internalTreeUri = preferences.internalDownloadsTreeUri,
            externalTreeUri = preferences.externalDownloadsTreeUri,
            statsList = storageStats,
            migrationProgress = migrationProgress,
            onSelectMode = { mode, uri -> viewModel.selectAudioStorageLocation(mode, uri) },
            onMigrateTo = { mode, uri -> viewModel.migrateAudioStorageTo(mode, uri) },
            onLinkAndRecoverFolder = { mode, uri -> viewModel.linkDownloadsFolderAndRecover(mode, uri) },
            onRescanLibrary = { viewModel.rescanSavedAudioLibrary(showToast = true) },
            onDismiss = { showStorageSheet = false }
        )
    }

    if (showAllRecitersSheet) {
        AllRecitersStorageBottomSheet(
            summaries = reciterSummaries,
            onShareZip = { recId ->
                showAllRecitersSheet = false
                viewModel.shareReciterDownloadsAsZip(recId)
            },
            onSendNearby = { recId ->
                showAllRecitersSheet = false
                pendingNearbyCallback = {
                    viewModel.sendReciterDownloadsViaNearby(recId) {}
                }
                nearbyPermissionLauncher.launch(nearbyPermissions)
            },
            onDeleteReciter = { recId -> viewModel.deleteAllDownloadsForReciter(recId) },
            onDismiss = { showAllRecitersSheet = false }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String = "",
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    val tokens = LocalMushafTokens.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.9.dp, tokens.frameGold.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.padding(8.dp).size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider(color = tokens.frameGold.copy(alpha = 0.18f))
            content()
        }
    }
}

@Composable
private fun SourceCreditRow(
    title: String,
    description: String,
    url: String?,
    onOpenUrl: (String) -> Unit
) {
    val tokens = LocalMushafTokens.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(0.7.dp, tokens.frameGold.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (url != null) Modifier.clickable { onOpenUrl(url) } else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (url != null) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "فتح رابط المصدر",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (url != null) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
