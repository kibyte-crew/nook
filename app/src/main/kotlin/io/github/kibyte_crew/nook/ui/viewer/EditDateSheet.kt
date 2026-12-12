package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Picks a day, then a time, starting from [current]. Days still to come can't be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDateSheet(current: Long, onSave: (Long) -> Unit, onDismiss: () -> Unit) {
    val start = remember(current) { LocalDateTime.ofInstant(Instant.ofEpochMilli(current), ZoneId.systemDefault()) }
    // The date picker counts days in UTC.
    val date = rememberDatePickerState(
        initialSelectedDateMillis = start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = remember {
            object : SelectableDates {
                private val tomorrow =
                    LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < tomorrow

                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            }
        }
    )
    val time = rememberTimePickerState(start.hour, start.minute)
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    BottomSheet(onDismiss, stringResource(R.string.info_edit_date)) { close ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (pickingTime) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), Alignment.Center) { TimeInput(time) }
            } else {
                DatePicker(date, title = null, showModeToggle = false)
            }
        }
        SheetActions(
            confirmLabel = stringResource(if (pickingTime) R.string.action_save else R.string.action_next),
            onConfirm = {
                val day = date.selectedDateMillis
                if (day != null && pickingTime) {
                    val picked = LocalDateTime.of(
                        Instant.ofEpochMilli(day).atZone(ZoneOffset.UTC).toLocalDate(),
                        LocalTime.of(time.hour, time.minute)
                    ).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    close { onSave(picked) }
                } else if (day != null) {
                    pickingTime = true
                }
            },
            onCancel = { close(onDismiss) }
        )
    }
}
