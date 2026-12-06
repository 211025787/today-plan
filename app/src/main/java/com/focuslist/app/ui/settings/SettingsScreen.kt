package com.focuslist.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focuslist.app.AppContainer
import com.focuslist.app.R
import com.focuslist.app.data.prefs.TravelPrefs
import com.focuslist.app.ui.common.GlassCard
import com.focuslist.app.ui.theme.ThemeColors
import com.focuslist.app.util.BackupHealth

/**
 * 开源地址：设置页「关于」里点一下就用系统浏览器打开。
 */
private const val GITHUB_URL = "https://github.com/211025787/today-plan"

/**
 * 「设置」页：只放入口，具体设置在各自的子页面里。
 *
 * 每一项都是一行「图标 + 名称 + 当前状态摘要」，一眼能看出现在是什么配置，
 * 点进去再改——设置项变多以后不会再挤成一大张卡片。
 *
 * 统计入口刻意不放在这里：日历计划统计在日历主页顶栏，专注统计在专注页顶栏，
 * 各自贴着自己要统计的数据源，不用在一堆偏好项里翻。
 *
 * @param container 依赖容器
 * @param onOpen 打开子页面回调，参数为 [SettingsRoutes] 中的路由
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpen: (String) -> Unit = {}
) {
    val viewModel: SettingsViewModel = viewModel { SettingsViewModel(container.settingsStore) }
    val settings by viewModel.settings.collectAsState()
    val templates by viewModel.planTemplates.collectAsState()
    val lastBackupAt by viewModel.lastBackupAt.collectAsState()
    val context = LocalContext.current
    // 版本号从包信息读取，避免手写
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }

    // 从子页面返回时重读一遍只在页面外维护的状态（例如高德 Key）
    val uriHandler = LocalUriHandler.current
    val travelPrefs = remember { TravelPrefs(context) }
    var resumeTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val amapConfigured = remember(resumeTick) { travelPrefs.amapKey.isNotBlank() }

    // 各入口右侧的状态摘要
    val themeSummary = remember(settings.themeMode, settings.themeColor) {
        val mode = when (settings.themeMode) {
            "LIGHT" -> "浅色"
            "DARK" -> "深色"
            else -> "跟随系统"
        }
        val colorName = ThemeColors.firstOrNull { it.second == settings.themeColor }?.first ?: "自定义"
        "$mode · $colorName"
    }
    val reminderSummary = if (settings.planReachGoalSound || settings.planReachGoalVibrate) {
        listOfNotNull(
            "响铃".takeIf { settings.planReachGoalSound },
            "震动".takeIf { settings.planReachGoalVibrate }
        ).joinToString("、") +
            if (settings.planReachGoalLeadMinutes > 0) {
                " · 提前 ${settings.planReachGoalLeadMinutes} 分钟提醒"
            } else {
                " · 计划达标时提醒"
            }
    } else {
        "已关闭，计划达标时不会提醒"
    }
    val templateSummary = if (templates.isEmpty()) {
        "还没有模板，添加计划后会自动记住"
    } else {
        "${templates.size} 个模板 · 用得最多的排前面"
    }
    val capsuleSummary = if (settings.capsuleEnabled) {
        "已开启 · 宽度 ${if (settings.capsuleWidthDp == 0) "自适应" else "${settings.capsuleWidthDp}dp"} · 不透明度 ${settings.capsuleAlpha}%"
    } else {
        "未开启，点此设置外观与权限"
    }
    val mapSummary = if (amapConfigured) {
        "高德 Key 已配置，可按名称搜具体地点"
    } else {
        "未配置 Key，仅用内置目的地与地图点选"
    }
    val backupSummary = "${BackupHealth.statusText(lastBackupAt)} · ${BackupHealth.level(lastBackupAt).label}"

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("设置", style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 概览
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("暖历", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (versionName.isNotEmpty()) "v$versionName · 数据仅保存在本机" else "数据仅保存在本机",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    // 应用自己的启动图标：自适应图标是 <adaptive-icon>，painterResource 不支持，
                    // 所以拆成「暖棕底 + 日轮前景」自己拼，跟桌面上的图标是同一套形状与配色
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF1C1714))
                    ) {
                        // 前端矢量是 108dp 画布、主体只占中间 42dp，直接铺满会显得很小；
                        // 放大到 54dp 再让 Box 裁掉四周留白，主体才接近桌面图标那种占比
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
            }

            SettingsSectionLabel("设置")
            SettingsEntryCard("🎨", "外观", themeSummary) { onOpen(SettingsRoutes.APPEARANCE) }
            SettingsEntryCard("🎯", "每日目标", "${settings.dailyGoalMinutes} 分钟 / 天") {
                onOpen(SettingsRoutes.DAILY_GOAL)
            }
            SettingsEntryCard("🔔", "提醒", reminderSummary) { onOpen(SettingsRoutes.REMINDER) }
            SettingsEntryCard("🧩", "计划模板", templateSummary) { onOpen(SettingsRoutes.TEMPLATES) }
            SettingsEntryCard("🫧", "悬浮胶囊", capsuleSummary) { onOpen(SettingsRoutes.CAPSULE) }
            SettingsEntryCard("🗺", "地图与搜索", mapSummary) { onOpen(SettingsRoutes.MAP_SEARCH) }
            SettingsEntryCard("💾", "数据备份", backupSummary) { onOpen(SettingsRoutes.BACKUP) }

            // 统计入口不放在设置里：计划统计在日历主页顶栏，专注统计在专注页顶栏。
            // 这样打开即见，也不用在一堆偏好项里找数据。
            Text(
                text = "统计在哪？日历主页右上角看计划总览，专注页右上角看专注统计。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )

            SettingsSectionLabel("关于")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "数据本地优先：计划、番茄记录、备注与行程都只保存在本机，不上传；" +
                            "只有旅游规划的地图底图、真实路线与地点搜索按需联网。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // 开源地址：点一下用系统浏览器打开
                    Text(
                        text = "GitHub · 211025787/today-plan",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { runCatching { uriHandler.openUri(GITHUB_URL) } }
                            .padding(vertical = 2.dp)
                    )
                    Text(
                        text = "源码公开，欢迎提交 issue 与建议。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
