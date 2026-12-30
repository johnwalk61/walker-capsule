package com.walker.walkercapsule

import android.Manifest
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.ui.theme.IslandTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Chooser for what the Clear widget's call-log half clears on
 * double-tap. This screen only records the choice (shared prefs
 * "clear_widget"/"calllog_choice"); the widget performs the deletion.
 * Opened from the widget (no choice saved yet), Settings →
 * Permissions, and the app-icon shortcut.
 */
class ClearCallLogActivity : ComponentActivity() {
    private val refreshState = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IslandTheme {
                ClearCallLogScreen(refreshState.value)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshState.value++
    }
}

@Composable
private fun ClearCallLogScreen(refresh: Int) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("clear_widget", Context.MODE_PRIVATE)
    }
    var choices by remember {
        mutableStateOf(
            prefs.getStringSet("calllog_choices", null)?.toSet()
                ?: prefs.getString("calllog_choice", null)?.let { setOf(it) }
                ?: emptySet()
        )
    }
    var loading by remember { mutableStateOf(true) }
    var canRead by remember { mutableStateOf(false) }
    var canWrite by remember { mutableStateOf(false) }
    var canGroups by remember { mutableStateOf(false) }
    var allCount by remember { mutableStateOf(0) }
    var unnamedCount by remember { mutableStateOf(0) }
    var groups by remember { mutableStateOf<List<GroupEntry>>(emptyList()) }
    val savedText = stringResource(R.string.clear_call_log_saved)

    LaunchedEffect(refresh) {
        loading = true
        val read = hasPerm(context, Manifest.permission.READ_CALL_LOG)
        val write = hasPerm(context, Manifest.permission.WRITE_CALL_LOG)
        val contacts = hasPerm(context, Manifest.permission.READ_CONTACTS)
        val data = withContext(Dispatchers.IO) {
            Triple(
                if (read) queryCallIds(context, "1").size else 0,
                if (read) queryCallIds(context, unnamedSelection()).size else 0,
                if (read && contacts) loadGroups(context) else emptyList(),
            )
        }
        allCount = data.first
        unnamedCount = data.second
        groups = data.third
        canRead = read
        canWrite = write
        canGroups = contacts
        loading = false
    }

    fun toggle(key: String) {
        val next = when {
            key == CHOICE_ALL && key !in choices -> setOf(CHOICE_ALL)
            key in choices -> choices - key
            else -> (choices - CHOICE_ALL) + key
        }
        prefs.edit().putStringSet("calllog_choices", next).apply()
        choices = next
        Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.clear_call_log_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.clear_call_log_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            } else {
                if (!canRead || !canWrite) {
                    Text(stringResource(R.string.clear_call_log_perm_needed))
                    Button(onClick = {
                        (context as? Activity)?.requestPermissions(
                            arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG), 7
                        )
                    }) { Text(stringResource(R.string.clear_call_log_grant)) }
                }
                ChoiceCard(
                    title = stringResource(R.string.clear_call_log_all),
                    count = allCount,
                    selected = CHOICE_ALL in choices,
                    onClick = { toggle(CHOICE_ALL) },
                )
                ChoiceCard(
                    title = stringResource(R.string.clear_call_log_noname),
                    count = unnamedCount,
                    selected = CHOICE_NONAME in choices,
                    onClick = { toggle(CHOICE_NONAME) },
                )
                Spacer(Modifier.padding(top = 4.dp))
                Text(stringResource(R.string.clear_call_log_by_group), style = MaterialTheme.typography.titleMedium)
                if (!canGroups) {
                    Text(
                        stringResource(R.string.clear_call_log_contacts_needed),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = {
                        (context as? Activity)?.requestPermissions(
                            arrayOf(Manifest.permission.READ_CONTACTS), 8
                        )
                    }) { Text(stringResource(R.string.clear_call_log_grant_contacts)) }
                } else if (groups.isEmpty()) {
                    Text(
                        stringResource(R.string.clear_call_log_no_groups),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    groups.forEach { group ->
                        val key = "$CHOICE_GROUP_PREFIX${group.id}"
                        ChoiceCard(
                            title = group.title,
                            count = group.ids.size,
                            selected = key in choices,
                            onClick = { toggle(key) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(title: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (count > 0) pluralStringResource(R.plurals.clear_call_log_entries, count, count)
                    else stringResource(R.string.clear_call_log_no_entries),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (selected) {
                    Text(
                        stringResource(R.string.clear_call_log_widget_default),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (selected) {
                Icon(painterResource(R.drawable.rounded_check_24), contentDescription = null)
            }
        }
    }
}
