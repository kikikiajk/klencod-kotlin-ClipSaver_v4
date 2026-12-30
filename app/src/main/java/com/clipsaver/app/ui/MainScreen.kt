package com.clipsaver.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.clipsaver.app.AudioFormat
import com.clipsaver.app.ClipInfo
import com.clipsaver.app.DownloadViewModel
import com.clipsaver.app.Mode
import com.clipsaver.app.Stage
import com.clipsaver.app.TaskStatus
import com.clipsaver.app.UiState
import com.clipsaver.app.VideoQuality

@Composable
fun MainScreen(
    vm: DownloadViewModel,
    onPickAudioFolder: () -> Unit,
    onStartDownload: () -> Unit
) {
    val s by vm.state.collectAsState()
    val tasks by vm.tasks.collectAsState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBg)
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TopBar(onPickAudioFolder = onPickAudioFolder)

            when {
                s.engineError != null -> NoticeBanner(s.engineError!!, isError = true)
                !s.engineReady -> EngineStatusRow()
            }

            UrlInputSection(s = s, vm = vm)

            s.error?.let { NoticeBanner(it, isError = true) }

            when (s.stage) {
                Stage.LOADING -> {
                    SurfaceCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("جاري جلب معلومات المقطع...", color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
                Stage.READY -> {
                    s.info?.let { info ->
                        ReadyClipCard(
                            s = s,
                            info = info,
                            vm = vm,
                            onPickAudioFolder = onPickAudioFolder,
                            onStartDownload = onStartDownload
                        )
                    }
                }
                Stage.IDLE -> {
                    if (tasks.isEmpty() && s.error == null) {
                        QuickHintRow()
                    }
                }
            }

            // قائمة التنزيلات النشطة والأخيرة
            if (tasks.isNotEmpty()) {
                val hasFinished = tasks.any {
                    it.status == TaskStatus.COMPLETED ||
                        it.status == TaskStatus.FAILED ||
                        it.status == TaskStatus.CANCELED
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("التنزيلات")
                    if (hasFinished) {
                        Text(
                            text = "مسح المكتمل",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { vm.clearFinishedTasks() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tasks.forEach { task ->
                        DownloadTaskRow(
                            task = task,
                            onCancel = { vm.cancelTask(task.id) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            AudioFolderRow(
                folderLabel = s.audioFolderLabel,
                onClick = onPickAudioFolder
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TopBar(onPickAudioFolder: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AccentSoft)
                    .border(1.dp, Accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "كليب سيفر",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "تيك توك ويوتيوب",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(SurfaceCardBg)
                .border(1.dp, Hairline, RoundedCornerShape(9.dp))
                .clickable(onClick = onPickAudioFolder)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = "مجلد الصوتيات",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text("المجلد", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EngineStatusRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceCardBg)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(15.dp),
            strokeWidth = 2.dp,
            color = Accent
        )
        Spacer(Modifier.width(10.dp))
        Text("جاري تجهيز المحرك...", color = TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun UrlInputSection(s: UiState, vm: DownloadViewModel) {
    val clipboard = LocalClipboardManager.current
    val loading = s.stage == Stage.LOADING

    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = s.url,
                onValueChange = vm::onUrlChange,
                modifier = Modifier.weight(1f),
                enabled = !loading,
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 13.sp,
                    textDirection = TextDirection.Ltr
                ),
                placeholder = {
                    Text("الصق رابط المقطع هنا", color = TextMuted, fontSize = 13.sp)
                },
                trailingIcon = {
                    if (s.url.isNotEmpty() && !loading) {
                        IconButton(onClick = { vm.resetInput() }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "مسح",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { clipboard.getText()?.text?.let { vm.onUrlChange(it) } },
                            enabled = !loading
                        ) {
                            Icon(
                                Icons.Rounded.ContentPaste,
                                contentDescription = "لصق",
                                tint = Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { vm.analyze() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Hairline,
                    disabledBorderColor = Hairline,
                    focusedContainerColor = AppBg,
                    unfocusedContainerColor = AppBg,
                    cursorColor = Accent
                )
            )

            Box(
                modifier = Modifier
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!loading && s.url.isNotBlank()) Accent else SurfaceElevated)
                    .clickable(enabled = !loading && s.url.isNotBlank()) { vm.analyze() }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "تحليل",
                    tint = if (!loading && s.url.isNotBlank()) Color.White else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ReadyClipCard(
    s: UiState,
    info: ClipInfo,
    vm: DownloadViewModel,
    onPickAudioFolder: () -> Unit,
    onStartDownload: () -> Unit
) {
    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!info.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = info.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 88.dp, height = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                val meta = listOfNotNull(
                    info.uploader.takeIf { it.isNotBlank() },
                    info.durationSec.takeIf { it > 0 }?.let { formatClipDuration(it) }
                ).joinToString(" • ")
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(meta, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Hairline)
        Spacer(Modifier.height(12.dp))

        SegmentedModeToggle(selected = s.mode, onSelect = vm::setMode)

        Spacer(Modifier.height(12.dp))

        if (s.mode == Mode.VIDEO) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoQuality.entries.forEach { q ->
                    SelectChip(label = q.label, selected = s.quality == q) { vm.setQuality(q) }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioFormat.entries.forEach { fmt ->
                    SelectChip(
                        label = fmt.label,
                        selected = s.audioFormat == fmt,
                        modifier = Modifier.weight(1f)
                    ) { vm.setAudioFormat(fmt) }
                }
            }
            Spacer(Modifier.height(10.dp))
            InlineAudioFolderHint(
                folderLabel = s.audioFolderLabel,
                onClick = onPickAudioFolder
            )
        }

        Spacer(Modifier.height(14.dp))
        PrimaryActionButton(
            text = "تنزيل في الخلفية",
            icon = Icons.Rounded.Download,
            onClick = onStartDownload
        )
    }
}

@Composable
private fun QuickHintRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCardBg)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "شارك أي رابط من تيك توك أو يوتيوب واختر «كليب سيفر» لتظهر نافذة التنزيل السريعة بدون مغادرة التطبيق.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun AudioFolderRow(
    folderLabel: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCardBg)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = if (folderLabel != null) Accent else TextMuted,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "مجلد حفظ الصوتيات",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = folderLabel ?: "يُطلب منك اختياره أول مرة تنزّل صوت",
                    color = if (folderLabel != null) TextSecondary else TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (folderLabel != null) "تغيير" else "اختيار",
            color = Accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun InlineAudioFolderHint(
    folderLabel: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(AppBg)
            .border(1.dp, if (folderLabel == null) Accent.copy(alpha = 0.4f) else Hairline, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (folderLabel != null) "الحفظ في: $folderLabel" else "اختر مجلد الصوتيات (أول مرة فقط)",
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (folderLabel != null) "تغيير" else "تحديد",
            color = Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NoticeBanner(text: String, isError: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isError) DangerSoft else SurfaceCardBg)
            .border(1.dp, if (isError) Danger.copy(alpha = 0.45f) else Hairline, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (isError) Danger else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}
