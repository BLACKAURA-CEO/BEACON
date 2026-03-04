package com.beacon.app.ui.calorie

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.beacon.app.data.CalorieRepository
import com.beacon.app.data.DailyStats
import kotlinx.datetime.*
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun CalorieHistoryDialog(
    repository: CalorieRepository,
    onDismiss: () -> Unit
) {
    var selectedDate by remember { mutableStateOf(repository.getCurrentDate()) }
    // Observe stats in real-time
    val statsState = repository.observeDailyStats(selectedDate).collectAsState(null)
    val stats = statsState.value
    
    val strings = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF0F172A).copy(0.95f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, Color.White.copy(0.1f)),
            modifier = Modifier.fillMaxWidth().height(520.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.aiCalorieScan.uppercase(), color = Color.White.copy(0.4f), fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 2.sp)
                        Text(strings.insights, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.background(Color.White.copy(0.05f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                
                // Date Picker Console
                Surface(
                    color = Color.White.copy(0.05f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedDate = addDays(selectedDate, -1) }) {
                            Icon(Icons.Default.ChevronLeft, "Previous", tint = Color.White)
                        }
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val displayDate = try {
                                val d = LocalDate.parse(selectedDate)
                                "${d.dayOfMonth} ${d.month.name.take(3)}, ${d.year}"
                            } catch(e: Exception) { selectedDate }
                            
                            Text(
                                displayDate,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                            if (selectedDate == repository.getCurrentDate()) {
                                Text(strings.today.uppercase(), color = Color(0xFF229ED9), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }

                        IconButton(onClick = { selectedDate = addDays(selectedDate, 1) }) {
                            Icon(Icons.Default.ChevronRight, "Next", tint = Color.White)
                        }
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                
                // Stats HUD
                if (stats != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        QuickStat(strings.in_, "${stats.caloriesIn}", Color(0xFF4ADE80))
                        QuickStat(strings.out_, "${stats.caloriesOut}", Color(0xFFF472B6))
                        QuickStat("NET", "${stats.netCalories}", Color(0xFFFACC15))
                    }
                    
                    Spacer(Modifier.height(32.dp))
                    Text(strings.loggedEntries, color = Color.White.copy(0.3f), fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(12.dp))
                    
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(stats.entries) { entry ->
                            Surface(
                                color = Color.White.copy(0.03f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(8.dp).background(if (entry.consumed) Color(0xFF4ADE80) else Color(0xFFF472B6), CircleShape))
                                    Spacer(Modifier.width(12.dp))
                                    Text(entry.foodName, color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), fontSize = 14.sp)
                                    Text("${entry.calories} kcal", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                }
                            }
                        }
                        
                        if (stats.entries.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
                                    Text("No entries for this scan period.", color = Color.White.copy(0.2f), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.HourglassEmpty, null, tint = Color.White.copy(0.1f), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(16.dp))
                            Text("No data available for this date.", color = Color.White.copy(0.3f), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text(label, color = color, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.sp)
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, style = MaterialTheme.typography.caption)
    }
}

// Helper date functions
fun getCurrentDate(): String {
    val now = Clock.System.now()
    val localDateTime = now.toLocalDateTime(TimeZone.currentSystemDefault())
    return formatIsoDate(localDateTime.date)
}

fun addDays(dateStr: String, days: Int): String {
    try {
        val date = LocalDate.parse(dateStr)
        val newDate = date.plus(DatePeriod(days = days))
        return formatIsoDate(newDate)
    } catch (e: Exception) {
        return dateStr
    }
}

fun formatIsoDate(date: LocalDate): String {
    return "${date.year}-${date.monthNumber.toString().padStart(2, '0')}-${date.dayOfMonth.toString().padStart(2, '0')}"
}
