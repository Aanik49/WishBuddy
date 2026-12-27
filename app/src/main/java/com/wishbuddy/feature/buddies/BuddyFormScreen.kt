package com.wishbuddy.feature.buddies

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.data.buddy.Buddy
import com.wishbuddy.data.buddy.wishTypeName
import com.wishbuddy.data.local.BuddyEntity
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val CUSTOM = -1L

@Composable
fun BuddyFormScreen(id: Long, onClose: () -> Unit, viewModel: BuddyViewModel = hiltViewModel()) {
    val buddies by viewModel.buddies.collectAsStateWithLifecycle()
    val existing = buddies?.find { it.entity.id == id }
    if (buddies == null) return
    Form(existing, onClose, viewModel)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Form(existing: Buddy?, onClose: () -> Unit, viewModel: BuddyViewModel) {
    val old = existing?.entity
    val types by viewModel.wishTypes.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var photo by rememberSaveable { mutableStateOf(old?.photoPath) }
    var typeId by rememberSaveable { mutableStateOf(old?.wishTypeId) }
    var custom by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(old?.date) }
    var recurring by rememberSaveable { mutableStateOf(old?.isRecurring ?: true) }
    var notes by rememberSaveable { mutableStateOf(old?.notes.orEmpty()) }
    var remind by rememberSaveable { mutableStateOf(old?.reminderEnabled ?: false) }
    var daysBefore by rememberSaveable { mutableStateOf(old?.reminderDaysBefore ?: 1) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val failed = {
        saving = false
        Toast.makeText(context, R.string.action_failed, Toast.LENGTH_LONG).show()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importPhoto(uri, { photo = it }, failed)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        remind = granted
        if (!granted) Toast.makeText(context, R.string.notify_denied, Toast.LENGTH_LONG).show()
    }
    val selected = typeId ?: types.firstOrNull()?.id
    val valid = name.isNotBlank() && date != null && selected != null && (selected != CUSTOM || custom.isNotBlank())

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = colors.onBackground) }
            Text(stringResource(if (old == null) R.string.add_buddy else R.string.edit_buddy), fontSize = 22.sp, color = colors.onBackground, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val choosePhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            Box(
                Modifier.align(Alignment.CenterHorizontally).size(100.dp).clip(CircleShape).background(colors.surface).clickable(onClick = choosePhoto),
                contentAlignment = Alignment.Center,
            ) {
                photo?.let { AsyncImage(File(it), stringResource(R.string.change_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    ?: Text(stringResource(R.string.add_photo), color = colors.primary, fontSize = 13.sp)
            }
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.buddy_name)) }, singleLine = true)
            Text(stringResource(R.string.wish_type), color = colors.onBackground, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { type ->
                    FilterChip(selected == type.id, { typeId = type.id }, { Text(context.wishTypeName(type.builtInKey, type.name)) })
                }
                FilterChip(selected == CUSTOM, { typeId = CUSTOM }, { Text(stringResource(R.string.custom_size)) })
            }
            if (selected == CUSTOM) {
                OutlinedTextField(custom, { custom = it.take(30) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.custom_type)) }, singleLine = true)
            }
            OutlinedButton({ picking = true }, Modifier.fillMaxWidth()) {
                Text(date?.let { LocalDate.parse(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) } ?: stringResource(R.string.pick_date))
            }
            SwitchRow(R.string.every_year, recurring) { recurring = it }
            SwitchRow(R.string.remind_me, remind) { on ->
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    remind = on
                }
            }
            if (remind) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to R.string.on_the_day, 1 to R.string.day_1, 3 to R.string.day_3, 7 to R.string.day_7).forEach { (days, label) ->
                        FilterChip(daysBefore == days, { daysBefore = days }, { Text(stringResource(label)) })
                    }
                }
            }
            OutlinedTextField(notes, { notes = it.take(300) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) }, maxLines = 4)
            Button(
                {
                    saving = true
                    val buddy = BuddyEntity(
                        old?.id ?: 0, name.trim(), photo, selected!!, date!!, recurring, notes.trim(), remind, daysBefore,
                    )
                    viewModel.save(buddy, custom.trim().takeIf { selected == CUSTOM }, onClose, failed)
                },
                Modifier.fillMaxWidth(), enabled = valid && !saving,
            ) { Text(stringResource(R.string.save_buddy)) }
            if (old != null) TextButton({ deleting = true }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.delete)) }
        }
    }

    if (picking) {
        // The picker works in UTC midnights; converting through UTC keeps the chosen day.
        val state = rememberDatePickerState(date?.let { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() })
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (deleting && old != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_buddy_title, old.name)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = {
                TextButton({
                    deleting = false
                    viewModel.delete(old, onClose, failed)
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
        Switch(checked, onChange)
    }
}
