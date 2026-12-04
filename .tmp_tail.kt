/**
 * 月历中的日期格：日期数字 + 事项标签行（每行即迷你进度条，按当日完成比例加深填充）。
 *
 * 观感跟重构前那一版对齐：格子本身不画白卡片、不投影，只有「今天 / 选中」铺一层淡主色 +
 * 一圈描边；其余格子完全透出底下的玻璃背景色。42 个格子各自描边投影会互相打架，
 * 一眼看过去就是一片花，这也是之前日历显乱的主要原因。
 *
 * @param dayStart 当天 0 点时间戳
 * @param inMonth 是否属于当前展示月
 * @param isToday 是否今天
 * @param isSelected 是否为最后选中的日期
 * @param plans 当天生效计划
 * @param trips 当天旅游行程
 * @param secondsByPlan 计划 ID 到当天投入秒数的映射
 * @param onClick 点击日期回调
 * @param modifier 布局修饰符
 */
@Composable
internal fun CalendarGlassDayCell(
    dayStart: Long,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    plans: List<PlanEntity>,
    trips: List<TripEntity>,
    secondsByPlan: Map<Long, Long>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val planProgresses = remember(plans, secondsByPlan) {
        CalendarSummary.dayPlans(plans, secondsByPlan)
    }
    val dayNumber = remember(dayStart) {
        Calendar.getInstance().apply { timeInMillis = dayStart }.get(Calendar.DAY_OF_MONTH)
    }
    // 今天 / 选中日共用同一套高亮：整格铺淡主色 + 一圈主色描边，日期数字再落成实心圆
    val highlighted = isToday || isSelected
    val highlightFill = scheme.primary.copy(alpha = if (dark) 0.16f else 0.10f)
    val highlightBorder = scheme.primary.copy(alpha = if (dark) 0.50f else 0.55f)

    Box(
        modifier = modifier
            .clip(DayCellShape)
            .background(if (highlighted) highlightFill else Color.Transparent)
            .then(
                if (highlighted) {
                    Modifier.border(1.2.dp, highlightBorder, DayCellShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(3.dp)
    ) {
        Column {
            // 日期数字
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(DayNumberSize)
                    .clip(CircleShape)
                    .background(if (highlighted) scheme.primary else Color.Transparent)
            ) {
                Text(
                    text = dayNumber.toString(),
                    fontSize = if (highlighted) 12.sp else 11.sp,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        highlighted -> Color.White
                        !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.35f)
                        else -> scheme.onSurface
                    }
                )
            }
            // 事项标签（计划 + 行程，至多 3 个，超出显示 +N）：
            // 计划标签整行就是迷你进度条，行程标签只有淡色底 + emoji
            val planLabels = planProgresses.take(3)
            val tripLabels = trips.take((3 - planLabels.size).coerceAtLeast(0))
            planLabels.forEach { progress ->
                DayPlanLabel(progress = progress, dark = dark)
            }
            tripLabels.forEach { trip ->
                DayTripLabel(trip = trip)
            }
            if (planProgresses.size + trips.size > 3) {
                Text(
                    text = "+${planProgresses.size + trips.size - 3}",
                    fontSize = 8.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 3.dp)
                )
            }
        }
    }
}

/**
 * 日期格中的单条计划标签：整行淡计划色底，再按完成比例叠一截加深的计划色。
 *
 * 文字统一用同一档墨色、不跟计划色跑——彩色只出现在底色和左侧色条上，
 * 这样一行行叠下来才不会花；进度数字不再显示，标题因此能占满整行。
 *
 * @param progress 该规划当日独立进度
 * @param dark 当前是否深色主题
 */
@Composable
private fun DayPlanLabel(progress: CalendarPlanDayProgress, dark: Boolean) {
    val baseColor = parseThemeColor(progress.colorHex)
    val fraction = progress.percent.coerceIn(0, 100) / 100f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 1.dp)
            .clip(RoundedCornerShape(3.dp))
            .drawBehind {
                // 轨道与填充都用计划色的低透明度叠色：底是淡的一档，进度条是深的一档
                drawRect(baseColor.copy(alpha = if (dark) 0.22f else 0.18f))
                if (fraction > 0f) {
                    drawRect(
                        color = baseColor.copy(alpha = if (dark) 0.50f else 0.40f),
                        size = Size(size.width * fraction, size.height)
                    )
                }
            }
            .padding(horizontal = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(PlanBarWidth, PlanBarHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(baseColor)
        )
        Text(
            text = progress.title,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = 2.dp)
        )
    }
}

/**
 * 日期格中的单条旅游行程标签：emoji + 名称，无进度条，不参与完成率计算。
 *
 * @param trip 旅游行程实体
 */
@Composable
private fun DayTripLabel(trip: TripEntity) {
    val baseColor = parseThemeColor(trip.colorHex)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 1.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(baseColor.copy(alpha = if (LocalIsDarkTheme.current) 0.22f else 0.18f))
            .padding(horizontal = 3.dp)
    ) {
        Text(trip.emoji, fontSize = 8.sp)
        Text(
            text = trip.title,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = 2.dp)
        )
    }
}
