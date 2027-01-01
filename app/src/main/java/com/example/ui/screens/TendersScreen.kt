package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CadastreBlock
import com.example.data.model.LatLon
import com.example.data.model.TenderEvaluation
import com.example.ui.BackendFeedState
import com.example.ui.CloudUiState
import com.example.ui.TenderAiState
import java.util.Locale

private fun String.toAsciiDoubleOrNull(): Double? {
    val normalized = buildString(length) {
        for (ch in this@toAsciiDoubleOrNull.trim()) {
            when (ch) {
                in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                '٫', ',' -> append('.')
                else -> append(ch)
            }
        }
    }
    return normalized.toDoubleOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TendersScreen(
    tendersState: CloudUiState<List<TenderEvaluation>>,
    tenderAiState: TenderAiState,
    backendFeedState: BackendFeedState,
    backendUrl: String,
    mapCentroid: LatLon?,
    cadastreBlocks: List<CadastreBlock>,
    onRefreshBackendFeed: () -> Unit,
    onEvaluateTenderOffline: (
        tenderCode: String,
        title: String,
        province: String,
        targetMineral: String,
        lat: Double,
        lon: Double,
        areaHectares: Double,
        notes: String,
    ) -> Unit,
    onEvaluateTender: (
        tenderCode: String,
        title: String,
        province: String,
        targetMineral: String,
        lat: Double,
        lon: Double,
        areaHectares: Double,
        notes: String,
    ) -> Unit,
    onDismissAiResult: () -> Unit,
    onDeleteTender: (String) -> Unit,
    onExportTenderPdf: (TenderEvaluation) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tenderCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var province by remember { mutableStateOf("") }
    var targetMineral by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("29.97") }
    var lonText by remember { mutableStateOf("55.87") }
    var areaText by remember { mutableStateOf("450") }
    var notes by remember { mutableStateOf("") }

    var selectedDetail by remember { mutableStateOf<TenderEvaluation?>(null) }

    if (selectedDetail != null || tenderAiState is TenderAiState.Completed) {
        BackHandler {
            selectedDetail = null
            onDismissAiResult()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val twoColumnInputs = maxWidth >= 480.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Backend API Feed Card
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
                            imageVector = Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = "فید محدوده‌های مزایده‌ای (سرور بک‌اند)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    if (backendUrl.isBlank()) {
                        Text(
                            text = "برای دریافت آگهی‌های مزایده‌ای از سرور اختصاصی یا سرویس واسط خود، آدرس API را در تنظیمات وارد کنید. همچنین می‌توانید محدوده‌های کاداستر یا فرم زیر را ارزیابی کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("configure_backend_button"),
                        ) {
                            Text("پیکربندی آدرس بک‌اند", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Text(
                            text = backendUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FilledTonalButton(
                            onClick = onRefreshBackendFeed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("fetch_tenders_button"),
                        ) {
                            Text("دریافت آگهی‌ها از سرور", maxLines = 1, softWrap = false)
                        }

                        when (backendFeedState) {
                            is BackendFeedState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            is BackendFeedState.Error -> Text(
                                text = backendFeedState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            is BackendFeedState.Loaded -> {
                                if (backendFeedState.items.isEmpty()) {
                                    Text(
                                        text = "هیچ محدوده‌ای از سرور دریافت نشد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    backendFeedState.items.forEachIndexed { idx, feedItem ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.medium)
                                                .clickable {
                                                    tenderCode = feedItem.tenderCode
                                                    title = feedItem.title
                                                    province = feedItem.province
                                                    targetMineral = feedItem.targetMineral
                                                    latText = String.format(Locale.US, "%.4f", feedItem.centerLat)
                                                    lonText = String.format(Locale.US, "%.4f", feedItem.centerLon)
                                                    areaText = String.format(Locale.US, "%.1f", feedItem.areaHectares)
                                                    notes = feedItem.notes
                                                }
                                                .testTag("backend_tender_item_$idx"),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "${feedItem.tenderCode} • ${feedItem.title}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                Text(
                                                    text = "${feedItem.province} | ${feedItem.targetMineral} | ${feedItem.areaHectares} هکتار",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            BackendFeedState.NotConfigured -> Unit
                        }
                    }

                    if (cadastreBlocks.isNotEmpty()) {
                        Text(
                            text = "پلاک‌های کاداستر دریافت‌شده (${cadastreBlocks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        cadastreBlocks.take(5).forEachIndexed { idx, blk ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        tenderCode = blk.blockCode
                                        title = blk.title
                                        province = blk.province
                                        targetMineral = blk.mineral
                                        latText = String.format(Locale.US, "%.4f", blk.center.lat)
                                        lonText = String.format(Locale.US, "%.4f", blk.center.lon)
                                        areaText = String.format(Locale.US, "%.1f", blk.areaHectares.coerceAtLeast(10.0))
                                        notes = "انتخاب‌شده از لایه کاداستر (${blk.status})"
                                    }
                                    .testTag("cadastre_import_item_$idx"),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${blk.blockCode} • ${blk.title}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${blk.mineral} | ${blk.status}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tender Evaluation Form (adaptive single-column on compact phones so NO labels squish!)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "بررسی فنی محدوده مزایده‌ای",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    if (mapCentroid != null) {
                        OutlinedButton(
                            onClick = {
                                latText = String.format(Locale.US, "%.4f", mapCentroid.lat)
                                lonText = String.format(Locale.US, "%.4f", mapCentroid.lon)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("use_map_coords_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("دریافت مختصات از مرکز محدوده نقشه", maxLines = 1, softWrap = false)
                        }
                    }

                    if (twoColumnInputs) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tenderCode,
                                onValueChange = { tenderCode = it },
                                label = { Text("شماره آگهی") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tender_code_input"),
                            )
                            OutlinedTextField(
                                value = province,
                                onValueChange = { province = it },
                                label = { Text("استان") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tender_province_input"),
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = tenderCode,
                            onValueChange = { tenderCode = it },
                            label = { Text("شماره آگهی") },
                            placeholder = { Text("مثلاً 1405-8821") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tender_code_input"),
                        )
                        OutlinedTextField(
                            value = province,
                            onValueChange = { province = it },
                            label = { Text("استان") },
                            placeholder = { Text("مثلاً کرمان") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tender_province_input"),
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان محدوده مزایده‌ای") },
                        placeholder = { Text("مثلاً بلوک اکتشافی مس شرق رفسنجان") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tender_title_input"),
                    )

                    if (twoColumnInputs) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = targetMineral,
                                onValueChange = { targetMineral = it },
                                label = { Text("ماده معدنی") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tender_mineral_input"),
                            )
                            OutlinedTextField(
                                value = areaText,
                                onValueChange = { areaText = it },
                                label = { Text("مساحت (هکتار)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tender_area_input"),
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = targetMineral,
                            onValueChange = { targetMineral = it },
                            label = { Text("ماده معدنی هدف") },
                            placeholder = { Text("مس / طلا / سنگ‌آهن") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tender_mineral_input"),
                        )
                        OutlinedTextField(
                            value = areaText,
                            onValueChange = { areaText = it },
                            label = { Text("مساحت (هکتار)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tender_area_input"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("عرض (Lat)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("tender_lat_input"),
                        )
                        OutlinedTextField(
                            value = lonText,
                            onValueChange = { lonText = it },
                            label = { Text("طول (Lon)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("tender_lon_input"),
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("شرح آگهی یا شرایط مزایده (اختیاری)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("tender_notes_input"),
                    )

                    Button(
                        onClick = {
                            onEvaluateTenderOffline(
                                tenderCode,
                                title,
                                province,
                                targetMineral,
                                latText.toAsciiDoubleOrNull() ?: 32.0,
                                lonText.toAsciiDoubleOrNull() ?: 54.0,
                                areaText.toAsciiDoubleOrNull() ?: 450.0,
                                notes,
                            )
                        },
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("evaluate_tender_offline_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ارزیابی سریع بومی و امتیاز مزایده",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            onEvaluateTender(
                                tenderCode,
                                title,
                                province,
                                targetMineral,
                                latText.toAsciiDoubleOrNull() ?: 32.0,
                                lonText.toAsciiDoubleOrNull() ?: 54.0,
                                areaText.toAsciiDoubleOrNull() ?: 450.0,
                                notes,
                            )
                        },
                        enabled = tenderAiState !is TenderAiState.Evaluating,
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("evaluate_tender_button"),
                    ) {
                        if (tenderAiState is TenderAiState.Evaluating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("در حال ارزیابی ابری...", maxLines = 1, softWrap = false)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تحلیل پیشرفته هوش مصنوعی (آنلاین)",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (tenderAiState is TenderAiState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = tenderAiState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = "محدوده‌های مزایده‌ای ارزیابی‌شده",
                style = MaterialTheme.typography.titleMedium,
            )

            when (tendersState) {
                is CloudUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                is CloudUiState.Error -> Text(
                    text = tendersState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )

                is CloudUiState.Success -> {
                    if (tendersState.data.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("هنوز محدوده مزایده‌ای ارزیابی نشده است.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        tendersState.data.forEach { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable { selectedDetail = item }
                                    .testTag("tender_card_${item.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "آگهی ${item.tenderCode} • ${item.province} • ${item.targetMineral}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text(
                                                text = "${item.feasibilityScore}/100",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", item.areaHectares)} هکتار",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        Row {
                                            IconButton(
                                                onClick = { onExportTenderPdf(item) },
                                                modifier = Modifier.testTag("tender_pdf_${item.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PictureAsPdf,
                                                    contentDescription = "خروجی PDF مزایده",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            IconButton(
                                                onClick = { if (item.id.isNotBlank()) onDeleteTender(item.id) },
                                                modifier = Modifier.testTag("delete_tender_${item.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "حذف ارزیابی مزایده",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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

    val modalEvaluation = (tenderAiState as? TenderAiState.Completed)?.evaluation ?: selectedDetail
    if (modalEvaluation != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                selectedDetail = null
                onDismissAiResult()
            },
            sheetState = sheetState,
        ) {
            TenderResultSheetContent(
                evaluation = modalEvaluation,
                onExportPdf = { onExportTenderPdf(modalEvaluation) },
                onClose = {
                    selectedDetail = null
                    onDismissAiResult()
                },
            )
        }
    }
}

@Composable
private fun TenderResultSheetContent(
    evaluation: TenderEvaluation,
    onExportPdf: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .heightIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(evaluation.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "کد ${evaluation.tenderCode} • ${evaluation.province} • ${evaluation.targetMineral}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "بستن")
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("امتیاز جذابیت مزایده", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${evaluation.feasibilityScore}/100",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                LinearProgressIndicator(
                    progress = { evaluation.feasibilityScore / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        AnalysisDetailBlock("۱. انطباق زمین‌شناسی و آلتراسیون", evaluation.geologicalMatch)
        AnalysisDetailBlock("۲. ارزیابی ریسک‌های فنی و اکتشافی", evaluation.riskAssessment)
        AnalysisDetailBlock("۳. پیشنهاد استراتژی و بررسی میدانی", evaluation.biddingRecommendation)

        FilledTonalButton(
            onClick = onExportPdf,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(bottom = 8.dp)
                .testTag("export_tender_pdf_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("دریافت گزارش PDF مزایده", maxLines = 1, softWrap = false)
        }
    }
}
