package com.example.vetcare.utils

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButtonDefaults.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockTimeRangeField(
    label: String,
    value: String,
    onTimeRangeSelected: (String) -> Unit
) {
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var startFormatted by remember { mutableStateOf("") }

    val startState = rememberTimePickerState(initialHour = 9, initialMinute = 0, is24Hour = false)
    val endState = rememberTimePickerState(initialHour = 20, initialMinute = 0, is24Hour = false)

    fun formatTime(hour: Int, minute: Int): String {
        val amPm = if (hour >= 12) "PM" else "AM"
        val h = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "%02d:%02d %s".format(h, minute, amPm)
    }

//    OutlinedTextField(
//        modifier = Modifier
//            .fillMaxWidth()
//            .clickable { showStartPicker = true },
//        value = value,
//        onValueChange = {},
//        readOnly = true,
//        label = { Text(label, fontSize = 12.sp) },
//        placeholder = { Text("Tap clock to select timings", fontSize = 12.sp) },
//        trailingIcon = {
//            IconButton(onClick = { showStartPicker = true }) {
//                Icon(Icons.Default.AccessTime, contentDescription = "Select Time", tint = Color(0xFF0F766E))
//            }
//        },
//        shape = RoundedCornerShape(12.dp),
//
//    )

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 12.sp) },
            placeholder = { Text("Tap to select timings", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = "Select Time",
                    tint = Color(0xFF0F766E)
                )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Transparent overlay catches taps anywhere on the field without opening the keyboard
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showStartPicker = true }
        )
    }

    if (showStartPicker) {
        AlertDialog(
            onDismissRequest = { showStartPicker = false },
            title = { Text("Select Opening Time", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = startState) },
            confirmButton = {
                TextButton(onClick = {
                    startFormatted = formatTime(startState.hour, startState.minute)
                    showStartPicker = false
                    showEndPicker = true
                }) { Text("Next: Closing Time") }
            }
        )
    }

    if (showEndPicker) {
        AlertDialog(
            onDismissRequest = { showEndPicker = false },
            title = { Text("Select Closing Time", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = endState) },
            confirmButton = {
                TextButton(onClick = {
                    val endFormatted = formatTime(endState.hour, endState.minute)
                    onTimeRangeSelected("$startFormatted - $endFormatted")
                    showEndPicker = false
                }) { Text("Done") }
            }
        )
    }
}