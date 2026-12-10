package alrawdhi.musahafmadina.ui.screens

import alrawdhi.musahafmadina.audio.PlaybackUiState
import alrawdhi.musahafmadina.audio.RepeatScope
import alrawdhi.musahafmadina.data.local.NoteEntity
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.ShareCardTheme
import alrawdhi.musahafmadina.data.model.TafsirSource
import alrawdhi.musahafmadina.share.AyahShareHelper
import alrawdhi.musahafmadina.ui.AyahInspectionState
import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.BookmarkCrimson
import alrawdhi.musahafmadina.ui.theme.BookmarkEmerald
import alrawdhi.musahafmadina.ui.theme.BookmarkGold
import alrawdhi.musahafmadina.ui.theme.BookmarkSapphire
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import alrawdhi.musahafmadina.ui.theme.ScheherazadeFontFamily
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyahActionBottomSheet(
    ayah: AyahRecord,
    surahName: String,
    onDismiss: () -> Unit,
    onPlayFromHere: () -> Unit,
    onOpenTafsir: () -> Unit,
    onOpenWordMeanings: () -> Unit,
    onAddBookmark: () -> Unit,
    onAddNote: () -> Unit,
    onShare: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "$surahName • الآية ${ayah.ayah}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "﴿ ${ayah.textUthmani} ﴾",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = ScheherazadeFontFamily,
                    fontSize = 21.sp,
                    lineHeight = 36.sp
                ),
                color = tokens.pageInk,
                maxLines = 4
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()

            ActionSheetRow(Icons.Rounded.PlayArrow, "الاستماع بدءاً من هذه الآية", onPlayFromHere)
            ActionSheetRow(Icons.AutoMirrored.Rounded.MenuBook, "التفسير الميسر والجلالين", onOpenTafsir)
            ActionSheetRow(Icons.AutoMirrored.Rounded.MenuBook, "معاني الكلمات (السراج)", onOpenWordMeanings)
            ActionSheetRow(Icons.Rounded.BookmarkAdd, "إضافة علامة عند هذه الآية", onAddBookmark)
            ActionSheetRow(Icons.Rounded.EditNote, "إضافة ملاحظة شخصية", onAddNote)
            ActionSheetRow(Icons.Rounded.Share, "مشاركة الآية (نص أو بطاقة فنية)", onShare)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    ListItem(
        leadingContent = {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
        },
        headlineContent = {
            Text(title, style = MaterialTheme.typography.bodyLarge)
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafsirBottomSheet(
    state: AyahInspectionState,
    onSelectSource: (TafsirSource) -> Unit,
    onNavigateAyah: (Int) -> Unit,
    onCopyTafsir: () -> Unit,
    onShareTafsirText: () -> Unit,
    onShareTafsirCard: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    val sources = TafsirSource.entries
    val selectedTabIndex = sources.indexOf(state.selectedSource).coerceAtLeast(0)
    val canShare = !state.isLoading && state.tafsirText.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp, max = 600.dp)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onNavigateAyah(-1) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "الآية السابقة")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.surahName} • الآية ${state.ayah.ayah}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "الصفحة ${state.ayah.page} • الجزء ${state.ayah.juz}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onNavigateAyah(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "الآية التالية")
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                edgePadding = 12.dp
            ) {
                sources.forEach { src ->
                    Tab(
                        selected = src == state.selectedSource,
                        onClick = { onSelectSource(src) },
                        text = { Text(src.arabicTitle, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(0.8.dp, tokens.frameGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "﴿ ${state.ayah.textUthmani} ﴾",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = ScheherazadeFontFamily,
                            fontSize = 22.sp,
                            lineHeight = 38.sp
                        ),
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    Text(
                        text = state.tafsirText.ifBlank { "لا يوجد نص إضافي لهذه الآية في هذا المصدر." },
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyTafsir,
                    enabled = canShare,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_tafsir_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("نسخ")
                }
                OutlinedButton(
                    onClick = onShareTafsirText,
                    enabled = canShare,
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("share_tafsir_text_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مشاركة نص")
                }
                Button(
                    onClick = onShareTafsirCard,
                    enabled = canShare,
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag("share_tafsir_card_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("بطاقة تفسير")
                }
            }
        }
    }
}

@Composable
fun AddBookmarkDialog(
    page: Int,
    surahName: String,
    ayahNumber: Int,
    onConfirm: (label: String, colorArgb: Long, isKhatmahPin: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("ورد القراءة") }
    var isKhatmahPin by remember { mutableStateOf(false) }
    val palette = listOf(
        BookmarkGold to "ذهبي",
        BookmarkEmerald to "زمردي",
        BookmarkCrimson to "ياقوتي",
        BookmarkSapphire to "نيلي"
    )
    var selectedColor by remember { mutableLongStateOf(BookmarkGold.toArgb().toLong() and 0xFFFFFFFFL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة علامة مرجعية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "$surahName • آية $ayahNumber (صفحة $page)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("اسم العلامة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("لون العلامة:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    palette.forEach { (color, name) ->
                        val colorLong = color.toArgb().toLong() and 0xFFFFFFFFL
                        val selected = selectedColor == colorLong
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorLong },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = name,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("تعيين كعلامة الختمة الحالية", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isKhatmahPin, onCheckedChange = { isKhatmahPin = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(label, selectedColor, isKhatmahPin) },
                modifier = Modifier.testTag("confirm_add_bookmark_button")
            ) {
                Text("حفظ العلامة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun NoteEditorDialog(
    ayah: AyahRecord,
    surahName: String,
    existing: NoteEntity?,
    onSave: (title: String, body: String, tags: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var body by remember { mutableStateOf(existing?.body ?: "") }
    var tags by remember { mutableStateOf(existing?.tags ?: "تدبر") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة ملاحظة وتدبر" else "تعديل الملاحظة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$surahName • الآية ${ayah.ayah}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("نص الملاحظة") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_body_input")
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("الوسوم (مثل: تدبر، حفظ، دعاء)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, body, tags) },
                enabled = body.isNotBlank(),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareAyahBottomSheet(
    ayah: AyahRecord,
    surahName: String,
    onShareVerbatimText: () -> Unit,
    onShareCard: (ShareCardTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTheme by remember { mutableStateOf(ShareCardTheme.PARCHMENT_GOLD) }
    val previewBitmap = remember(ayah.globalNumber, selectedTheme) {
        AyahShareHelper.renderCardBitmap(context, ayah, surahName, selectedTheme)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "مشاركة الآية الكريمة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "يُستخدم النص الرسمي من مصحف المدينة كما هو دون أي تعديل.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareCardTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = selectedTheme == theme,
                        onClick = { selectedTheme = theme },
                        label = { Text(theme.arabicLabel, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "معاينة بطاقة الآية",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShareVerbatimText,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة كنص")
                }
                Button(
                    onClick = { onShareCard(selectedTheme) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة كبطاقة")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepeatForMemorizationBottomSheet(
    playbackState: PlaybackUiState,
    readerPage: Int,
    readerSurahName: String,
    onApply: (scope: RepeatScope, scopeRepeatCount: Int, ayahRepeatCount: Int, startImmediately: Boolean) -> Unit,
    onDisableAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalMushafTokens.current
    val targetPage = if (playbackState.hasActiveQueue) playbackState.currentPage else readerPage
    val targetSurahName = if (playbackState.hasActiveQueue && playbackState.currentSurahName.isNotBlank()) {
        playbackState.currentSurahName
    } else {
        readerSurahName
    }

    var selectedScope by remember(playbackState.repeatScope) {
        mutableStateOf(playbackState.repeatScope)
    }
    var selectedScopeCount by remember(playbackState.scopeRepeatCount) {
        mutableIntStateOf(playbackState.scopeRepeatCount) // 0 = ∞, 2, 3, 5, 7
    }
    var selectedAyahCount by remember(playbackState.ayahRepeatCount) {
        mutableIntStateOf(playbackState.ayahRepeatCount) // 1 = off, 3, 5, 7, 0 = ∞
    }

    val scopeCountLabel = if (selectedScopeCount == 0) "مستمر (∞)" else "$selectedScopeCount مرات"
    val ayahCountLabel = when (selectedAyahCount) {
        1 -> "بدون تكرار للآية"
        0 -> "تكرار الآية الحالية باستمرار (∞)"
        else -> "تكرار كل آية $selectedAyahCount مرات"
    }
    val summaryText = when (selectedScope) {
        RepeatScope.CONTINUOUS -> if (selectedAyahCount == 1) {
            "تلاوة متصلة بدون تكرار."
        } else {
            "$ayahCountLabel ثم الانتقال تلقائياً للآية التالية."
        }
        RepeatScope.PAGE -> "تكرار الصفحة $targetPage ($scopeCountLabel) • $ayahCountLabel."
        RepeatScope.SURAH -> "تكرار $targetSurahName ($scopeCountLabel) • $ayahCountLabel."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Brief clarifying header: Memorization Audio Repeat
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                border = BorderStroke(0.9.dp, tokens.frameGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(tokens.frameGold.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تكرار السماع للحفظ",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "كرّر الآية أو الصفحة أو السورة لتثبيت الحفظ والمراجعة ($targetSurahName • ص $targetPage).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 1: Repeat Scope (Continuous / Page / Surah)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1. نطاق التكرار:",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedScope == RepeatScope.CONTINUOUS,
                        onClick = { selectedScope = RepeatScope.CONTINUOUS },
                        label = { Text("تلاوة متصلة") },
                        modifier = Modifier.testTag("repeat_scope_continuous")
                    )
                    FilterChip(
                        selected = selectedScope == RepeatScope.PAGE,
                        onClick = { selectedScope = RepeatScope.PAGE },
                        label = { Text("تكرار الصفحة ($targetPage)") },
                        modifier = Modifier.testTag("repeat_scope_page")
                    )
                    FilterChip(
                        selected = selectedScope == RepeatScope.SURAH,
                        onClick = { selectedScope = RepeatScope.SURAH },
                        label = { Text("تكرار $targetSurahName") },
                        modifier = Modifier.testTag("repeat_scope_surah")
                    )
                }
            }

            // Scope cycle count (only shown when Page or Surah repeat is chosen)
            if (selectedScope != RepeatScope.CONTINUOUS) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (selectedScope == RepeatScope.PAGE) "عدد مرات تكرار الصفحة:" else "عدد مرات تكرار السورة:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val scopeOptions = listOf(0 to "مستمر ∞", 2 to "×2", 3 to "×3", 5 to "×5", 7 to "×7", 10 to "×10")
                        scopeOptions.forEach { (countVal, labelText) ->
                            FilterChip(
                                selected = selectedScopeCount == countVal,
                                onClick = { selectedScopeCount = countVal },
                                label = { Text(labelText) },
                                modifier = Modifier.testTag("repeat_scope_count_$countVal")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.frameGold.copy(alpha = 0.22f))

            // Section 2: Ayah Repeat (can be used alone OR combined with Page/Surah repeat!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. تكرار كل آية أثناء التلاوة:",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val ayahOptions = listOf(1 to "بدون", 3 to "×3", 5 to "×5", 7 to "×7", 0 to "مستمر ∞")
                    ayahOptions.forEach { (countVal, labelText) ->
                        FilterChip(
                            selected = selectedAyahCount == countVal,
                            onClick = { selectedAyahCount = countVal },
                            label = { Text(labelText) },
                            leadingIcon = if (countVal == 0) {
                                { Icon(Icons.Rounded.AllInclusive, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else if (countVal > 1) {
                                { Icon(Icons.Rounded.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.testTag("repeat_ayah_count_$countVal")
                        )
                    }
                }
            }

            // Live summary
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDisableAll()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("repeat_disable_all_button")
                ) {
                    Text("إيقاف التكرار")
                }

                Button(
                    onClick = {
                        val shouldStart = !playbackState.isPlaying &&
                            (selectedScope != RepeatScope.CONTINUOUS || selectedAyahCount != 1)
                        onApply(selectedScope, selectedScopeCount, selectedAyahCount, shouldStart)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("repeat_apply_button")
                ) {
                    Icon(
                        imageVector = if (!playbackState.isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (!playbackState.isPlaying) "تشغيل بالتكرار" else "تطبيق الإعدادات")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

