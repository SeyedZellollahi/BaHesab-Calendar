package com.example.bahesab

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

// ---------- تبدیل تقویم (بدون کتابخانه) ----------
fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 +
            (gy2 + 399) / 400 + gd + gdm[gm - 1]
    var jy = -1595 + 33 * (days / 12053); days %= 12053
    jy += 4 * (days / 1461); days %= 1461
    if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
    return if (days < 186) Triple(jy, 1 + days / 31, 1 + days % 31)
    else Triple(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
}

fun jalaliToGregorian(jy0: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
    val jy = jy0 + 1595
    var days = -355668 + 365 * jy + (jy / 33) * 8 + ((jy % 33) + 3) / 4 + jd
    days += if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186
    var gy = 400 * (days / 146097); days %= 146097
    if (days > 36524) { gy += 100 * (--days / 36524); days %= 36524; if (days >= 365) days++ }
    gy += 4 * (days / 1461); days %= 1461
    if (days > 365) { gy += (days - 1) / 365; days = (days - 1) % 365 }
    var gd = days + 1
    val leap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
    val sa = intArrayOf(0, 31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    var gm = 0
    while (gm < 13 && gd > sa[gm]) { gd -= sa[gm]; gm++ }
    return Triple(gy, gm, gd)
}

fun isJalaliLeap(jy: Int) = (jy % 33) in listOf(1, 5, 9, 13, 17, 22, 26, 30)
fun jalaliMonthLength(jy: Int, jm: Int) =
    when { jm <= 6 -> 31; jm <= 11 -> 30; isJalaliLeap(jy) -> 30; else -> 29 }

fun weekdayIndex(jy: Int, jm: Int, jd: Int): Int {
    val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
    return (LocalDate.of(gy, gm, gd).dayOfWeek.value + 1) % 7
}

val MONTHS = listOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور",
                    "مهر","آبان","آذر","دی","بهمن","اسفند")
val WEEK_SHORT = listOf("ش","ی","د","س","چ","پ","ج")
val WEEK_LONG  = listOf("شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه")

// ---------- مدل و ذخیره‌سازی ----------
data class Event(val id: String, val jy: Int, val jm: Int, val jd: Int, val title: String)

class EventStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("bahesab", Context.MODE_PRIVATE)
    fun load(): List<Event> = (prefs.getString("events", "") ?: "")
        .split("\n").filter { it.isNotBlank() }.mapNotNull {
            val p = it.split("|"); if (p.size < 5) null
            else runCatching { Event(p[0], p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4]) }.getOrNull()
        }
    fun save(list: List<Event>) =
        prefs.edit().putString("events",
            list.joinToString("\n") { "${it.id}|${it.jy}|${it.jm}|${it.jd}|${it.title}" }).apply()
}

// ---------- Activity و تم ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BahesabTheme { BahesabApp() }
            }
        }
    }
}

@Composable
fun BahesabTheme(content: @Composable () -> Unit) {
    val vazir = FontFamily(
        Font(R.font.vazirmatn_regular, FontWeight.Normal),
        Font(R.font.vazirmatn_bold, FontWeight.Bold)
    )
    val typography = Typography(
        bodyLarge   = TextStyle(fontFamily = vazir, fontSize = 16.sp),
        bodyMedium  = TextStyle(fontFamily = vazir, fontSize = 14.sp),
        bodySmall   = TextStyle(fontFamily = vazir, fontSize = 12.sp),
        titleLarge  = TextStyle(fontFamily = vazir, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = vazir, fontWeight = FontWeight.Bold, fontSize = 16.sp),
        labelSmall  = TextStyle(fontFamily = vazir, fontSize = 12.sp)
    )
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF00796B),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFB2DFDB),
            secondary = Color(0xFF3949AB),
            tertiary = Color(0xFFFFB300),
            surface = Color(0xFFFAFAFA)
        ),
        typography = typography,
        content = content
    )
}

