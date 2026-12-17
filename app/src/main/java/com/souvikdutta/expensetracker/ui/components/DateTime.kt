package com.souvikdutta.expensetracker.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INDIA = Locale.Builder().setLanguage("en").setRegion("IN").build()
private val dateFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", INDIA)
private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM", INDIA)
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", INDIA)

fun Instant.formatDate(zone: ZoneId): String = dateFormat.format(atZone(zone))
fun Instant.formatTime(zone: ZoneId): String = timeFormat.format(atZone(zone)).uppercase(INDIA)
fun LocalDate.formatShort(): String = shortDateFormat.format(this)
fun LocalDate.formatLong(): String = dateFormat.format(this)

/** Material date picker that keeps the existing time of day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogFor(current: Instant, zone: ZoneId, onPick: (Instant) -> Unit, onDismiss: () -> Unit) {
    val local = current.atZone(zone)
    // The picker works in UTC midnight millis.
    val state = rememberDatePickerState(initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) {
                    val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    onPick(date.atTime(local.toLocalTime()).atZone(zone).toInstant())
                } else onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}

/** Material time picker that keeps the existing date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogFor(current: Instant, zone: ZoneId, onPick: (Instant) -> Unit, onDismiss: () -> Unit) {
    val local = current.atZone(zone)
    val state = rememberTimePickerState(initialHour = local.hour, initialMinute = local.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = {
                onPick(local.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)).atZone(zone).toInstant())
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
