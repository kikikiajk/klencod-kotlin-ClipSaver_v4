package com.clipsaver.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.clipsaver.app.AudioFormat
import com.clipsaver.app.DownloadViewModel
import com.clipsaver.app.Mode
import com.clipsaver.app.Stage
import com.clipsaver.app.VideoQuality

@Composable
fun QuickDownloadSheet(
    vm: DownloadViewModel,
    onDismiss: () -> Unit,
    onPickAudioFolder: () -> Unit,
    onStartDownload: () -> Unit
) {
    val s by vm.state.collectAsState()
    var editingName by remember { mutableStateOf(false) }

    val sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(SurfaceCardBg)
                .border(1.dp, Hairline, sheetShape)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // مقبض السحب البسيط
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Hairline)
            )

            Spacer(Modifier.height(10.dp))

            // شريط العنوان
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "كليب سيفر",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (s.engineError != null) {
                SheetErrorRow(s.engineError!!)
                Spacer(Modifier.height(10.dp))
            }

            if (s.stage == Stage.LOADING || (!s.engineReady && s.info == null && s.error == null)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp,
                        color = Accent
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (!s.engineReady) "جاري تجهيز المحرك..." else "جاري تحليل الرابط...",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                s.error?.let {
                    SheetErrorRow(it)
                    Spacer(Modifier.height(10.dp))
                }

                s.info?.let { info ->
                    // معاينة مختصرة للمقطع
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
                                    .size(width = 76.dp, height = 50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceElevated)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.customFileName.ifBlank { info.title },
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 18.sp
                            )
                            val meta = listOfNotNull(
                                info.uploader.takeIf { it.isNotBlank() },
                                info.durationSec.takeIf { it > 0 }?.let { formatClipDuration(it) }
                            ).joinToString(" • ")
                            if (meta.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = meta,
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { editingName = !editingName },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "تعديل الاسم",
                                tint = if (editingName) Accent else TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = editingName) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = s.customFileName,
                                onValueChange = vm::onCustomFileNameChange,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("اسم الملف", color = TextMuted, fontSize = 13.sp) },
                                textStyle = TextStyle(
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    textDirection = TextDirection.Rtl
                                ),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Accent,
                                    unfocusedBorderColor = Hairline,
                                    focusedContainerColor = AppBg,
                                    unfocusedContainerColor = AppBg,
                                    cursorColor = Accent
                                )
                            )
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
                                SelectChip(label = q.label, selected = s.quality == q) {
                                    vm.setQuality(q)
                                }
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

                    Spacer(Modifier.height(16.dp))

                    val ctaText = if (s.mode == Mode.AUDIO && s.audioFolderLabel == null) {
                        "اختيار المجلد والتنزيل"
                    } else {
                        "تنزيل في الخلفية"
                    }
                    PrimaryActionButton(
                        text = ctaText,
                        icon = Icons.Rounded.Download,
                        enabled = s.stage == Stage.READY && s.info != null,
                        onClick = onStartDownload
                    )
                }

                if (s.info == null && s.error != null) {
                    Spacer(Modifier.height(8.dp))
                    SubtleButton(
                        text = "إعادة المحاولة",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vm.analyze() }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SheetErrorRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DangerSoft)
            .border(1.dp, Danger.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = Danger,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = TextPrimary, fontSize = 12.sp, lineHeight = 18.sp)
    }
}