// ---------- UI اصلی ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BahesabApp() {
    val ctx = LocalContext.current
    val store = remember { EventStore(ctx) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var events by remember { mutableStateOf(store.load()) }
    val today = remember {
        val n = LocalDate.now()
        gregorianToJalali(n.year, n.monthValue, n.dayOfMonth)
    }
    var year  by remember { mutableIntStateOf(today.first) }
    var month by remember { mutableIntStateOf(today.second) }
    var selectedDay by remember { mutableIntStateOf(today.third) }
    var showAdd by remember { mutableStateOf(false) }

    fun persist(new: List<Event>) { events = new; store.save(new) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = Color.White,
                icon = { Text("+", style = MaterialTheme.typography.titleLarge) },
                text = { Text("رویداد جدید") }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item { HeaderCard(today) }
            item { MonthNavigator(
                year, month,
                onPrev = {
                    if (month == 1) { year--; month = 12 } else month--
                    selectedDay = 1
                },
                onNext = {
                    if (month == 12) { year++; month = 1 } else month++
                    selectedDay = 1
                }
            ) }
            item { CalendarGrid(year, month, selectedDay, today, events) { selectedDay = it } }
            item { Divider(Modifier.padding(horizontal = 16.dp)) }
            item { DayEvents(year, month, selectedDay, events,
                onDelete = { ev ->
                    persist(events.filterNot { it.id == ev.id })
                    scope.launch { snackbar.showSnackbar("رویداد حذف شد") }
                }) }
        }
    }

    if (showAdd) AddEventDialog(
        onDismiss = { showAdd = false },
        onAdd = { title ->
            persist(events + Event(UUID.randomUUID().toString(), year, month, selectedDay, title))
            showAdd = false
            scope.launch { snackbar.showSnackbar("رویداد اضافه شد") }
        }
    )
}

@Composable
fun HeaderCard(today: Triple<Int, Int, Int>) {
    Box(
        Modifier.fillMaxWidth().height(170.dp).background(
            Brush.linearGradient(listOf(Color(0xFF00796B), Color(0xFF3949AB)))
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("تقویم باحساب", color = Color.White,
                 style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Text("امروز", color = Color.White.copy(alpha = 0.85f),
                 style = MaterialTheme.typography.bodyMedium)
            val w = weekdayIndex(today.first, today.second, today.third)
            Text(
                "${WEEK_LONG[w]}، ${today.third} ${MONTHS[today.second - 1]} ${today.first}",
                color = Color.White, style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
fun MonthNavigator(year: Int, month: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onPrev) { Text("‹", fontSize = 28.sp) }
        Spacer(Modifier.weight(1f))
        Text("${MONTHS[month - 1]} $year", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onNext) { Text("›", fontSize = 28.sp) }
    }
}

@Composable
fun CalendarGrid(
    year: Int, month: Int, selected: Int,
    today: Triple<Int, Int, Int>, events: List<Event>,
    onSelect: (Int) -> Unit
) {
    val offset = weekdayIndex(year, month, 1)
    val len = jalaliMonthLength(year, month)
    val cells = buildList<Int?> {
        repeat(offset) { add(null) }
        for (d in 1..len) add(d)
        while (size % 7 != 0) add(null)
    }

    Column(Modifier.padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            WEEK_SHORT.forEach {
                Text(it, style = MaterialTheme.typography.labelSmall,
                     color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(8.dp))
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                week.forEach { day ->
                    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val isToday = today.first == year && today.second == month && today.third == day
                            val isSel = selected == day
                            val hasEv = events.any { it.jy == year && it.jm == month && it.jd == day }
                            val bg = when {
                                isSel -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                else -> Color.Transparent
                            }
                            val fg = when {
                                isSel -> Color.White
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(bg)
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$day", color = fg, style = MaterialTheme.typography.bodyMedium)
                                    if (hasEv) Box(
                                        Modifier.size(5.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun DayEvents(
    year: Int, month: Int, day: Int,
    events: List<Event>, onDelete: (Event) -> Unit
) {
    val list = events.filter { it.jy == year && it.jm == month && it.jd == day }
    Column(Modifier.padding(16.dp)) {
        Text("${day} ${MONTHS[month - 1]}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) {
            Text("رویدادی برای این روز ثبت نشده.",
                 color = MaterialTheme.colorScheme.onSurfaceVariant,
                 style = MaterialTheme.typography.bodyMedium)
        } else list.forEach { ev ->
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary))
                    Spacer(Modifier.width(12.dp))
                    Text(ev.title, modifier = Modifier.weight(1f),
                         style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { onDelete(ev) }) {
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun AddEventDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رویداد جدید") },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                label = { Text("عنوان رویداد") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(),
                onClick = { onAdd(text.trim()) }) { Text("افزودن") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
