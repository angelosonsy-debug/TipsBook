package com.angeloapps.tipsbook.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.angeloapps.tipsbook.R
import com.angeloapps.tipsbook.data.AppSettings
import com.angeloapps.tipsbook.data.BackupManager
import com.angeloapps.tipsbook.data.HolidayEntity
import com.angeloapps.tipsbook.data.SettingsRepository
import com.angeloapps.tipsbook.data.SATURDAY_FIRST_ORDER
import com.angeloapps.tipsbook.data.TipEntity
import com.angeloapps.tipsbook.data.TipsDao
import com.angeloapps.tipsbook.domain.PeriodStats
import com.angeloapps.tipsbook.domain.StatsCalculator
import com.angeloapps.tipsbook.reminder.ReminderScheduler
import com.angeloapps.tipsbook.reminder.ReminderReceiver
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CAIRO_ZONE: ZoneId = ZoneId.of("Africa/Cairo")
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale("ar", "EG"))
private val ARABIC_DAY_NAMES = mapOf(
    DayOfWeek.SATURDAY to "السبت",
    DayOfWeek.SUNDAY to "الأحد",
    DayOfWeek.MONDAY to "الاثنين",
    DayOfWeek.TUESDAY to "الثلاثاء",
    DayOfWeek.WEDNESDAY to "الأربعاء",
    DayOfWeek.THURSDAY to "الخميس",
    DayOfWeek.FRIDAY to "الجمعة"
)

private enum class AppTab(val title: String) {
    HOME("الرئيسية"), RECORDS("السجل"), REPORTS("التقارير"), SETTINGS("الإعدادات")
}

