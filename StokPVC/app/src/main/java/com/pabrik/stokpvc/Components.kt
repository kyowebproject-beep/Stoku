package com.pabrik.stokpvc

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

fun formatTime(time: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(time))

@Composable
fun Dropdown(label: String, selected: String, options: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("$label: $selected", Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (text, pick) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { pick(); open = false })
            }
        }
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, number: Boolean = false, error: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> onChange(if (number) new.filter { it.isDigit() }.take(6) else new) },
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun DateTimeField(label: String, time: Long, dark: Boolean, onChange: (Long) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = time }
            val theme = if (dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
            else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
            DatePickerDialog(context, theme, { _, y, m, d ->
                c.set(y, m, d)
                TimePickerDialog(context, theme, { _, h, min ->
                    c.set(Calendar.HOUR_OF_DAY, h)
                    c.set(Calendar.MINUTE, min)
                    onChange(c.timeInMillis)
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }
    ) {
        Icon(Icons.Filled.Event, null)
        Spacer(Modifier.width(8.dp))
        Text("$label: ${formatTime(time)}")
    }
}

@Composable
fun SaveButton(saving: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !saving, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Text(if (saving) "Menyimpan..." else "SIMPAN")
    }
}

@Composable
fun InfoCard(title: String, subtitle: String, trailing: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(8.dp))
            Text(trailing, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
