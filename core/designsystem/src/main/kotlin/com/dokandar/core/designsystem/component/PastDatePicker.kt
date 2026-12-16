package com.dokandar.core.designsystem.component

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dokandar.core.designsystem.R
import com.dokandar.core.designsystem.theme.Dk
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** R-D1: a date picker whose days after [today] cannot be chosen (S05 opening date, S07 entry date, S10 day, S11 entry date). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DkPastDatePickerDialog(today: LocalDate, selected: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val todayMillis = today.utcMillis()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = selected.utcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis

            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPick(it.utcDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.dk_date_ok), color = Dk.colors.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dk_date_cancel), color = Dk.colors.primary)
            }
        },
    ) { DatePicker(pickerState) }
}

private fun LocalDate.utcMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

private fun Long.utcDate(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date
