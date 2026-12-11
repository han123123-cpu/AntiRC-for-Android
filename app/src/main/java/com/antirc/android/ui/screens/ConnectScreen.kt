package com.antirc.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antirc.android.R
import com.antirc.android.model.AppSettings
import com.antirc.android.model.ConnectionRecord
import com.antirc.android.model.ThemeMode
import com.antirc.android.utils.UrlHelper

@Composable
fun ConnectScreen(
    connections: List<ConnectionRecord>,
    settings: AppSettings,
    clipboardUrl: String?,
    onConnectUrl: (String) -> Unit,
    onConnectRecord: (ConnectionRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onRenameRecord: (String, String) -> Unit,
    onOpenScanner: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var inputUrl by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }
    var renamingRecord by remember { mutableStateOf<ConnectionRecord?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val invalidUrlMsg = stringResource(R.string.url_invalid)

    fun submitInput() {
        if (UrlHelper.isValidUrl(inputUrl)) {
            urlError = null
            onConnectUrl(UrlHelper.sanitizeUrl(inputUrl))
        } else {
            urlError = invalidUrlMsg
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(colors.primary, colors.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.app_name), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                        Text(stringResource(R.string.app_subtitle), fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings), tint = colors.onSurfaceVariant)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!clipboardUrl.isNullOrBlank()) {
                item {
                    Surface(
                        color = colors.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onConnectUrl(clipboardUrl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ContentPasteGo, contentDescription = null, tint = colors.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.clipboard_detected), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                                Text(clipboardUrl, fontSize = 12.sp, color = colors.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.outline, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(stringResource(R.string.quick_connect), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)

                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = {
                            inputUrl = it
                            urlError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.url_placeholder), fontSize = 13.sp) },
                        singleLine = true,
                        isError = urlError != null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submitInput() }),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (urlError != null) {
                        Text(urlError!!, color = colors.error, fontSize = 12.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenScanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.scan_qr), fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { submitInput() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.manual_connect))
                        }
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.history_devices, connections.size),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (connections.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.history_empty), color = colors.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            } else {
                items(connections, key = { it.id }) { record ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceVariant)
                            .border(1.dp, colors.outline, RoundedCornerShape(14.dp))
                            .clickable { onConnectRecord(record) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Computer, contentDescription = null, tint = colors.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Text(record.url, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { renamingRecord = record }) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.rename), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteRecord(record.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.delete), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (renamingRecord != null) {
        var newName by remember(renamingRecord) { mutableStateOf(renamingRecord!!.name) }
        AlertDialog(
            onDismissRequest = { renamingRecord = null },
            title = { Text(stringResource(R.string.rename_device)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.device_name)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameRecord(renamingRecord!!.id, newName)
                    renamingRecord = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { renamingRecord = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text(stringResource(R.string.settings_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.theme_mode_label), fontWeight = FontWeight.Medium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val options = listOf(
                                ThemeMode.SYSTEM to R.string.theme_system,
                                ThemeMode.LIGHT to R.string.theme_light,
                                ThemeMode.DARK to R.string.theme_dark
                            )
                            options.forEachIndexed { idx, (mode, labelRes) ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                                ) {
                                    Text(stringResource(labelRes), fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.keep_screen_on), fontWeight = FontWeight.Medium)
                            Text(stringResource(R.string.keep_screen_on_desc), fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.keepScreenOn,
                            onCheckedChange = { onUpdateSettings(settings.copy(keepScreenOn = it)) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.desktop_ua), fontWeight = FontWeight.Medium)
                            Text(stringResource(R.string.desktop_ua_desc), fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.desktopUserAgent,
                            onCheckedChange = { onUpdateSettings(settings.copy(desktopUserAgent = it)) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }
}
