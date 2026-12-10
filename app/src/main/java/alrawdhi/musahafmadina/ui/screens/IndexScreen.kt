package alrawdhi.musahafmadina.ui.screens

import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.JuzInfo
import alrawdhi.musahafmadina.data.model.SurahInfo
import alrawdhi.musahafmadina.ui.MushafViewModel
import alrawdhi.musahafmadina.ui.components.EightPointStarMedallion
import alrawdhi.musahafmadina.ui.components.IslamicGeometricWatermark
import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import alrawdhi.musahafmadina.ui.theme.ScheherazadeFontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndexScreen(
    viewModel: MushafViewModel,
    surahs: List<SurahInfo>,
    juzList: List<JuzInfo>,
    searchQuery: String,
    verseResults: List<AyahRecord>,
    onNavigateToPage: (Int) -> Unit,
    onNavigateToAyah: (AyahRecord) -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("السور", "الأجزاء", "الصفحات", "الآيات")

    val numericQuery = remember(searchQuery) {
        val cleaned = searchQuery
            .replace("صفحة", "")
            .replace("صفحه", "")
            .replace("الجزء", "")
            .replace("جزء", "")
            .replace("سورة", "")
            .replace("سوره", "")
            .trim()
        cleaned.toIntOrNull()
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
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "فهرس المصحف الشريف",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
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
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
            ) {
                // Smart Multi-Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateIndexSearch(it) },
                    placeholder = {
                        Text("ابحث باسم السورة، رقمها، الجزء، الصفحة، أو آية...")
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateIndexSearch("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("index_search_input")
                )

                // Quick Jump Chips when user types a number (Page / Juz / Surah)
                if (numericQuery != null && numericQuery in 1..604) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = { onNavigateToPage(numericQuery) },
                            label = { Text("انتقال إلى صفحة $numericQuery") },
                            leadingIcon = {
                                Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        if (numericQuery in 1..30) {
                            val juz = juzList.firstOrNull { it.number == numericQuery }
                            if (juz != null) {
                                AssistChip(
                                    onClick = { onNavigateToPage(juz.startPage) },
                                    label = { Text("${juz.arabicName} (ص ${juz.startPage})") }
                                )
                            }
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ) {
                    tabs.forEachIndexed { index, title ->
                        val badgeTitle = if (index == 3 && verseResults.isNotEmpty()) {
                            "$title (${verseResults.size})"
                        } else title
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(badgeTitle, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredSurahs, key = { it.number }) { surah ->
                                SurahIndexCard(
                                    surah = surah,
                                    onClick = { onNavigateToPage(surah.startPage) }
                                )
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredJuzs, key = { it.number }) { juz ->
                                JuzIndexCard(
                                    juz = juz,
                                    startSurahName = viewModel.getSurahName(juz.startSurah),
                                    onClick = { onNavigateToPage(juz.startPage) }
                                )
                            }
                        }
                    }

                    2 -> {
                        val pages = remember(numericQuery) {
                            if (numericQuery != null && numericQuery in 1..604) {
                                listOf(numericQuery)
                            } else {
                                (1..604).toList()
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 86.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(pages.size, key = { pages[it] }) { idx ->
                                val pg = pages[idx]
                                Surface(
                                    onClick = { onNavigateToPage(pg) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.border(
                                        0.8.dp,
                                        tokens.frameGold.copy(alpha = 0.4f),
                                        RoundedCornerShape(14.dp)
                                    )
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = "$pg",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "صفحة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        if (searchQuery.trim().length < 2) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "اكتب كلمتين أو جزءاً من آية في مربع البحث بالأعلى للوصول الفوري إلى الآيات في كامل المصحف.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (verseResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لم يتم العثور على آيات مطابقة لـ \"$searchQuery\".",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(verseResults, key = { it.globalNumber }) { ayah ->
                                    VerseSearchResultCard(
                                        ayah = ayah,
                                        surahName = viewModel.getSurahName(ayah.surah),
                                        onClick = { onNavigateToAyah(ayah) }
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

@Composable
private fun SurahIndexCard(
    surah: SurahInfo,
    onClick: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .testTag("surah_card_${surah.number}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                EightPointStarMedallion(numberText = "${surah.number}")
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = surah.name,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 21.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (surah.isMeccan) "مكية" else "مدنية"} • ${surah.ayahCount} آية",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "ص ${surah.startPage}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun JuzIndexCard(
    juz: JuzInfo,
    startSurahName: String,
    onClick: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                EightPointStarMedallion(numberText = "${juz.number}")
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = juz.arabicName,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = AmiriFontFamily, fontSize = 19.sp)
                    )
                    Text(
                        text = "يبدأ من $startSurahName • آية ${juz.startAyah}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "ص ${juz.startPage}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun VerseSearchResultCard(
    ayah: AyahRecord,
    surahName: String,
    onClick: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$surahName • الآية ${ayah.ayah}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "الصفحة ${ayah.page}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "﴿ ${ayah.textUthmani} ﴾",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = ScheherazadeFontFamily,
                    fontSize = 20.sp,
                    lineHeight = 34.sp
                )
            )
        }
    }
}
