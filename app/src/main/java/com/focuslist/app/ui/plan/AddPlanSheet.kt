package com.focuslist.app.ui.plan

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.ui.graphics.SolidColor
import com.focuslist.app.ui.common.DateRangePickerDialogWrapper
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.ui.common.AppSheet
import com.focuslist.app.ui.common.fieldGlassBorder
import com.focuslist.app.ui.common.fieldGlassFill
import com.focuslist.app.ui.common.sheetGlassColor
import com.focuslist.app.ui.common.DatePickerDialogWrapper
import com.focuslist.app.ui.common.GlassCard
import com.focuslist.app.ui.theme.parseThemeColor
import com.focuslist.app.util.DateUtils
import com.focuslist.app.util.DayRule
import com.focuslist.app.util.Money
import com.focuslist.app.util.PlanSchedule
import com.focuslist.app.util.PlanAdvice
import com.focuslist.app.util.PlanCategory
import com.focuslist.app.util.PlanTemplate
import com.focuslist.app.util.PlanTemplates
import com.focuslist.app.util.QuickPlanDraft
import com.focuslist.app.util.QuickPlanParser
import com.focuslist.app.util.WeekdayMask
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** 月日格式 */
private val dayFormat = SimpleDateFormat("M月d日", Locale.CHINA)

/** 预览里的短日期格式 */
private val shortDayFormat = SimpleDateFormat("M/d", Locale.CHINA)

/** 周几名称，按 Calendar.DAY_OF_WEEK - 1 取用 */
private val weekdayNames = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

/**
 * 某天是周几。
 *
 * @param dayStart 当天 0 点时间戳
 * @return 「周一」…「周日」
 */
private fun weekdayName(dayStart: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = dayStart
    return weekdayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]
}

/** 执行规则选项：每天 */
private const val MODE_EVERY = 0

/** 执行规则选项：自定义周几（多选） */
private const val MODE_PICK = 1

/** 执行规则选项：仅工作日（跳过法定节假日） */
private const val MODE_WORKDAY = 2

/** 执行规则选项：仅休息日（含法定节假日） */
private const val MODE_REST = 3

/** 一句话示例：输入框为空时横排展示，点一下直接填进去 */
private val QUICK_SAMPLES = listOf(
    "每天读书 30 分钟 📚 到年底",
    "工作日 健身 45 分钟 💪 坚持 30 天",
    "每周一三五 跑步 20 分钟 🏃"
)

