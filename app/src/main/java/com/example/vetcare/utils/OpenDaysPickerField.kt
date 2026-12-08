package com.example.vetcare.utils

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OpenDaysPickerField(
    label: String,
    value: String,
    onDaysSelected: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    val allDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val weekdays = setOf("Mon", "Tue", "Wed", "Thu", "Fri")

    // Default selection: Mon–Fri
    val selectedDays = remember { mutableStateListOf("Mon", "Tue", "Wed", "Thu", "Fri") }

    fun formatOpenDaysSummary(days: Set<String>): String {
        return when {
            days.size == 7 -> "Open All 7 Days (Every Week)"
            days == weekdays -> "Mon - Fri (Sat & Sun Closed)"
            days.isEmpty() -> ""
            else -> {
                val ordered = allDays.filter { it in days }
                val closed = allDays.filter { it !in days }
                "${ordered.joinToString(", ")} (${closed.joinToString(" & ")} Closed)"
            }
        }
    }

//    OutlinedTextField(
//        value = value,
//        onValueChange = {},
//        readOnly = true,
//        label = { Text(label, fontSize = 12.sp) },
//        placeholder = { Text("Tap to select open days (Sun - Sat)", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
//        trailingIcon = {
//            IconButton(onClick = { showDialog = true }) {
//                Icon(
//                    imageVector = Icons.Default.CalendarMonth,
//                    contentDescription = "Select Open Days",
//                    tint = Color(0xFF0F766E)
//                )
//            }
//        },
//        shape = RoundedCornerShape(12.dp),
//        modifier = Modifier
//            .fillMaxWidth()
//            .clickable { showDialog = true }
//    )

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 12.sp) },
            placeholder = {
                Text(
                    "Tap to select open days (Sun - Sat)",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Select Open Days",
                    tint = Color(0xFF0F766E)
                )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true }
        )

        // Transparent overlay catches taps anywhere on the field without opening the keyboard
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showDialog = true }
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text(
                    text = "Select Open Days",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Quick Preset Buttons: 5 Days vs All 7 Days
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isFiveDays = selectedDays.toSet() == weekdays
                        val isSevenDays = selectedDays.size == 7

                        Surface(
                            onClick = {
                                selectedDays.clear()
                                selectedDays.addAll(weekdays)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isFiveDays) Color(0xFF1E3A5F) else Color(0xFFF1F5F9),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "5 Days (Mon–Fri)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFiveDays) Color.White else Color(0xFF334155),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                            )
                        }

                        Surface(
                            onClick = {
                                selectedDays.clear()
                                selectedDays.addAll(allDays)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSevenDays) Color(0xFF0F766E) else Color(0xFFF1F5F9),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "All 7 Days",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSevenDays) Color.White else Color(0xFF334155),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                            )
                        }
                    }

                    // 7 Day Pills (Sunday to Saturday)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        allDays.forEach { day ->
                            val isSelected = day in selectedDays
                            Surface(
                                onClick = {
                                    if (isSelected) selectedDays.remove(day) else selectedDays.add(
                                        day
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFF0F766E) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF0F766E) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    Text(
                                        text = day.take(3),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else Color(0xFF475569)
                                    )
                                }
                            }
                        }
                    }

                    // Live Preview Text
                    Surface(
                        color = Color(0xFFE0F2F1),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formatOpenDaysSummary(selectedDays.toSet())
                                .ifEmpty { "Select at least 1 day" },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedDays.isNotEmpty(),
                    onClick = {
                        onDaysSelected(formatOpenDaysSummary(selectedDays.toSet()))
                        showDialog = false
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold, color = Color(0xFF0F766E))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            }
        )
    }
}