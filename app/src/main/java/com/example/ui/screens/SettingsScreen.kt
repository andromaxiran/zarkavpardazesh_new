package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GoogleSignInButton
import com.example.core.isGooglePlayServicesAvailable

@Composable
fun SettingsScreen(
    isGuestMode: Boolean,
    userEmail: String?,
    userName: String?,
    backendUrl: String,
    backendToken: String,
    cadastreUrl: String,
    gsiUrl: String,
    isDarkMode: Boolean,
    onSaveBackendConfig: (url: String, token: String) -> Unit,
    onSaveGeoPortalConfig: (cadastreUrl: String, gsiUrl: String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onExitGuestMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasGms = remember(context) { isGooglePlayServicesAvailable(context) }
    var urlInput by remember { mutableStateOf(backendUrl) }
    var tokenInput by remember { mutableStateOf(backendToken) }
    var cadastreInput by remember { mutableStateOf(cadastreUrl) }
    var gsiInput by remember { mutableStateOf(gsiUrl) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(backendUrl, backendToken) {
        urlInput = backendUrl
        tokenInput = backendToken
    }

    LaunchedEffect(cadastreUrl, gsiUrl) {
        cadastreInput = cadastreUrl
        gsiInput = gsiUrl
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // User Profile / Guest Mode Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(46.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuestMode) {
                                "حالت مهمان (ذخیره روی دستگاه)"
                            } else {
                                userName?.takeIf { it.isNotBlank() } ?: "کاربر زرکاو"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (isGuestMode) {
                                "گزارش‌ها در حافظه داخلی دستگاه ذخیره می‌شوند"
                            } else {
                                userEmail ?: "حساب گوگل متصل"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (isGuestMode) {
                    if (hasGms) {
                        if (authError != null) {
                            Text(
                                text = authError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        GoogleSignInButton(
                            onAuthSuccess = { authError = null },
                            onAuthError = { authError = it },
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "سرویس‌های گوگل روی این دستگاه نصب/فعال نیست؛ تمام تحلیل‌ها، نقشه ماهواره‌ای و خروجی PDF در حالت مهمان به‌صورت کامل کار می‌کنند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onExitGuestMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("exit_guest_button"),
                    ) {
                        Text("بازگشت به صفحه ورود", maxLines = 1, softWrap = false)
                    }
                } else {
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out), maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Cadastre & GSI Geo-Portal Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "اتصال کاداستر و پایگاه زمین‌شناسی (GIS)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Text(
                    text = "آدرس سرویس ArcGIS REST یا GeoJSON کاداستر و سازمان زمین‌شناسی (یا سرور پروکسی شخصی) را وارد کنید تا محدوده‌ها و اندیس‌ها بر اساس مختصات روی نقشه ماهواره‌ای ترسیم شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = cadastreInput,
                    onValueChange = { cadastreInput = it },
                    label = { Text("آدرس سرویس کاداستر (GeoJSON / MapServer)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cadastre_url_input"),
                )

                OutlinedTextField(
                    value = gsiInput,
                    onValueChange = { gsiInput = it },
                    label = { Text("آدرس سرویس سازمان زمین‌شناسی (GSI / NGDIR)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gsi_url_input"),
                )

                Button(
                    onClick = { onSaveGeoPortalConfig(cadastreInput, gsiInput) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_geoportal_config_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ذخیره تنظیمات GIS کاداستر و GSI", maxLines = 1, softWrap = false)
                }
            }
        }

        // Custom Tenders Backend API Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Api,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "اتصال به سرور بک‌اند مزایدات (ستاد)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Text(
                    text = "آدرس JSON Endpoint سرور یا ربات استخراج آگهی‌های مزایده‌ای خود را اینجا ثبت کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("آدرس Endpoint مزایدات") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backend_url_input"),
                )

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("توکن Bearer (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backend_token_input"),
                )

                Button(
                    onClick = { onSaveBackendConfig(urlInput, tokenInput) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_backend_config_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ذخیره و تست اتصال مزایدات", maxLines = 1, softWrap = false)
                }
            }
        }

        // Theme Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text("حالت شب میدانی", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "نمایش با کنتراست بالا برای تحلیل نقشه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = isDarkMode,
                    onCheckedChange = onToggleDarkMode,
                    modifier = Modifier.testTag("dark_mode_switch"),
                )
            }
        }

        Text(
            text = stringResource(R.string.disclaimer_independent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}
