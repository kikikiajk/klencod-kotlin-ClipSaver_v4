package com.clipsaver.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.clipsaver.app.DownloadTask
import com.clipsaver.app.Mode
import com.clipsaver.app.TaskStatus

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Hairline,
    backgroundColor: Color = SurfaceCardBg,
    paddingVertical: Int = 14,
    paddingHorizontal: Int = 14,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .padding(horizontal = paddingHorizontal.dp, vertical = paddingVertical.dp),
        content = content
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@Composable
fun PrimaryActionButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(Accent)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SubtleButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(SurfaceElevated)
            .border(1.dp, Hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SegmentedModeToggle(
    selected: Mode,
    onSelect: (Mode) -> Unit,
    modifier: Modifier = Modifier
) {
    val outer = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outer)
            .background(AppBg)
            .border(1.dp, Hairline, outer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SegmentItem(
            label = "فيديو",
            icon = Icons.Rounded.VideoFile,
            selected = selected == Mode.VIDEO,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(Mode.VIDEO) }
        )
        SegmentItem(
            label = "صوت",
            icon = Icons.Rounded.AudioFile,
            selected = selected == Mode.AUDIO,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(Mode.AUDIO) }
        )
    }
}

@Composable
private fun SegmentItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) SurfaceElevated else Color.Transparent,
        label = "seg_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) TextPrimary else TextSecondary,
        label = "seg_fg"
    )
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (selected) Modifier.border(1.dp, Hairline, shape) else Modifier
            )
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Accent else TextMuted,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val bg by animateColorAsState(if (selected) AccentSoft else SurfaceElevated, label = "chip_bg")
    val border by animateColorAsState(if (selected) Accent else Hairline, label = "chip_border")
    val textColor by animateColorAsState(if (selected) Color(0xFF7BE0B2) else TextPrimary, label = "chip_fg")

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun DownloadTaskRow(
    task: DownloadTask,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isActive = task.status == TaskStatus.QUEUED ||
        task.status == TaskStatus.DOWNLOADING ||
        task.status == TaskStatus.MERGING

    val typeTag = if (task.mode == Mode.AUDIO) task.audioFormat.label else task.quality.shortLabel

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCardBg)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // صورة مصغرة أو أيقونة نوع الملف
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (!task.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = task.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    imageVector = if (task.mode == Mode.AUDIO) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = task.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(SurfaceElevated)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(typeTag, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(5.dp))

            when (task.status) {
                TaskStatus.QUEUED -> {
                    Text("في الانتظار...", color = TextMuted, fontSize = 11.sp)
                }
                TaskStatus.DOWNLOADING, TaskStatus.MERGING -> {
                    val indeterminate = task.status == TaskStatus.MERGING || task.progress <= 0f
                    if (indeterminate) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = Accent,
                            trackColor = SurfaceElevated,
                            strokeCap = StrokeCap.Round
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { task.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = Accent,
                            trackColor = SurfaceElevated,
                            strokeCap = StrokeCap.Round
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val pct = (task.progress * 100f).toInt().coerceIn(0, 100)
                    val meta = when {
                        task.status == TaskStatus.MERGING -> "جاري المعالجة والحفظ..."
                        task.speedText.isNotBlank() && task.etaSec > 0 ->
                            "$pct%  •  ${task.speedText}  •  ${task.etaSec}ث"
                        task.speedText.isNotBlank() -> "$pct%  •  ${task.speedText}"
                        else -> "$pct%"
                    }
                    Text(meta, color = TextSecondary, fontSize = 11.sp)
                }
                TaskStatus.COMPLETED -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = task.saved?.folderLabel ?: "تم الحفظ",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TaskStatus.FAILED -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Danger,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = task.error?.lineSequence()?.firstOrNull().orEmpty().ifBlank { "فشل التنزيل" },
                            color = Danger,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TaskStatus.CANCELED -> {
                    Text("تم الإلغاء", color = TextMuted, fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        when {
            isActive -> {
                IconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "إلغاء",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            task.status == TaskStatus.COMPLETED && task.saved != null -> {
                IconButton(
                    onClick = {
                        val saved = task.saved
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(saved.uri, saved.mime)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AccentSoft)
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "فتح",
                        tint = Accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

fun formatClipDuration(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