/**
 * 添加计划底部弹层：一句话快速填写 + 名称、图标、颜色、每日目标时长、生效日期范围、重复规则。
 *
 * 顶部是「一句话填写」：一行文字（如「每天读书 30 分钟 📚 到年底」）即时解析成
 * 名称 / 图标 / 配色 / 分类 / 时长 / 区间 / 重复规则填进下面的表单，之后仍可逐项微调；
 * 解析全在本地（[QuickPlanParser]），不联网，输入框右侧可语音。
 *
 * 模板条：点一下把名称 / 图标 / 配色 / 时长 / 区间一次性填好；
 * 保存后这套配置会被自动记住，下次直接复用。
 *
 * 「重复」区决定这个计划落在范围里的哪些日子：每天、自选周几（可多选）、
 * 工作日（不含法定节假日）、休息日（含法定节假日）。选完会实时算出共几天、
 * 首次是哪天，并把日期横向列出来——所见即最终写进日历的那些天。
 *
 * @param templates 已保存的计划模板（按复用次数排序）
 * @param onDismiss 关闭回调
 * @param onSave 保存回调（产出新计划实体）
 * @param onRemember 记住本次配置的回调
 * @param onDeleteTemplate 删除模板回调（长按 chip）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddPlanSheet(
    templates: List<PlanTemplate> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (PlanEntity) -> Unit,
    onRemember: (PlanTemplate) -> Unit = {},
    onDeleteTemplate: (PlanTemplate) -> Unit = {}
) {
    val context = LocalContext.current
    // 「今天」0 点：默认区间与一句话里的相对日期（今天 / 明天 / 到年底）都按它算
    val today = remember { DateUtils.startOfDay(System.currentTimeMillis()) }
    var title by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(PlanIconPool.first()) }
    var colorHex by remember { mutableStateOf(PlanColorPool.first()) }
    var category by remember { mutableStateOf(PlanCategory.OTHER) }
    var goalMinutes by remember { mutableIntStateOf(30) }
    // 理财计划的“目标”是钱不是时间：这里存用户输入的元（不含符号）与方向（支出=负）
    var moneyText by remember { mutableStateOf("") }
    var moneyExpense by remember { mutableStateOf(true) }
    // 默认生效范围：今天起 30 天
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today + 30 * DateUtils.DAY_MILLIS) }
    // 理财只记一天，不需要范围：默认今天，选完直接把起止都落在这天
    var financeDate by remember { mutableStateOf(today) }
    // 重复规则：默认每天都做，与升级前的老计划一致
    var ruleMode by remember { mutableIntStateOf(MODE_EVERY) }
    var weekdaysMask by remember { mutableIntStateOf(WeekdayMask.NONE) }
    // 一句话填写的原文；为空时表单保持不动，不会把已填好的内容清掉
    var quickInput by remember { mutableStateOf("") }

    /**
     * 把一句话解析结果填进表单。名称 / 图标 / 配色 / 分类 / 时长 / 区间 / 重复一次到位，
     * 没写出标题（空串、纯符号）时什么都不动。
     */
    fun applyQuick(draft: QuickPlanDraft) {
        if (!draft.hasTitle()) return
        title = draft.title
        // 解析器给的是 emoji：能对上矢量图标池就存 key，对不上仍按 emoji 存（渲染有兜底）
        icon = PlanIconOptions.firstOrNull { it.emoji == draft.icon }?.key ?: draft.icon
        colorHex = PlanColorPool[QuickPlanParser.colorIndex(draft.title, PlanColorPool.size)]
        category = PlanCategory.fromAdvice(PlanAdvice.suggest(draft.title)?.category)
        goalMinutes = draft.dailyGoalMinutes
        startDate = draft.startDate
        endDate = draft.endDate
        weekdaysMask = draft.weekdaysMask
        ruleMode = when {
            draft.dayRule == DayRule.WORKDAY -> MODE_WORKDAY
            draft.dayRule == DayRule.REST_DAY -> MODE_REST
            draft.weekdaysMask != WeekdayMask.NONE && draft.weekdaysMask != WeekdayMask.ALL -> MODE_PICK
            else -> MODE_EVERY
        }
    }

    /** 一句话输入变化：记住原文并即时解析填表 */
    fun onQuickInput(raw: String) {
        quickInput = raw
        if (raw.isNotBlank()) applyQuick(QuickPlanParser.parse(raw, today))
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { onQuickInput(it) }
        }
    }

    // 日期选择器目标：true 改开始，false 改结束
    var showDatePicker by remember { mutableStateOf(false) }
    // 理财的单日选择器
    var showFinanceDatePicker by remember { mutableStateOf(false) }

    // 理财：目标按「正负金额」填；其它分类仍是每日时长
    val isFinance = category == PlanCategory.FINANCE
    // 区间保证正序，用户把结束选到开始之前也能正常保存。
    // 理财只记一天：起止都落在选中的那一天，重复规则也就没意义了。
    val rangeStart = if (isFinance) financeDate else minOf(startDate, endDate)
    val rangeEnd = if (isFinance) financeDate else maxOf(startDate, endDate)
    val effectiveRule = if (isFinance) {
        DayRule.EVERY_DAY
    } else {
        when (ruleMode) {
            MODE_WORKDAY -> DayRule.WORKDAY
            MODE_REST -> DayRule.REST_DAY
            else -> DayRule.EVERY_DAY
        }
    }
    // 自定义周几但一个都没选时按「每天」处理，避免存出一个永远不生效的计划
    val effectiveMask = if (isFinance) {
        WeekdayMask.ALL
    } else if (ruleMode == MODE_PICK && weekdaysMask != WeekdayMask.NONE) {
        weekdaysMask
    } else {
        WeekdayMask.ALL
    }
    val activeDays = remember(rangeStart, rangeEnd, effectiveMask, effectiveRule) {
        PlanSchedule.activeDays(rangeStart, rangeEnd, effectiveMask, effectiveRule, 60)
    }
    val activeCount = remember(rangeStart, rangeEnd, effectiveMask, effectiveRule) {
        PlanSchedule.countActive(rangeStart, rangeEnd, effectiveMask, effectiveRule)
    }
    // 按标题类别给出节奏建议（健身要休息、学习要每天…）
    val advice = remember(title) { PlanAdvice.suggest(title) }
    val adviceApplied = advice != null &&
        effectiveRule == advice.rule &&
        effectiveMask == advice.mask
    // 理财：金额输入（正负由支出/收入胶囊决定）
    val moneyCents = Money.parseCents(moneyText, moneyExpense)
    val goalReady = if (isFinance) moneyCents != null else true

    val sheetState = rememberModalBottomSheetState(
        // 表单较高，直接完全展开，不要停在半屏还要再滑一下
        skipPartiallyExpanded = true
    )
    AppSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 理财不是「养成的计划」，是记在今天（或某一天）的一笔账
            Text(
                if (isFinance) "记一笔" else "添加计划",
                style = MaterialTheme.typography.titleMedium
            )

            // 一句话填写：⚡ 玻璃输入框 + 语音按钮，边打边把下面整张表单填好；
            // 清空输入不动表单，免得手改过的内容被一句话的「空」冲掉
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldGlassFill())
                    .border(1.dp, fieldGlassBorder(), RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (quickInput.isEmpty()) {
                        Text(
                            text = "一句话填写：每天读书 30 分钟 📚 到年底",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = quickInput,
                        onValueChange = { onQuickInput(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "说出计划，如：每天读书 30 分钟")
                        }
                        runCatching { voiceLauncher.launch(intent) }
                            .onFailure {
                                Toast.makeText(context, "没有可用的语音识别", Toast.LENGTH_SHORT).show()
                            }
                    }
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "语音输入",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            }
            // 还没写时给三条示例：不知道能怎么写就点一下，填进去再改
            if (quickInput.isEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    QUICK_SAMPLES.forEach { sample ->
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable { onQuickInput(sample) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            PlanTemplateBar(
                templates = templates,
                onPick = { template ->
                    // 模板是另一套「一键填入」：清掉一句话原文，表单以模板为准
                    quickInput = ""
                    title = template.title
                    icon = if (template.icon in PlanIconPool) template.icon else PlanIconPool.first()
                    colorHex = template.colorHex
                    category = PlanCategory.fromAdvice(PlanAdvice.suggest(template.title)?.category)
                    goalMinutes = template.dailyMinutes
                    val (start, end) = PlanTemplates.range(template.durationDays, System.currentTimeMillis())
                    startDate = start
                    endDate = end
                },
                onDelete = onDeleteTemplate
            )

            // 名称输入：玻璃胶囊输入区，弱化边框、只留内高光，和弹层整体是一块玻璃
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldGlassFill())
                    .border(1.dp, fieldGlassBorder(), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 15.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (title.isEmpty()) {
                        Text(
                            text = "计划名称，如：健身 / 学习英语",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 分类选择：日期单元格显示分类徽标，并使用分类色绘制独立进度条。
            Text("分类", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlanCategory.entries.forEach { item ->
                    val selected = category == item
                    val categoryColor = parseThemeColor(item.colorHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) {
                                    categoryColor.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                }
                            )
                            .clickable { category = item }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        // 分类色小圆点 + 分类名：原来拼「运 运动」会重复一个字，看着像错字
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(categoryColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) categoryColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            // 图标选择：6 列网格，每个图标一个等大的圆底，选中一档用主题色淡底 + 描边
            Text("图标", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 图标：铺满 6 列、固定显示两行，剩下的上下滑动看
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.fillMaxWidth().height(84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PlanIconOptions.size) { index ->
                    val option = PlanIconOptions[index]
                    val picked = option.key == icon
                    val primary = MaterialTheme.colorScheme.primary
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (picked) primary.copy(alpha = 0.12f) else Color.Transparent)
                            .then(
                                if (picked) Modifier.border(1.5.dp, primary, CircleShape) else Modifier
                            )
                            .clickable { icon = option.key }
                    ) {
                        PlanIconBadge(
                            icon = option.key,
                            side = 28.dp,
                            tint = parseThemeColor(option.tintHex)
                        )
                    }
                }
            }

            // 颜色选择
            Text("颜色", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlanColorPool.forEach { hex ->
                    val color = parseThemeColor(hex)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { colorHex = hex }
                    ) {
                        if (colorHex == hex) {
                            Text("✓", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 理财：目标记的是钱（支出为负、收入为正），不该出现在分钟滑杆上
            if (isFinance) {
                FinanceGoalInput(
                    amount = moneyText,
                    expense = moneyExpense,
                    onAmountChange = { moneyText = it },
                    onExpenseChange = { moneyExpense = it }
                )
            } else {
            // 每日目标时长：自绘轨道 + 大圆手柄，拖到手边就能看出当前值
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("每日目标时长", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$goalMinutes",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = " 分钟",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                )
            }
            val accent = MaterialTheme.colorScheme.primary
            Slider(
                value = goalMinutes.toFloat(),
                onValueChange = { goalMinutes = (it / 5f).roundToInt() * 5 },
                valueRange = PlanTemplates.MIN_MINUTES.toFloat()..PlanTemplates.MAX_MINUTES.toFloat(),
                modifier = Modifier.fillMaxWidth().height(36.dp),
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.5.dp, accent, CircleShape)
                    )
                },
                track = { sliderState ->
                    val span = (sliderState.valueRange.endInclusive - sliderState.valueRange.start)
                        .coerceAtLeast(0.001f)
                    val frac = ((sliderState.value - sliderState.valueRange.start) / span).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accent.copy(alpha = 0.65f), accent)
                                    )
                                )
                        )
                    }
                }
            )
            }

            if (isFinance) {
                // 理财是「记一笔」：不选范围、不设重复，只指定哪一天
                Text(
                    "日期",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, fieldGlassBorder(), RoundedCornerShape(14.dp))
                        .clickable { showFinanceDatePicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${dayFormat.format(Date(financeDate))} ${weekdayName(financeDate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "选择日期",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "只记这一天，不按天重复",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // 生效日期范围
                Text("执行日期范围", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // 点一次直接选整段：日期范围选择器可以一次拖出起止两天
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, fieldGlassBorder(), RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${dayFormat.format(Date(startDate))} – ${dayFormat.format(Date(endDate))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "选择范围",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // 重复规则：决定范围里哪些天真的要执行
                Text("重复", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RuleChip(
                        label = "每天",
                        selected = ruleMode == MODE_EVERY,
                        onClick = { ruleMode = MODE_EVERY }
                    )
                    RuleChip(
                        label = "自选周几",
                        selected = ruleMode == MODE_PICK,
                        onClick = {
                            ruleMode = MODE_PICK
                            // 首次切到自定义时给个合理默认：周一到周五
                            if (weekdaysMask == WeekdayMask.NONE) {
                                weekdaysMask = WeekdayMask.WEEKDAYS
                            }
                        }
                    )
                    RuleChip(
                        label = "工作日",
                        selected = ruleMode == MODE_WORKDAY,
                        onClick = { ruleMode = MODE_WORKDAY }
                    )
                    RuleChip(
                        label = "休息日",
                        selected = ruleMode == MODE_REST,
                        onClick = { ruleMode = MODE_REST }
                    )
                }

                if (ruleMode == MODE_PICK) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        WeekdayMask.ORDER.forEachIndexed { index, bit ->
                            val on = (weekdaysMask and bit) != 0
                            Text(
                                text = WeekdayMask.LABELS[index],
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(
                                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        weekdaysMask = if (on) {
                                            weekdaysMask and bit.inv()
                                        } else {
                                            weekdaysMask or bit
                                        }
                                    }
                                    .padding(vertical = 9.dp)
                            )
                        }
                    }
                    if (weekdaysMask == WeekdayMask.NONE) {
                        // 全都不选时按每天处理（与老计划一致），先把规则说清楚
                        Text(
                            text = "一个都不选时按「每天」执行",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 结果预览：共几天 + 具体落到哪些日期，避免「选了范围却不知道落在哪天」
                RulePreview(
                    summary = "${PlanSchedule.describe(effectiveMask, effectiveRule)} · 共 $activeCount 天",
                    days = activeDays,
                    moreCount = (activeCount - activeDays.size).coerceAtLeast(0)
                )
            }

            // 智能建议：不同类别节奏不同，健身留恢复日、学习每天坚持
            val tip = advice
            if (tip != null && !adviceApplied) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "💡 ${tip.category}计划建议",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${tip.summary} · 每天 ${tip.minutes} 分钟",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = tip.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        TextButton(
                            onClick = {
                                when {
                                    tip.rule == DayRule.WORKDAY -> ruleMode = MODE_WORKDAY
                                    tip.rule == DayRule.REST_DAY -> ruleMode = MODE_REST
                                    tip.mask == WeekdayMask.ALL -> ruleMode = MODE_EVERY
                                    else -> {
                                        ruleMode = MODE_PICK
                                        weekdaysMask = tip.mask
                                    }
                                }
                                goalMinutes = tip.minutes
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("按建议设置") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        onSave(
                            PlanEntity(
                                title = title.trim(),
                                icon = icon,
                                category = category.storageKey,
                                colorHex = colorHex,
                                dailyGoalMinutes = goalMinutes,
                                dailyGoalCents = if (isFinance) (moneyCents ?: 0L) else 0L,
                                startDate = rangeStart,
                                endDate = rangeEnd,
                                weekdaysMask = effectiveMask,
                                dayRule = effectiveRule
                            )
                        )
                        // 自动沉淀为模板，下次一键复用。
                        // 理财是「记一笔」而不是要养成的习惯（模板也只存分钟数），不往里塞。
                        if (!isFinance) {
                            PlanTemplates.create(
                                title = title,
                                icon = icon,
                                dailyMinutes = goalMinutes,
                                durationDays = PlanTemplates.daysBetween(rangeStart, rangeEnd),
                                colorHex = colorHex
                            )?.let(onRemember)
                        }
                    },
                    enabled = title.isNotBlank() && activeCount > 0 && goalReady,
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
            }
        }
    }

    if (showDatePicker) {
        DateRangePickerDialogWrapper(
            initialStart = startDate,
            initialEnd = endDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { start, end ->
                val s0 = DateUtils.startOfDay(minOf(start, end))
                val e0 = DateUtils.startOfDay(maxOf(start, end))
                startDate = s0
                endDate = e0
                showDatePicker = false
            }
        )
    }

    // 理财只选一天，用单日选择器（不出范围那种两头拖的界面）
    if (showFinanceDatePicker) {
        DatePickerDialogWrapper(
            initialMillis = financeDate,
            onDismiss = { showFinanceDatePicker = false },
            onConfirm = { picked ->
                financeDate = DateUtils.startOfDay(picked)
                showFinanceDatePicker = false
            }
        )
    }
}

/**
 * 重复规则的单个选项 chip。
 *
 * @param label 文案
 * @param selected 是否选中
 * @param onClick 点击回调
 */
@Composable
private fun RuleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/**
 * 规则结果预览：一行结论 + 横向滚动的日期列表。
 *
 * 日期只是一个可读性辅助，真正的落库依据是规则字段本身；
 * 所以这里最多列 60 个，剩下的用「还有 N 天」概括。
 *
 * @param summary 结论文案，如「每周一、三、五 · 共 12 天」
 * @param days 前若干个执行日（0 点时间戳）
 * @param moreCount 未列出的执行日数量
 */
@Composable
private fun RulePreview(summary: String, days: List<Long>, moreCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = summary,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.weight(1f))
            if (days.isEmpty()) {
                Text(
                    text = "范围内没有符合的日期",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    text = "首次 ${dayFormat.format(Date(days.first()))} " + weekdayName(days.first()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (days.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                days.forEach { day ->
                    Text(
                        text = shortDayFormat.format(Date(day)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (moreCount > 0) {
                    Text(
                        text = "还有 $moreCount 天",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * 日期选择 chip 按钮。
 *
 * @param label 文案
 * @param onClick 点击回调
 */
@Composable
private fun DateChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** 支出用红、收入用绿：和记账应用的习惯一致，扫一眼就知道方向。 */
private val ExpenseRed = Color(0xFFE0523F)
private val IncomeGreen = Color(0xFF2E9E6B)

/**
 * 理财计划的「每日目标金额」输入。
 *
 * 理财不该按分钟计时，目标是钱：支出填负数、收入填正数，
 * 所以这里给的是「支出 / 收入」两个方向键 + 一个金额输入框，
 * 而不是时长滑杆。输入框只收数字和一个小数点（最多两位）。
 *
 * @param amount 当前输入的元金额（不含符号）
 * @param expense true=支出（存成负数），false=收入（存成正数）
 * @param onAmountChange 金额文本变化回调
 * @param onExpenseChange 方向切换回调
 */
@Composable
private fun FinanceGoalInput(
    amount: String,
    expense: Boolean,
    onAmountChange: (String) -> Unit,
    onExpenseChange: (Boolean) -> Unit
) {
    val accent = if (expense) ExpenseRed else IncomeGreen
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "金额",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.weight(1f))
        // 方向切换：两枚胶囊，选中那枚用对应的红/绿实底
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                .padding(3.dp)
        ) {
            listOf("支出" to true, "收入" to false).forEach { (label, isExpense) ->
                val picked = expense == isExpense
                val tone = if (isExpense) ExpenseRed else IncomeGreen
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (picked) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (picked) tone else Color.Transparent)
                        .clickable { onExpenseChange(isExpense) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(fieldGlassFill())
            .border(1.dp, fieldGlassBorder(), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "¥",
            style = MaterialTheme.typography.headlineSmall,
            color = accent
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (amount.isEmpty()) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                )
            }
            BasicTextField(
                value = amount,
                onValueChange = { raw ->
                    // 只允许数字与一个小数点，小数最多两位：手滑不会把金额打成一堆符号
                    val cleaned = raw.filter { it.isDigit() || it == '.' }
                    val dot = cleaned.indexOf('.')
                    val safe = if (dot < 0) {
                        cleaned.take(9)
                    } else {
                        cleaned.substring(0, dot + 1).take(10) + cleaned.substring(dot + 1).take(2)
                    }
                    // 超过上限（1 亿）的输入直接不接收：与其存下一个撑破布局的数，
                    // 不如让输入框停在能用的最大值上
                    val cents = Money.parseCents(safe, true) ?: 0L
                    if (-cents > Money.MAX_CENTS) return@BasicTextField
                    onAmountChange(safe)
                },
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = accent),
                cursorBrush = SolidColor(accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = if (expense) "支出" else "收入",
            style = MaterialTheme.typography.labelSmall,
            color = accent.copy(alpha = 0.8f)
        )
    }
    Text(
        text = "支出与收入分开累计，首页统计卡里看当月合计",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