private enum class ReportMode(val title: String) {
    DAY("يومي"), WEEK("أسبوعي"), MONTH("شهري")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipsBookApp(
    context: Context,
    dao: TipsDao,
    settingsRepository: SettingsRepository
) {
    val entries by dao.observeEntries().collectAsState(initial = emptyList())
    val holidays by dao.observeHolidays().collectAsState(initial = emptyList())
    val settings by settingsRepository.settings.collectAsState(initial = AppSettings.defaults())
    val today = LocalDate.now(CAIRO_ZONE)
    val holidayDates = remember(holidays) {
        holidays.mapNotNull { runCatching { LocalDate.parse(it.holidayDate) }.getOrNull() }.toSet()
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var tab by remember { mutableStateOf(AppTab.HOME) }
    var selectedDate by remember { mutableStateOf(today) }
    var reportMode by remember { mutableStateOf(ReportMode.WEEK) }
    var editingEntry by remember { mutableStateOf<TipEntity?>(null) }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf<TipEntity?>(null) }
    var pendingRestore by remember { mutableStateOf<BackupManager.Payload?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        scope.launch {
            if (granted) {
                try {
                    settingsRepository.save(settings.copy(reminderEnabled = true))
                    snackbar.showSnackbar("تم السماح بالإشعارات وتفعيل تذكير نهاية العمل")
                } catch (error: Throwable) {
                    snackbar.showSnackbar(error.message ?: "تعذر تفعيل التذكير")
                }
            } else {
                snackbar.showSnackbar("لم يتم السماح بالإشعارات. يمكنك تفعيلها من إعدادات التطبيق ثم المحاولة مرة أخرى.")
            }
        }
    }
    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) { BackupManager.exportJson(context, uri, entries, holidays, settings) }
                snackbar.showSnackbar("تم إنشاء النسخة الاحتياطية")
            } catch (error: Throwable) {
                snackbar.showSnackbar("تعذر إنشاء النسخة: ${error.message ?: "خطأ غير معروف"}")
            }
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) { BackupManager.exportCsv(context, uri, entries) }
                snackbar.showSnackbar("تم تصدير سجل المعاملات")
            } catch (error: Throwable) {
                snackbar.showSnackbar("تعذر تصدير CSV: ${error.message ?: "خطأ غير معروف"}")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                pendingRestore = withContext(Dispatchers.IO) { BackupManager.importJson(context, uri) }
            } catch (error: Throwable) {
                snackbar.showSnackbar("ملف النسخة غير صالح: ${error.message ?: "خطأ غير معروف"}")
            }
        }
    }

    LaunchedEffect(settings, holidays) {
        ReminderScheduler.scheduleNext(context)
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_tips_logo),
                                contentDescription = "شعار دفتر التيبس",
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("دفتر التيبس", fontWeight = FontWeight.Bold)
                                Text("تسجيل ومتابعة يومية", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEach { destination ->
                        val icon = when (destination) {
                            AppTab.HOME -> Icons.Filled.Home
                            AppTab.RECORDS -> Icons.Filled.ListAlt
                            AppTab.REPORTS -> Icons.Filled.BarChart
                            AppTab.SETTINGS -> Icons.Filled.Settings
                        }
                        NavigationBarItem(
                            selected = tab == destination,
                            onClick = { tab = destination },
                            icon = { Icon(icon, contentDescription = destination.title) },
                            label = { Text(destination.title) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (tab != AppTab.HOME) {
                    FloatingActionButton(onClick = {
                        editingEntry = null
                        showEntryDialog = true
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة معاملة")
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    AppTab.HOME -> HomeScreen(
                        entries = entries,
                        settings = settings,
                        holidays = holidayDates,
                        today = today,
                        onAddQuick = { amountMinor ->
                            scope.launch {
                                try {
                                    val currentDate = LocalDate.now(CAIRO_ZONE)
                                    val time = LocalTime.now(CAIRO_ZONE).withSecond(0).withNano(0).toString().take(5)
                                    dao.insertEntry(
                                        TipEntity(
                                            amountMinor = amountMinor,
                                            tipDate = currentDate.toString(),
                                            tipTime = time
                                        )
                                    )
                                    selectedDate = currentDate
                                    snackbar.showSnackbar("تم تسجيل ${formatMoney(amountMinor)} ج.م")
                                } catch (error: Throwable) {
                                    snackbar.showSnackbar("تعذر تسجيل المعاملة: ${error.message ?: "خطأ غير معروف"}")
                                }
                            }
                        },
                        onAddOther = {
                            editingEntry = null
                            showEntryDialog = true
                        },
                        onOpenRecords = { selectedDate = today; tab = AppTab.RECORDS }
                    )
                    AppTab.RECORDS -> RecordsScreen(
                        entries = entries,
                        selectedDate = selectedDate,
                        onDateChange = { selectedDate = it },
                        onEdit = { editingEntry = it; showEntryDialog = true },
                        onDelete = { showDeleteDialog = it }
                    )
                    AppTab.REPORTS -> ReportsScreen(
                        entries = entries,
                        settings = settings,
                        holidays = holidayDates,
                        selectedDate = selectedDate,
                        mode = reportMode,
                        onDateChange = { selectedDate = it },
                        onModeChange = { reportMode = it }
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        context = context,
                        settings = settings,
                        holidays = holidays,
                        onSaveSettings = { updated ->
                            scope.launch {
                                try {
                                    settingsRepository.save(updated)
                                    snackbar.showSnackbar("تم حفظ الإعدادات")
                                } catch (error: Throwable) {
                                    snackbar.showSnackbar(error.message ?: "تعذر حفظ الإعدادات")
                                }
                            }
                        },
                        onAddHoliday = { date, label ->
                            scope.launch {
                                dao.insertHoliday(HolidayEntity(holidayDate = date.toString(), label = label))
                                snackbar.showSnackbar("تمت إضافة الإجازة")
                            }
                        },
                        onUpdateHoliday = { holiday ->
                            scope.launch {
                                dao.updateHoliday(holiday)
                                snackbar.showSnackbar("تم تعديل الإجازة")
                            }
                        },
                        onDeleteHoliday = { holiday ->
                            scope.launch {
                                dao.deleteHoliday(holiday.id)
                                snackbar.showSnackbar("تم حذف الإجازة")
                            }
                        },
                        onExportJson = { exportJsonLauncher.launch("tips-book-backup.json") },
                        onExportCsv = { exportCsvLauncher.launch("tips-book-entries.csv") },
                        onImportJson = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        onReminderPermissionRequired = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onReminderToggle = { enabled ->
                            scope.launch {
                                try {
                                    settingsRepository.save(settings.copy(reminderEnabled = enabled))
                                    snackbar.showSnackbar(if (enabled) "تم تفعيل تذكير نهاية العمل" else "تم إيقاف التذكير")
                                } catch (error: Throwable) {
                                    snackbar.showSnackbar(error.message ?: "تعذر تحديث التذكير")
                                }
                            }
                        },
                        onRequestExactAlarmPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                context.startActivity(
                                    Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        onTestNotification = {
                            val delivered = ReminderReceiver.sendTestNotification(context)
                            scope.launch {
                                snackbar.showSnackbar(
                                    if (delivered) "تم إرسال إشعار تجريبي؛ افحص شريط الإشعارات"
                                    else "تعذر الإرسال: تحقق من إذن الإشعارات وقناة تذكير نهاية العمل من إعدادات الهاتف"
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    if (showEntryDialog) {
        EntryEditorDialog(
            initial = editingEntry,
            defaultDate = selectedDate,
            onDismiss = { showEntryDialog = false },
            onSave = { entry ->
                scope.launch {
                    if (entry.id == 0L) dao.insertEntry(entry) else dao.updateEntry(entry)
                    selectedDate = LocalDate.parse(entry.tipDate)
                    showEntryDialog = false
                    snackbar.showSnackbar(if (entry.id == 0L) "تمت إضافة المعاملة" else "تم تعديل المعاملة")
                }
            }
        )
    }

    pendingRestore?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("استعادة نسخة احتياطية؟") },
            text = { Text("سيتم استبدال البيانات الحالية بـ ${payload.entries.size} معاملة و${payload.holidays.size} إجازة، مع استعادة الإعدادات الموجودة في الملف.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            dao.replaceAll(payload.entries, payload.holidays)
                            settingsRepository.save(payload.settings)
                            ReminderScheduler.scheduleNext(context)
                            snackbar.showSnackbar("تم استيراد النسخة الاحتياطية")
                        } catch (error: Throwable) {
                            snackbar.showSnackbar("تعذر تطبيق النسخة الاحتياطية: ${error.message ?: "خطأ غير معروف"}")
                        } finally {
                            pendingRestore = null
                        }
                    }
                }) { Text("استبدال البيانات") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("إلغاء") } }
        )
    }

    showDeleteDialog?.let { entry ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("حذف المعاملة؟") },
            text = { Text("سيتم حذف مبلغ ${formatMoney(entry.amountMinor)} من السجل نهائيًا.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.deleteEntry(entry)
                        showDeleteDialog = null
                        snackbar.showSnackbar("تم حذف المعاملة")
                    }
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun HomeScreen(
    entries: List<TipEntity>,
    settings: AppSettings,
    holidays: Set<LocalDate>,
    today: LocalDate,
    onAddQuick: (Long) -> Unit,
    onAddOther: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val week = StatsCalculator.weekRange(today, settings.workingDays)
    val month = StatsCalculator.monthRange(today)
    val todayStats = StatsCalculator.calculate(entries, today, today, today, settings, holidays)
    val weekStats = StatsCalculator.calculate(entries, week.start, week.endInclusive, today, settings, holidays)
    val monthStats = StatsCalculator.calculate(entries, month.start, month.endInclusive, today, settings, holidays)
    val lastDays = (6L downTo 0L).map { today.minusDays(it) }
    val chartValues = lastDays.map { date -> date to entries.filter { it.tipDate == date.toString() }.sumOf { it.amountMinor } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(today.format(DATE_FORMAT), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("إجمالي تيبس اليوم", color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                Text("${formatMoney(todayStats.totalMinor)} ج.م", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(14.dp))
                Spacer(Modifier.height(6.dp))
                Text("إضافة سريعة", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20L, 50L, 100L).forEach { amount ->
                        Button(
                            onClick = { onAddQuick(amount * 100L) },
                            modifier = Modifier.weight(1f)
                        ) { Text("$amount ج.م", fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(200L, 500L).forEach { amount ->
                        Button(
                            onClick = { onAddQuick(amount * 100L) },
                            modifier = Modifier.weight(1f)
                        ) { Text("$amount ج.م", fontSize = 12.sp) }
                    }
                    OutlinedButton(onClick = onAddOther, modifier = Modifier.weight(1f)) {
                        Text("مبلغ آخر", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenRecords, modifier = Modifier.fillMaxWidth()) {
                    Text("سجل اليوم")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("الأسبوع", weekStats.totalMinor, Modifier.weight(1f))
            SummaryTile("الشهر", monthStats.totalMinor, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("متوسط يوم العمل", monthStats.averagePerWorkDayMinor, Modifier.weight(1f), subtitle = "${monthStats.eligibleWorkDays} يوم مؤهل")
            SummaryTile("متوسط يوم التيبس", monthStats.averagePerTipDayMinor, Modifier.weight(1f), subtitle = "${monthStats.activeTipDays} يوم فعلي")
        }
        Spacer(Modifier.height(20.dp))
        Text("حركة آخر 7 أيام", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                SimpleBarChart(chartValues)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("الأيام غير المسجلة تُحسب بصفر ضمن متوسط أيام العمل، وفق جدولك وتاريخ بداية التتبع.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun SummaryTile(title: String, amount: Long, modifier: Modifier = Modifier, subtitle: String? = null) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text(formatMoney(amount), fontWeight = FontWeight.Bold, fontSize = 19.sp)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SimpleBarChart(values: List<Pair<LocalDate, Long>>) {
    val maxAmount = (values.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Row(
        modifier = Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { (date, amount) ->
            Column(
                modifier = Modifier.weight(1f).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(if (amount == 0L) "0" else compactMoney(amount), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.68f)
                        .height((72f * amount.toFloat() / maxAmount.toFloat()).coerceAtLeast(if (amount > 0) 7f else 3f).dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(if (amount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.height(6.dp))
                Text(date.dayOfMonth.toString(), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun RecordsScreen(
    entries: List<TipEntity>,
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    onEdit: (TipEntity) -> Unit,
    onDelete: (TipEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val dayEntries = entries.filter { it.tipDate == selectedDate.toString() }.sortedByDescending { it.tipTime }
    val dayTotal = dayEntries.sumOf { it.amountMinor }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("سجل المعاملات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { onDateChange(selectedDate.minusDays(1)) }) { Text("السابق") }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                    pickDate(context, selectedDate, onDateChange)
                }) {
                    Text(selectedDate.format(DATE_FORMAT), fontWeight = FontWeight.Bold)
                    Text("اضغط لاختيار تاريخ", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { onDateChange(selectedDate.plusDays(1)) }) { Text("التالي") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("إجمالي اليوم", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${formatMoney(dayTotal)} ج.م", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        if (dayEntries.isEmpty()) {
            EmptyState("لا توجد معاملات مسجلة في هذا اليوم", "استخدم زر + لإضافة أول معاملة")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(dayEntries, key = { it.id }) { entry ->
                    EntryRow(entry = entry, onEdit = { onEdit(entry) }, onDelete = { onDelete(entry) })
                }
            }
        }
    }
}

@Composable
private fun EntryRow(entry: TipEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("${formatMoney(entry.amountMinor)} ج.م", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(entry.tipTime, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                if (entry.note.isNotBlank()) Text(entry.note, fontSize = 12.sp)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ReportsScreen(
    entries: List<TipEntity>,
    settings: AppSettings,
    holidays: Set<LocalDate>,
    selectedDate: LocalDate,
    mode: ReportMode,
    onDateChange: (LocalDate) -> Unit,
    onModeChange: (ReportMode) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val range = when (mode) {
        ReportMode.DAY -> selectedDate..selectedDate
        ReportMode.WEEK -> StatsCalculator.weekRange(selectedDate, settings.workingDays)
        ReportMode.MONTH -> StatsCalculator.monthRange(selectedDate)
    }
    val stats = StatsCalculator.calculate(entries, range.start, range.endInclusive, LocalDate.now(CAIRO_ZONE), settings, holidays)
    val periodLabel = when (mode) {
        ReportMode.DAY -> selectedDate.format(DATE_FORMAT)
        ReportMode.WEEK -> "${range.start.format(DATE_FORMAT)} - ${range.endInclusive.format(DATE_FORMAT)}"
        ReportMode.MONTH -> selectedDate.month.getDisplayName(java.time.format.TextStyle.FULL, Locale("ar", "EG")) + " ${selectedDate.year}"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("التقارير", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportMode.entries.forEach { option ->
                FilterChip(selected = mode == option, onClick = { onModeChange(option) }, label = { Text(option.title) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = {
                    onDateChange(when (mode) {
                        ReportMode.DAY -> selectedDate.minusDays(1)
                        ReportMode.WEEK -> selectedDate.minusWeeks(1)
                        ReportMode.MONTH -> selectedDate.minusMonths(1)
                    })
                }) { Text("السابق") }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { pickDate(context, selectedDate, onDateChange) }) {
                    Text(periodLabel, fontWeight = FontWeight.Bold)
                    Text("اختيار تاريخ مرجعي", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = {
                    onDateChange(when (mode) {
                        ReportMode.DAY -> selectedDate.plusDays(1)
                        ReportMode.WEEK -> selectedDate.plusWeeks(1)
                        ReportMode.MONTH -> selectedDate.plusMonths(1)
                    })
                }) { Text("التالي") }
            }
        }
        Spacer(Modifier.height(14.dp))
        SummaryTile("إجمالي الفترة", stats.totalMinor, Modifier.fillMaxWidth())
        Spacer(Modifier.height(9.dp))
        SummaryTile("متوسط يوم العمل", stats.averagePerWorkDayMinor, Modifier.fillMaxWidth(), "${stats.eligibleWorkDays} يوم عمل مؤهل")
        Spacer(Modifier.height(9.dp))
        SummaryTile("متوسط يوم التيبس الفعلي", stats.averagePerTipDayMinor, Modifier.fillMaxWidth(), "${stats.activeTipDays} يومًا به تيبس")
        Spacer(Modifier.height(14.dp))
        Text("ملخص الأيام", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        val dayRows = entries.groupBy { it.tipDate }
            .mapNotNull { (dateText, dayEntries) ->
                val date = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: return@mapNotNull null
                if (date.isBefore(range.start) || date.isAfter(range.endInclusive)) null
                else date to dayEntries.sumOf { it.amountMinor }
            }
            .sortedByDescending { it.first }
        if (dayRows.isEmpty()) EmptyState("لا توجد معاملات في هذه الفترة", "ستظهر النتائج هنا بعد تسجيل التيبس")
        else dayRows.forEach { (date, total) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(date.format(DATE_FORMAT))
                Text("${formatMoney(total)} ج.م", fontWeight = FontWeight.SemiBold)
            }
            Divider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}

@Composable
private fun SettingsScreen(
    context: Context,
    settings: AppSettings,
    holidays: List<HolidayEntity>,
    onSaveSettings: (AppSettings) -> Unit,
    onAddHoliday: (LocalDate, String) -> Unit,
    onUpdateHoliday: (HolidayEntity) -> Unit,
    onDeleteHoliday: (HolidayEntity) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportJson: () -> Unit,
    onReminderPermissionRequired: () -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onTestNotification: () -> Unit
) {
    var workDays by remember(settings.workingDays) { mutableStateOf(settings.workingDays) }
    var trackingStart by remember(settings.trackingStartedOn) { mutableStateOf(runCatching { LocalDate.parse(settings.trackingStartedOn) }.getOrDefault(LocalDate.now(CAIRO_ZONE))) }
    var workEnd by remember(settings.workEndTime) { mutableStateOf(settings.workEndTime) }
    var reminderEnabled by remember(settings.reminderEnabled) { mutableStateOf(settings.reminderEnabled) }
    var holidayDialog by remember { mutableStateOf(false) }
    var holidayEditing by remember { mutableStateOf<HolidayEntity?>(null) }
    var holidayDate by remember { mutableStateOf(LocalDate.now(CAIRO_ZONE)) }
    var holidayLabel by remember { mutableStateOf("") }
    val notificationsAllowed = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("إعدادات التطبيق", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Text("أيام العمل الأسبوعية", fontWeight = FontWeight.Bold)
                Text("يبدأ الأسبوع الحسابي من أول يوم محدد وفق ترتيب السبت إلى الجمعة.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SATURDAY_FIRST_ORDER.chunked(4).forEach { rowDays ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowDays.forEach { day ->
                                FilterChip(
                                    selected = day in workDays,
                                    onClick = {
                                        val updated = if (day in workDays) workDays - day else workDays + day
                                        if (updated.isNotEmpty()) workDays = updated
                                    },
                                    label = { Text(ARABIC_DAY_NAMES[day] ?: "") }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text("عدد أيام العمل: ${workDays.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Text("تاريخ بداية التتبع", fontWeight = FontWeight.Bold)
                Text("الأيام الصفرية لا تُحسب قبل هذا التاريخ.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(7.dp))
                OutlinedButton(onClick = { pickDate(context, trackingStart) { trackingStart = it } }) {
                    Icon(Icons.Filled.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text(trackingStart.format(DATE_FORMAT))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Text("تذكير نهاية يوم العمل", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("إرسال تذكير في أيام العمل فقط")
                        Text(if (notificationsAllowed) "إذن الإشعارات متاح" else "إذن الإشعارات غير متاح لهذا التطبيق", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = reminderEnabled, onCheckedChange = { enabled ->
                        if (enabled && !notificationsAllowed && Build.VERSION.SDK_INT >= 33) {
                            // Wait for Android 13+ permission before persisting/enabling the alarm.
                            onReminderPermissionRequired()
                        } else {
                            reminderEnabled = enabled
                            onReminderToggle(enabled)
                        }
                    })
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = {
                    val current = runCatching { LocalTime.parse(workEnd) }.getOrDefault(LocalTime.of(17, 0))
                    TimePickerDialog(context, { _, hour, minute -> workEnd = "%02d:%02d".format(Locale.US, hour, minute) }, current.hour, current.minute, true).show()
                }) {
                    Icon(Icons.Filled.NotificationsActive, null)
                    Spacer(Modifier.width(8.dp))
                    Text("وقت نهاية العمل: $workEnd")
                }
                Text(
                    "يُحفظ التفعيل أو الإيقاف فورًا. بعد السماح بالإشعارات سيُضبط التذكير تلقائيًا حسب أيام العمل والوقت المحدد.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "قد يؤخر Android الإشعار قليلًا عند تفعيل توفير الطاقة؛ لا يحتاج التطبيق إلى صلاحية المنبه الدقيق.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val exactAlarmAllowed = (context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager).canScheduleExactAlarms()
                    OutlinedButton(onClick = onRequestExactAlarmPermission, modifier = Modifier.fillMaxWidth()) {
                        Text(if (exactAlarmAllowed) "صلاحية مواعيد التذكير الدقيقة مفعّلة" else "السماح بمواعيد التذكير الدقيقة")
                    }
                    Text(
                        if (exactAlarmAllowed) "سيستخدم التطبيق منبّهًا دقيقًا للموعد المحدد."
                        else "فعّل السماح بالمنبهات والتذكيرات من شاشة النظام حتى يصل التذكير في موعده بدقة.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onTestNotification,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.NotificationsActive, null)
                    Spacer(Modifier.width(8.dp))
                    Text("اختبار الإشعار الآن")
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("الإجازات الاستثنائية", fontWeight = FontWeight.Bold)
                        Text("تُستثنى من متوسط أيام العمل والتذكير.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { holidayEditing = null; holidayDate = LocalDate.now(CAIRO_ZONE); holidayLabel = ""; holidayDialog = true }) { Text("إضافة") }
                }
                if (holidays.isEmpty()) {
                    Text("لا توجد إجازات مسجلة.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp))
                } else {
                    holidays.forEach { holiday ->
                        Divider(Modifier.padding(vertical = 7.dp), color = MaterialTheme.colorScheme.surfaceVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(runCatching { LocalDate.parse(holiday.holidayDate).format(DATE_FORMAT) }.getOrDefault(holiday.holidayDate), fontWeight = FontWeight.Medium)
                                if (holiday.label.isNotBlank()) Text(holiday.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                holidayEditing = holiday
                                holidayDate = runCatching { LocalDate.parse(holiday.holidayDate) }.getOrDefault(LocalDate.now(CAIRO_ZONE))
                                holidayLabel = holiday.label
                                holidayDialog = true
                            }) { Icon(Icons.Filled.Edit, "تعديل الإجازة") }
                            IconButton(onClick = { onDeleteHoliday(holiday) }) { Icon(Icons.Filled.Delete, "حذف الإجازة", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Text("النسخ الاحتياطي", fontWeight = FontWeight.Bold)
                Text("احتفظ بنسخة JSON لاستعادة معاملاتك وإعداداتك على جهاز آخر.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportJson) { Icon(Icons.Filled.FileDownload, null); Spacer(Modifier.width(5.dp)); Text("نسخة JSON") }
                    OutlinedButton(onClick = onImportJson) { Icon(Icons.Filled.FileUpload, null); Spacer(Modifier.width(5.dp)); Text("استعادة") }
                }
                OutlinedButton(onClick = onExportCsv) { Text("تصدير المعاملات CSV") }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                onSaveSettings(
                    AppSettings(
                        workingDays = workDays,
                        trackingStartedOn = trackingStart.toString(),
                        workEndTime = workEnd,
                        reminderEnabled = reminderEnabled
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("حفظ الإعدادات") }
        Spacer(Modifier.height(18.dp))
    }

    if (holidayDialog) {
        AlertDialog(
            onDismissRequest = { holidayDialog = false },
            title = { Text(if (holidayEditing == null) "إضافة إجازة" else "تعديل الإجازة") },
            text = {
                Column {
                    OutlinedButton(onClick = { pickDate(context, holidayDate) { holidayDate = it } }) {
                        Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(7.dp)); Text(holidayDate.format(DATE_FORMAT))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = holidayLabel, onValueChange = { holidayLabel = it }, label = { Text("اسم الإجازة (اختياري)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val old = holidayEditing
                    if (old == null) onAddHoliday(holidayDate, holidayLabel.trim())
                    else onUpdateHoliday(old.copy(holidayDate = holidayDate.toString(), label = holidayLabel.trim()))
                    holidayEditing = null
                    holidayDialog = false
                }) { Text(if (holidayEditing == null) "إضافة" else "حفظ التعديل") }
            },
            dismissButton = { TextButton(onClick = { holidayEditing = null; holidayDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun EntryEditorDialog(
    initial: TipEntity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (TipEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var amountText by remember(initial?.id) {
        mutableStateOf(initial?.let { BigDecimal.valueOf(it.amountMinor, 2).stripTrailingZeros().toPlainString() } ?: "")
    }
    var note by remember(initial?.id) { mutableStateOf(initial?.note ?: "") }
    var date by remember(initial?.id) { mutableStateOf(initial?.let { LocalDate.parse(it.tipDate) } ?: defaultDate) }
    var time by remember(initial?.id) { mutableStateOf(initial?.tipTime ?: LocalTime.now(CAIRO_ZONE).withSecond(0).withNano(0).toString().take(5)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة معاملة تيبس" else "تعديل المعاملة") },
        text = {
            Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("المبلغ بالجنيه") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate(context, date) { date = it } }) { Text(date.format(DATE_FORMAT)) }
                    OutlinedButton(onClick = {
                        val parsed = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.now(CAIRO_ZONE))
                        TimePickerDialog(context, { _, hour, minute -> time = "%02d:%02d".format(Locale.US, hour, minute) }, parsed.hour, parsed.minute, true).show()
                    }) { Text(time) }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة اختيارية") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedAmount = runCatching {
                    BigDecimal(amountText.trim().replace(',', '.'))
                        .setScale(2, RoundingMode.HALF_UP)
                        .movePointRight(2)
                        .longValueExact()
                }.getOrNull()
                if (parsedAmount == null || parsedAmount <= 0L) {
                    error = "أدخل مبلغًا صحيحًا أكبر من صفر (حتى قرشين عشريين)."
                } else {
                    onSave(
                        TipEntity(
                            id = initial?.id ?: 0L,
                            amountMinor = parsedAmount,
                            tipDate = date.toString(),
                            tipTime = time,
                            note = note.trim()
                        )
                    )
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.ListAlt, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

private fun pickDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day -> onPicked(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    ).show()
}

private fun formatMoney(minor: Long): String {
    val amount = BigDecimal.valueOf(minor, 2)
    return NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(amount)
}

private fun compactMoney(minor: Long): String {
    val egp = minor / 100.0
    return when {
        egp >= 1000 -> "${"%.1f".format(Locale.US, egp / 1000)}k"
        else -> egp.toLong().toString()
    }
}
