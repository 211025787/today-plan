package com.focuslist.app.ui.travel

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focuslist.app.ui.common.AppSheet
import com.focuslist.app.util.QuickStopDraft
import com.focuslist.app.util.QuickStopParser
import com.focuslist.app.util.TravelFormat
import kotlinx.coroutines.delay

/** 一句话示例：点一下直接填进输入框 */
private val QUICK_STOP_SAMPLES = listOf(
    "西湖 2 小时",
    "成都 2 天 → 丽江 3 天",
    "鼓浪屿半天"
)

/**
 * 一句话加地点：一行文字拆成「去哪 + 待多久」，预览确认后一次落库。
 *
 * 解析在 [QuickStopParser] 里，纯本地规则；认不出的地点不会丢，
 * 预览里标出来并提供「去地图选点」，避免把陌生地名硬塞进内置库里。
 *
 * @param color 行程主题色
 * @param lastStopName 上一站名称，用于一句「接着上一站往后排」的提示
 * @param onDismiss 关闭回调
 * @param onAdd 确认添加回调（只会有认出坐标的站点）
 * @param onPickOnMap 没认出地点时切到地图选点
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickStopSheet(
    color: Color,
    lastStopName: String?,
    onDismiss: () -> Unit,
    onAdd: (List<QuickStopDraft>) -> Unit,
    onPickOnMap: () -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val drafts = remember(input) { QuickStopParser.parse(input) }
    val ready = drafts.filter { it.resolved }
    val missing = drafts.filterNot { it.resolved }
    val totalMinutes = ready.sumOf { it.stayMinutes }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { input = it }
        }
    }

    LaunchedEffect(Unit) {
        delay(320)
        runCatching { focusRequester.requestFocus() }
    }

    AppSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "一句话加地点",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lastStopName
                    ?.let { "接着「$it」往后排，写清去哪、待多久就行" }
                    ?: "写清去哪、待多久就行，例如「西湖玩 2 小时」",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("西湖玩 2 小时，然后去乌镇住 1 天") },
                leadingIcon = {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = color)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (input.isNotEmpty()) {
                            IconButton(onClick = { input = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "清空")
                            }
                        }
                        IconButton(onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "说出地点，如：西湖玩两小时")
                            }
                            runCatching { voiceLauncher.launch(intent) }
                                .onFailure {
                                    Toast.makeText(context, "没有可用的语音识别", Toast.LENGTH_SHORT).show()
                                }
                        }) {
                            Icon(Icons.Default.Mic, contentDescription = "语音输入")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (ready.isNotEmpty()) onAdd(ready)
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    focusedBorderColor = color.copy(alpha = 0.55f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            )

            Spacer(modifier = Modifier.height(10.dp))
            // 示例：点一下直接填，省得想措辞；横向滚动而不是等分宽度，长句子不会被截断
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                QUICK_STOP_SAMPLES.forEach { sample ->
                    TravelChip(
                        text = sample,
                        selected = false,
                        color = color,
                        onClick = { input = sample }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (drafts.isEmpty()) {
                QuickStopHint(color = color)
            } else {
                drafts.forEachIndexed { index, draft ->
                    QuickStopPreviewRow(index = index, draft = draft, color = color)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (missing.isEmpty() && ready.isNotEmpty()) {
                    Text(
                        text = "共 ${ready.size} 站" +
                            if (totalMinutes > 0) " · 停留 ${TravelFormat.compact(totalMinutes)}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (missing.isNotEmpty()) {
                    TextButton(onClick = onPickOnMap) {
                        Icon(
                            Icons.Default.PinDrop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("地图选点")
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { onAdd(ready) },
                    enabled = ready.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = color),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 20.dp,
                        vertical = 11.dp
                    )
                ) {
                    Text(
                        text = if (ready.isEmpty()) "添加地点" else "添加 ${ready.size} 站",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * 输入为空时的引导块：给两句能直接照抄的写法。
 *
 * @param color 主题色
 */
@Composable
private fun QuickStopHint(color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "可以这样写",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "· 西湖玩 2 小时\n· 去成都住 2 天\n· 成都 2 天 → 丽江 3 天",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp
        )
        Text(
            text = "时长写「天 / 小时 / 分钟」，站与站用「，」或「→」隔开",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
    }
}

/**
 * 预览一行：第几站 + 地点名 + 地区 + 停留时长；没认出来时标红并给出替代做法。
 *
 * @param index 序号（0 起）
 * @param draft 解析结果
 * @param color 主题色
 */
@Composable
private fun QuickStopPreviewRow(index: Int, draft: QuickStopDraft, color: Color) {
    val resolved = draft.resolved
    val danger = MaterialTheme.colorScheme.error
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (resolved) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                else danger.copy(alpha = 0.10f)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (resolved) color else danger)
        ) {
            Text(
                text = "${index + 1}",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = draft.place?.name ?: draft.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (resolved) {
                    draft.place?.region.orEmpty()
                } else {
                    "内置目的地里没找到，可以改成附近城市，或点地图选点"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (resolved) MaterialTheme.colorScheme.onSurfaceVariant else danger,
                maxLines = 2
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (draft.stayMinutes > 0) TravelFormat.compact(draft.stayMinutes) else "路过",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (resolved) color else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
