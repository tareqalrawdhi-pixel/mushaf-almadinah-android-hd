package alrawdhi.musahafmadina.ui.screens

import alrawdhi.musahafmadina.audio.AudioMigrationProgress
import alrawdhi.musahafmadina.audio.ReciterStorageSummary
import alrawdhi.musahafmadina.audio.StorageLocationStats
import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.local.UserPreferences
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.JuzInfo
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import alrawdhi.musahafmadina.data.model.ReciterInfo
import alrawdhi.musahafmadina.data.model.SurahInfo
import alrawdhi.musahafmadina.ui.DownloadUiState
import alrawdhi.musahafmadina.ui.MushafViewModel
import alrawdhi.musahafmadina.ui.components.EightPointStarMedallion
import alrawdhi.musahafmadina.ui.components.IslamicGeometricWatermark
import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    viewModel: MushafViewModel,
    preferences: UserPreferences,
    surahs: List<SurahInfo>,
    juzList: List<JuzInfo>,
    downloadState: DownloadUiState,
    onOpenSettingsSync: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMushafTokens.current
    val selectedReciterId = preferences.selectedReciterId
    val favoriteReciterIds = preferences.favoriteReciterIds

    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val reciterSummaries by viewModel.reciterStorageSummaries.collectAsStateWithLifecycle()
    val migrationProgress by viewModel.migrationProgress.collectAsStateWithLifecycle()
    val isSharingBusy by viewModel.isSharingAudioBusy.collectAsStateWithLifecycle()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Surahs, 1 = Juzs, 2 = Full Mushaf
    var searchQuery by remember { mutableStateOf("") }
    var showReciterDirectory by remember { mutableStateOf(false) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var showAllRecitersStorageSheet by remember { mutableStateOf(false) }
    var surahPendingDelete by remember { mutableStateOf<SurahInfo?>(null) }
    var surahForShare by remember { mutableStateOf<SurahInfo?>(null) }
    var showReciterShareSheet by remember { mutableStateOf(false) }
    var showConfirmDeleteAll by remember { mutableStateOf(false) }
    var pendingNearbyAction by remember { mutableStateOf<(() -> Unit)?>(null) }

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

    val nearbyPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingNearbyAction?.invoke()
        pendingNearbyAction = null
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAudioZipFromUri(context, uri)
        }
    }

    val downloadedMap = remember(downloadState.downloadedSurahs) {
        downloadState.downloadedSurahs.associateBy { it.surahNumber }
    }
    val currentReciter = remember(selectedReciterId) {
        ReciterCatalog.byId(selectedReciterId)
    }
    val isCurrentReciterFavorite = selectedReciterId in favoriteReciterIds

    val numericQuery = remember(searchQuery) {
        searchQuery
            .replace("سورة", "")
            .replace("سوره", "")
            .replace("الجزء", "")
            .replace("جزء", "")
            .trim()
            .toIntOrNull()
    }

    val filteredSurahs = remember(surahs, searchQuery, numericQuery) {
        if (searchQuery.isBlank()) surahs
        else {
            val norm = QuranAssetsRepository.normalizeArabic(searchQuery)
            surahs.filter { s ->
                (numericQuery != null && s.number == numericQuery) ||
                    QuranAssetsRepository.normalizeArabic(s.name).contains(norm)
            }
        }
    }

    val filteredJuzs = remember(juzList, searchQuery, numericQuery) {
        if (searchQuery.isBlank()) juzList
        else {
            val norm = QuranAssetsRepository.normalizeArabic(searchQuery)
            juzList.filter { j ->
                (numericQuery != null && j.number == numericQuery) ||
                    QuranAssetsRepository.normalizeArabic(j.arabicName).contains(norm)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "تنزيل التلاوات والقراء",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showStorageSheet = true },
                        modifier = Modifier.testTag("open_storage_location_button")
                    ) {
                        Icon(
                            Icons.Rounded.SdStorage,
                            contentDescription = "مسار الحفظ ونقل التلاوات",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showReciterDirectory = true },
                        modifier = Modifier.testTag("open_all_reciters_button")
                    ) {
                        Icon(
                            Icons.Rounded.People,
                            contentDescription = "تصفح كل القراء والمفضلة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            if (downloadState.selectedSurahs.isNotEmpty() || downloadState.isDownloading) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (downloadState.isDownloading) {
                            Text(
                                text = "جاري التحميل: ${downloadState.currentSurahName} (${downloadState.progressPercent}%)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { downloadState.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.cancelDownloads() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إيقاف التحميل")
                            }
                        } else {
                            val sizeLabel = formatMb(downloadState.estimatedSizeMb)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "المحدد: ${downloadState.selectedSurahs.size} سورة (${downloadState.estimatedAyahCount} آية جديدة)",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "الحجم الإجمالي المتوقع: $sizeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(onClick = { viewModel.clearDownloadSelection() }) {
                                    Text("إلغاء التحديد")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { viewModel.startSelectedDownloads() },
                                enabled = downloadState.estimatedAyahCount > 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("start_multi_download_button")
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (downloadState.estimatedAyahCount > 0) "بدء التنزيل ($sizeLabel)"
                                    else "السور المحددة محمّلة بالفعل"
                                )
                            }
                        }
                    }
                }
            }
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
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
            ) {
                if (isSharingBusy || migrationProgress.isMigrating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Unified Search Input for Surahs & Juzs
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن سورة أو جزء...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("downloads_search_input")
                )

                // Two-Option Reciter Bar: Current Reciter + Reciters Directory List
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Option 1: Current Reciter
                    Surface(
                        onClick = { showReciterDirectory = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, tokens.frameGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("current_reciter_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrentReciterFavorite) Icons.Rounded.Star else Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (isCurrentReciterFavorite) tokens.frameGold else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "القارئ الحالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentReciter.arabicName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentReciter.styleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Option 2: Reciters Directory List
                    Surface(
                        onClick = { showReciterDirectory = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 64.dp)
                            .testTag("browse_more_reciters_chip")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.People,
                                contentDescription = "قائمة القراء",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "قائمة القراء (${ReciterCatalog.reciters.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Quick Storage & Transfer Controls Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = true,
                        onClick = { showStorageSheet = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("الحفظ: ${preferences.audioStorageMode.arabicLabel}") },
                        modifier = Modifier.testTag("storage_location_chip")
                    )
                    FilterChip(
                        selected = preferences.downloadWifiOnly,
                        onClick = { viewModel.setDownloadWifiOnly(!preferences.downloadWifiOnly) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("واي فاي فقط") },
                        modifier = Modifier.testTag("wifi_only_download_chip")
                    )
                    FilterChip(
                        selected = preferences.offlineOnlyPlayback,
                        onClick = { viewModel.setOfflineOnlyPlayback(!preferences.offlineOnlyPlayback) },
                        leadingIcon = {
                            Icon(Icons.Rounded.OfflinePin, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("أوفلاين فقط") },
                        modifier = Modifier.testTag("offline_only_playback_chip")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showAllRecitersStorageSheet = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("مساحة القراء (${reciterSummaries.size})") },
                        modifier = Modifier.testTag("all_reciters_storage_chip")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        leadingIcon = {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("استيراد تلاوات") },
                        modifier = Modifier.testTag("import_audio_zip_chip")
                    )
                }

                // Summary of already downloaded Surahs for current reciter + Share All / Delete All
                val totalLocalBytes = downloadState.downloadedSurahs.sumOf { it.totalBytes }
                if (downloadState.downloadedSurahs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "المحفوظ: ${downloadState.downloadedSurahs.size} سورة (${formatMb(totalLocalBytes / (1024.0 * 1024.0))})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { showReciterShareSheet = true },
                                modifier = Modifier.testTag("share_all_reciter_audio_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مشاركة القارئ")
                            }
                            TextButton(
                                onClick = { showConfirmDeleteAll = true },
                                modifier = Modifier.testTag("delete_all_reciter_audio_button")
                            ) {
                                Text("حذف الكل", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = modeTab,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ) {
                    Tab(selected = modeTab == 0, onClick = { modeTab = 0 }, text = { Text("عدة سور") })
                    Tab(selected = modeTab == 1, onClick = { modeTab = 1 }, text = { Text("أجزاء") })
                    Tab(selected = modeTab == 2, onClick = { modeTab = 2 }, text = { Text("المصحف كاملاً") })
                }

                val listBottomPad = if (downloadState.selectedSurahs.isNotEmpty() || downloadState.isDownloading) 16.dp else 80.dp

                when (modeTab) {
                    0 -> {
                        if (filteredSurahs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لا توجد سورة مطابقة لـ \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = listBottomPad
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredSurahs, key = { it.number }) { surah ->
                                    val isDownloaded = downloadedMap.containsKey(surah.number)
                                    val isSelected = surah.number in downloadState.selectedSurahs
                                    val isQueued = surah.number in downloadState.queuedSurahs
                                    val reciter = ReciterCatalog.byId(selectedReciterId)
                                    val estMb = (surah.ayahCount * reciter.kbPerAyahEstimate) / 1024.0

                                    Surface(
                                        onClick = { viewModel.toggleDownloadSurah(surah.number) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Checkbox(
                                                    checked = isSelected || isDownloaded,
                                                    enabled = !isDownloaded,
                                                    onCheckedChange = { viewModel.toggleDownloadSurah(surah.number) }
                                                )
                                                EightPointStarMedallion(numberText = "${surah.number}", size = 34.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = surah.name,
                                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = AmiriFontFamily),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${surah.ayahCount} آية • ~${formatMb(estMb)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isDownloaded) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Rounded.CloudDone,
                                                        contentDescription = "محفوظة",
                                                        tint = Color(0xFF0E7A4B),
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                    IconButton(
                                                        onClick = { surahForShare = surah },
                                                        modifier = Modifier.testTag("share_surah_${surah.number}")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Share,
                                                            contentDescription = "مشاركة أو إرسال ${surah.name}",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { surahPendingDelete = surah },
                                                        modifier = Modifier.testTag("delete_surah_${surah.number}")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.DeleteOutline,
                                                            contentDescription = "حذف ${surah.name}",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            } else {
                                                val isThisSurahDownloading =
                                                    downloadState.isDownloading && downloadState.currentSurahNumber == surah.number
                                                if (isThisSurahDownloading) {
                                                    Box(
                                                        modifier = Modifier.size(48.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        CircularProgressIndicator(
                                                            strokeWidth = 2.2.dp,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                } else if (isQueued) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        modifier = Modifier.padding(end = 4.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.Schedule,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                            Text(
                                                                text = "في الانتظار",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    IconButton(
                                                        onClick = { viewModel.downloadSurahDirectly(surah.number) },
                                                        modifier = Modifier.testTag("direct_download_surah_${surah.number}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CloudDownload,
                                                            contentDescription = "تنزيل ${surah.name} مباشرة",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (filteredJuzs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لا يوجد جزء مطابق لـ \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = listBottomPad
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredJuzs, key = { it.number }) { juz ->
                                    val isSelected = juz.number in downloadState.selectedJuzs
                                    Surface(
                                        onClick = { viewModel.toggleDownloadJuz(juz.number) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { viewModel.toggleDownloadJuz(juz.number) }
                                            )
                                            EightPointStarMedallion(numberText = "${juz.number}", size = 38.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = juz.arabicName,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = AmiriFontFamily)
                                                )
                                                Text(
                                                    text = "تحديد سور الجزء تلقائياً وحساب الحجم المتوقع",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        val reciter = ReciterCatalog.byId(selectedReciterId)
                        val totalMushafMb = (6236 * reciter.kbPerAyahEstimate) / 1024.0
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = listBottomPad),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, tokens.frameGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "المصحف المرتل كاملاً (114 سورة • 6236 آية)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "القارئ: ${reciter.arabicName} (${reciter.styleLabel})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "الحجم الإجمالي المتوقع للمصحف كاملاً: ${formatMb(totalMushafMb)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Button(
                                        onClick = { viewModel.toggleSelectAllMushaf() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        if (downloadState.isFullMushafSelected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("تم تحديد المصحف كاملاً (اضغط لإلغاء التحديد)")
                                        } else {
                                            Text("تحديد المصحف كاملاً للتنزيل")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Surah Deletion Confirmation Dialog
    if (surahPendingDelete != null) {
        val surah = surahPendingDelete!!
        val reciter = ReciterCatalog.byId(selectedReciterId)
        AlertDialog(
            onDismissRequest = { surahPendingDelete = null },
            icon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "تأكيد حذف الملفات الصوتية",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "هل أنت متأكد من حذف الملفات الصوتية المحملة لـ (${surah.name}) بصوت القارئ ${reciter.arabicName}؟",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDownloadedSurah(surah.number)
                        surahPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { surahPendingDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Delete All Confirmation Dialog
    if (showConfirmDeleteAll) {
        val reciter = ReciterCatalog.byId(selectedReciterId)
        AlertDialog(
            onDismissRequest = { showConfirmDeleteAll = false },
            icon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "تأكيد حذف جميع التنزيلات",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "هل أنت متأكد من حذف جميع السور الصوتية المحملة دون اتصال (${downloadState.downloadedSurahs.size} سورة) للقارئ ${reciter.arabicName}؟",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllDownloadsForReciter()
                        showConfirmDeleteAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteAll = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Surah Share / Transfer Sheet
    if (surahForShare != null) {
        val surah = surahForShare!!
        val reciter = ReciterCatalog.byId(selectedReciterId)
        AudioShareOptionsBottomSheet(
            title = "مشاركة وإرسال ${surah.name}",
            subtitle = "بصوت ${reciter.arabicName} • اختر الطريقة المناسبة لجهاز المستلم:",
            allowSingleMp3 = true,
            onShareSingleMp3 = {
                surahForShare = null
                viewModel.shareSurahAsSingleMp3(surah)
            },
            onShareZip = {
                surahForShare = null
                viewModel.shareSurahAsZipBundle(surah)
            },
            onSendNearby = {
                val targetSurah = surah
                surahForShare = null
                pendingNearbyAction = {
                    viewModel.sendSurahViaNearby(targetSurah, onOpenSettingsSync)
                }
                nearbyPermLauncher.launch(nearbyPermissions)
            },
            onDismiss = { surahForShare = null }
        )
    }

    // Reciter Full Share / Transfer Sheet
    if (showReciterShareSheet) {
        val reciter = ReciterCatalog.byId(selectedReciterId)
        AudioShareOptionsBottomSheet(
            title = "مشاركة جميع تلاوات ${reciter.arabicName}",
            subtitle = "عدد السور المحفوظة: ${downloadState.downloadedSurahs.size} سورة • تُجمع في حزمة واحدة للإرسال أو الحفظ:",
            allowSingleMp3 = false,
            onShareSingleMp3 = {},
            onShareZip = {
                showReciterShareSheet = false
                viewModel.shareReciterDownloadsAsZip(selectedReciterId)
            },
            onSendNearby = {
                showReciterShareSheet = false
                pendingNearbyAction = {
                    viewModel.sendReciterDownloadsViaNearby(selectedReciterId, onOpenSettingsSync)
                }
                nearbyPermLauncher.launch(nearbyPermissions)
            },
            onDismiss = { showReciterShareSheet = false }
        )
    }

    // Storage Location & Migration Sheet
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

    // All Reciters Storage Sheet
    if (showAllRecitersStorageSheet) {
        AllRecitersStorageBottomSheet(
            summaries = reciterSummaries,
            onShareZip = { recId ->
                showAllRecitersStorageSheet = false
                viewModel.shareReciterDownloadsAsZip(recId)
            },
            onSendNearby = { recId ->
                showAllRecitersStorageSheet = false
                pendingNearbyAction = {
                    viewModel.sendReciterDownloadsViaNearby(recId, onOpenSettingsSync)
                }
                nearbyPermLauncher.launch(nearbyPermissions)
            },
            onDeleteReciter = { recId -> viewModel.deleteAllDownloadsForReciter(recId) },
            onDismiss = { showAllRecitersStorageSheet = false }
        )
    }

    if (showReciterDirectory) {
        ReciterDirectoryBottomSheet(
            selectedReciterId = selectedReciterId,
            favoriteReciterIds = favoriteReciterIds,
            onSelectReciter = { reciterId ->
                viewModel.selectReciter(reciterId)
                showReciterDirectory = false
            },
            onToggleFavorite = { reciterId ->
                viewModel.toggleFavoriteReciter(reciterId)
            },
            onDismiss = { showReciterDirectory = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioShareOptionsBottomSheet(
    title: String,
    subtitle: String,
    allowSingleMp3: Boolean,
    onShareSingleMp3: () -> Unit,
    onShareZip: () -> Unit,
    onSendNearby: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (allowSingleMp3) {
                ShareOptionCard(
                    icon = Icons.Rounded.AudioFile,
                    title = "ملف MP3 واحد (يعمل بدون البرنامج)",
                    description = "يدمج السورة في ملف صوتي واحد يعمل على أي هاتف أو مشغل صوتيات أو واتساب.",
                    accentColor = Color(0xFF0E7A4B),
                    onClick = onShareSingleMp3
                )
            }

            ShareOptionCard(
                icon = Icons.Rounded.FolderZip,
                title = "حزمة ملفات ZIP (للتطبيق أو فك الضغط)",
                description = "تحافظ على ملفات الآيات مرقمة للتشغيل التفاعلي داخل التطبيق أو فك ضغطها يدوياً.",
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = onShareZip
            )

            ShareOptionCard(
                icon = Icons.Rounded.Radar,
                title = "إرسال مباشر عبر الاتصال القريب (Nearby / Wi-Fi)",
                description = "إرسال سريع ومباشر لجهاز آخر بدون إنترنت؛ يفتح المستلم «استقبال قريب» في الإعدادات.",
                accentColor = tokens.frameGold,
                onClick = onSendNearby
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ShareOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.padding(10.dp).size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageLocationAndMigrationBottomSheet(
    currentMode: AudioStorageMode,
    internalTreeUri: String,
    externalTreeUri: String,
    statsList: List<StorageLocationStats>,
    migrationProgress: AudioMigrationProgress,
    onSelectMode: (AudioStorageMode, String) -> Unit,
    onMigrateTo: (AudioStorageMode, String) -> Unit,
    onLinkAndRecoverFolder: (AudioStorageMode, String) -> Unit,
    onRescanLibrary: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMushafTokens.current
    var pendingMode by remember(currentMode) { mutableStateOf(currentMode) }
    var pendingInternalUri by remember(internalTreeUri) { mutableStateOf(internalTreeUri) }
    var pendingExternalUri by remember(externalTreeUri) { mutableStateOf(externalTreeUri) }
    var pickerTargetMode by remember { mutableStateOf(AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL) }
    var pickerRecoverImmediately by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            pendingMode = pickerTargetMode
            if (pickerTargetMode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL) {
                pendingInternalUri = uriStr
            } else if (pickerTargetMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL) {
                pendingExternalUri = uriStr
            }
            if (pickerRecoverImmediately) {
                onLinkAndRecoverFolder(pickerTargetMode, uriStr)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "مكان حفظ التلاوات والاستعادة",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "تُحفظ التلاوات داخل مجلد باسم التطبيق (القرآن الكريم - دقة HD) في التنزيلات الداخلية أو الخارجية لتبقى محفوظة حتى بعد حذف التطبيق وإعادة تثبيته.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AudioStorageMode.entries.forEach { mode ->
                val stats = statsList.firstOrNull { it.mode == mode }
                val isSelected = pendingMode == mode
                val isActive = currentMode == mode
                val modeIcon = when (mode) {
                    AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> Icons.Rounded.FolderSpecial
                    AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> Icons.Rounded.SdCard
                    AudioStorageMode.APP_INTERNAL -> Icons.Rounded.PhoneAndroid
                }
                val displaySubtitle = when (mode) {
                    AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> {
                        if (pendingInternalUri.isNotBlank()) {
                            "مجلد مربوط: " + (Uri.parse(pendingInternalUri).lastPathSegment?.substringAfter(':')
                                ?: "تنزيلات الجهاز")
                        } else {
                            stats?.pathLabel ?: mode.subtitle
                        }
                    }
                    AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> {
                        if (pendingExternalUri.isNotBlank()) {
                            Uri.parse(pendingExternalUri).lastPathSegment?.substringAfter(':')
                                ?: (stats?.pathLabel ?: mode.subtitle)
                        } else {
                            stats?.pathLabel ?: mode.subtitle
                        }
                    }
                    AudioStorageMode.APP_INTERNAL -> stats?.pathLabel ?: mode.subtitle
                }
                Surface(
                    onClick = {
                        if (mode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pendingExternalUri.isBlank()) {
                            pickerTargetMode = mode
                            pickerRecoverImmediately = false
                            folderPicker.launch(null)
                        } else {
                            pendingMode = mode
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 0.8.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.frameGold.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                if (mode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pendingExternalUri.isBlank()) {
                                    pickerTargetMode = mode
                                    pickerRecoverImmediately = false
                                    folderPicker.launch(null)
                                } else {
                                    pendingMode = mode
                                }
                            }
                        )
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = mode.arabicLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                if (isActive) {
                                    Text(
                                        text = "(النشط)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0E7A4B),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = displaySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (stats != null && (stats.availableBytes > 0L || stats.usedAudioBytes > 0L)) {
                                val freeStr = formatBytesCompact(stats.availableBytes)
                                val usedStr = formatBytesCompact(stats.usedAudioBytes)
                                Text(
                                    text = if (stats.availableBytes > 0L) {
                                        "مستخدم للتلاوات: $usedStr • متاح: $freeStr"
                                    } else {
                                        "مستخدم للتلاوات: $usedStr"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (mode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL) {
                            OutlinedButton(
                                onClick = {
                                    pickerTargetMode = mode
                                    pickerRecoverImmediately = true
                                    folderPicker.launch(null)
                                }
                            ) {
                                Text("اختيار")
                            }
                        } else if (mode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL) {
                            OutlinedButton(
                                onClick = {
                                    pickerTargetMode = mode
                                    pickerRecoverImmediately = true
                                    folderPicker.launch(null)
                                }
                            ) {
                                Text("ربط")
                            }
                        }
                    }
                }
            }

            if (migrationProgress.isMigrating) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "جاري النقل (${migrationProgress.movedCount}/${migrationProgress.totalCount}): ${migrationProgress.statusText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val progress = if (migrationProgress.totalCount > 0) {
                        migrationProgress.movedCount.toFloat() / migrationProgress.totalCount.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                val pendingUriForMode = when (pendingMode) {
                    AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> pendingInternalUri
                    AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> pendingExternalUri
                    AudioStorageMode.APP_INTERNAL -> ""
                }
                val hasTargetChanged = pendingMode != currentMode ||
                    (pendingMode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL && pendingInternalUri != internalTreeUri) ||
                    (pendingMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pendingExternalUri != externalTreeUri)

                Button(
                    onClick = {
                        if (pendingMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pendingExternalUri.isBlank()) {
                            pickerTargetMode = pendingMode
                            pickerRecoverImmediately = false
                            folderPicker.launch(null)
                        } else {
                            onMigrateTo(pendingMode, pendingUriForMode)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("migrate_audio_storage_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (hasTargetChanged) "نقل جميع التلاوات المحفوظة إلى المسار المختار"
                        else "نقل وتوحيد التلاوات في المسار الحالي"
                    )
                }
                if (hasTargetChanged) {
                    OutlinedButton(
                        onClick = {
                            if (pendingMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pendingExternalUri.isBlank()) {
                                pickerTargetMode = pendingMode
                                pickerRecoverImmediately = false
                                folderPicker.launch(null)
                            } else {
                                onSelectMode(pendingMode, pendingUriForMode)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("set_storage_mode_only_button")
                    ) {
                        Text("تعيين للتنزيلات القادمة فقط (بدون نقل)")
                    }
                }
                OutlinedButton(
                    onClick = { onRescanLibrary() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("rescan_audio_library_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("فحص واستعادة التلاوات المحفوظة مسبقاً")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllRecitersStorageBottomSheet(
    summaries: List<ReciterStorageSummary>,
    onShareZip: (String) -> Unit,
    onSendNearby: (String) -> Unit,
    onDeleteReciter: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    var reciterPendingDelete by remember { mutableStateOf<ReciterStorageSummary?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 560.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "مساحة التلاوات المحفوظة حسب القارئ",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            val totalBytes = summaries.sumOf { it.totalBytes }
            Text(
                text = "الإجمالي على الجهاز: ${formatBytesCompact(totalBytes)} (${summaries.size} قارئ)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            if (summaries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد تلاوات محملة بعد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(summaries, key = { it.reciter.id }) { summary ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(0.8.dp, tokens.frameGold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary.reciter.arabicName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = AmiriFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${summary.surahCount} سورة • ${formatBytesCompact(summary.totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onShareZip(summary.reciter.id) }) {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "مشاركة حزمة ${summary.reciter.arabicName}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onSendNearby(summary.reciter.id) }) {
                                        Icon(
                                            Icons.Rounded.Radar,
                                            contentDescription = "إرسال قريب ${summary.reciter.arabicName}",
                                            tint = tokens.frameGold
                                        )
                                    }
                                    IconButton(onClick = { reciterPendingDelete = summary }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "حذف تلاوات ${summary.reciter.arabicName}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (reciterPendingDelete != null) {
        val target = reciterPendingDelete!!
        AlertDialog(
            onDismissRequest = { reciterPendingDelete = null },
            title = { Text("حذف تلاوات القارئ") },
            text = {
                Text("هل تريد حذف جميع السور المحفوظة (${target.surahCount} سورة) بصوت ${target.reciter.arabicName}؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReciter(target.reciter.id)
                        reciterPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { reciterPendingDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReciterDirectoryBottomSheet(
    selectedReciterId: String,
    favoriteReciterIds: Set<String>,
    onSelectReciter: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    var reciterQuery by remember { mutableStateOf("") }
    var favoritesTabOnly by remember { mutableStateOf(false) }

    val filteredReciters = remember(reciterQuery, favoritesTabOnly, favoriteReciterIds, selectedReciterId) {
        val norm = QuranAssetsRepository.normalizeArabic(reciterQuery)
        ReciterCatalog.reciters
            .filter { r ->
                val matchesFav = !favoritesTabOnly || r.id in favoriteReciterIds
                val matchesQuery = reciterQuery.isBlank() ||
                    QuranAssetsRepository.normalizeArabic(r.arabicName).contains(norm) ||
                    r.styleLabel.contains(reciterQuery, ignoreCase = true)
                matchesFav && matchesQuery
            }
            .sortedWith(
                compareByDescending<ReciterInfo> { it.id in favoriteReciterIds }
                    .thenByDescending { it.id == selectedReciterId }
            )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 620.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "دليل القراء (${ReciterCatalog.reciters.size} قارئاً)",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "اختر القارئ المفضل للتلاوة والتنزيل، وأضف قراءك إلى المفضلة لسهولة الوصول.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = reciterQuery,
                onValueChange = { reciterQuery = it },
                placeholder = { Text("ابحث باسم القارئ أو الرواية (مجود / مرتل)...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (reciterQuery.isNotEmpty()) {
                        IconButton(onClick = { reciterQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reciter_directory_search")
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !favoritesTabOnly,
                    onClick = { favoritesTabOnly = false },
                    label = { Text("جميع القراء (${ReciterCatalog.reciters.size})") }
                )
                FilterChip(
                    selected = favoritesTabOnly,
                    onClick = { favoritesTabOnly = true },
                    label = { Text("المفضلة (${favoriteReciterIds.size})") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = tokens.frameGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
            Spacer(Modifier.height(8.dp))

            if (filteredReciters.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (favoritesTabOnly) "لم تضف قراء إلى المفضلة بعد. اضغط على النجمة بجانب أي قارئ."
                        else "لا توجد نتائج مطابقة للبحث.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredReciters, key = { it.id }) { reciter ->
                        val isSelected = reciter.id == selectedReciterId
                        val isFavorite = reciter.id in favoriteReciterIds
                        Surface(
                            onClick = { onSelectReciter(reciter.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.4.dp else 0.8.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.frameGold.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = reciter.arabicName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = AmiriFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${reciter.styleLabel} • ~${formatMb((6236 * reciter.kbPerAyahEstimate) / 1024.0)} للمصحف",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "القارئ الحالي",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(reciter.id) },
                                        modifier = Modifier.testTag("fav_reciter_${reciter.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                                            tint = if (isFavorite) tokens.frameGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatMb(mb: Double): String {
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

fun formatBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    return formatMb(bytes / (1024.0 * 1024.0))
}
