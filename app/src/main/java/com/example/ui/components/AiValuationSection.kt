package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.ImageUtils
import com.example.data.ExistingLoanStatus
import com.example.data.LocalCapturedPhoto
import com.example.data.MarketValuationResult
import com.example.data.PhotoSlot
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldAccentLight
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.viewmodel.AiScanState
import com.example.ui.viewmodel.EnquiryFormState
import java.io.File

private val CONDITION_OPTIONS = listOf("Excellent", "Good", "Fair", "Needs Attention")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiValuationSection(
    formState: EnquiryFormState,
    aiScanState: AiScanState,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateForm: ((EnquiryFormState) -> EnquiryFormState) -> Unit,
    onPickFromGallery: (PhotoSlot) -> Unit,
    onCaptureWithCamera: (PhotoSlot) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onRunAiScan: () -> Unit,
    onRequestManualSummary: () -> Unit
) {
    var previewPhoto by remember { mutableStateOf<LocalCapturedPhoto?>(null) }

    val previewScanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_scanner_guide_1798560288835)
    } else null

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (formState.includeValuation) 1.5.dp else 1.dp,
            color = if (formState.includeValuation) GoldAccent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Optional toggle header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleEnabled(!formState.includeValuation) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "AI Vehicle Valuation System",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "OPTIONAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Add existing loan info, vehicle photos & AI identification. Skip anytime to submit a standard enquiry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = formState.includeValuation,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("toggle_ai_valuation_switch")
                )
            }

            AnimatedVisibility(visible = formState.includeValuation) {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 1. Existing Vehicle Loan Details
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(
                            icon = Icons.Outlined.AccountBalance,
                            title = "1. Existing Vehicle Loan Details",
                            badge = "OPTIONAL"
                        )
                        Text(
                            text = "Does this vehicle already have an existing active loan?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExistingLoanStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = formState.existingLoanStatus == status,
                                    onClick = {
                                        onUpdateForm { it.copy(existingLoanStatus = status) }
                                    },
                                    label = { Text(status.label) },
                                    modifier = Modifier.testTag("existing_loan_${status.name.lowercase()}")
                                )
                            }
                        }

                        AnimatedVisibility(visible = formState.existingLoanStatus == ExistingLoanStatus.YES) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = formState.existingLoanAmountText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                                        onUpdateForm { it.copy(existingLoanAmountText = cleaned) }
                                    },
                                    label = { Text("Current Outstanding Loan Amount (₹, optional)") },
                                    placeholder = { Text("e.g., 350000") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("existing_loan_amount_input")
                                )
                                OutlinedTextField(
                                    value = formState.existingLenderName,
                                    onValueChange = { v ->
                                        onUpdateForm { it.copy(existingLenderName = v) }
                                    },
                                    label = { Text("Existing Bank / Finance Company (optional)") },
                                    placeholder = { Text("e.g., HDFC Bank, Bajaj Finance") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("existing_lender_input")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 2. AI Vehicle Photo Scanner
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(
                            icon = Icons.Outlined.CameraAlt,
                            title = "2. AI Vehicle Photo Scanner",
                            badge = "${formState.photos.size} PHOTO(S)"
                        )

                        // Visual guide banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            AsyncImage(
                                model = R.drawable.img_scanner_guide_1798560288835,
                                contentDescription = "Vehicle inspection photo capture guide",
                                placeholder = previewScanner,
                                error = previewScanner,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, NavyPrimary.copy(alpha = 0.85f))
                                        )
                                    )
                            )
                            Text(
                                text = "Capture clear daylight photos from all angles for accurate AI vehicle identification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            )
                        }

                        PhotoSlot.entries.forEach { slot ->
                            val slotPhotos = formState.photos.filter { it.slot == slot }
                            PhotoSlotCard(
                                slot = slot,
                                photos = slotPhotos,
                                onPickFromGallery = { onPickFromGallery(slot) },
                                onCaptureWithCamera = { onCaptureWithCamera(slot) },
                                onRemovePhoto = onRemovePhoto,
                                onPreviewPhoto = { previewPhoto = it }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 3. Optional Vehicle Details + AI Identification
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(
                            icon = Icons.Outlined.DirectionsCar,
                            title = "3. AI Vehicle Identification",
                            badge = "OPTIONAL"
                        )
                        Text(
                            text = "Combine AI photo recognition with your vehicle details below:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = formState.manufacturingYearText,
                                onValueChange = { raw ->
                                    onUpdateForm { it.copy(manufacturingYearText = raw.filter { ch -> ch.isDigit() }.take(4)) }
                                },
                                label = { Text("Mfg. Year") },
                                placeholder = { Text("2022") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mfg_year_input")
                            )
                            OutlinedTextField(
                                value = formState.kilometresDrivenText,
                                onValueChange = { raw ->
                                    onUpdateForm { it.copy(kilometresDrivenText = raw.filter { ch -> ch.isDigit() }.take(7)) }
                                },
                                label = { Text("KM Driven") },
                                placeholder = { Text("42000") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("km_driven_input")
                            )
                        }

                        Text(
                            text = "Customer-Reported Condition (optional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CONDITION_OPTIONS.forEach { cond ->
                                FilterChip(
                                    selected = formState.customerCondition == cond,
                                    onClick = { onUpdateForm { it.copy(customerCondition = cond) } },
                                    label = { Text(cond) }
                                )
                            }
                        }

                        Button(
                            onClick = onRunAiScan,
                            enabled = aiScanState !is AiScanState.Analyzing && formState.photos.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccentLight,
                                contentColor = NavyPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("run_ai_scan_button")
                        ) {
                            if (aiScanState is AiScanState.Analyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = NavyPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Analyzing vehicle photos…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Identify Vehicle with AI Vision", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (aiScanState is AiScanState.Error) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = aiScanState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        // AI Result Card
                        formState.aiResult?.let { ai ->
                            Surface(
                                color = StatusEmeraldBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = StatusEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "AI Identification Results",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StatusEmerald
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    KeyValueRow("Brand", ai.brand, highlight = true)
                                    KeyValueRow("Model", ai.model, highlight = true)
                                    KeyValueRow("Variant", ai.variant)
                                    KeyValueRow("Approx. Condition", ai.approximateCondition)
                                    KeyValueRow("Odometer (Photo)", ai.visibleOdometerReading, useMono = true)
                                    KeyValueRow("AI Confidence", ai.confidence)
                                    Text(
                                        text = ai.inspectionNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 4. Live Market Valuation & 5. Two Valuation Options
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(
                            icon = Icons.Outlined.TrendingUp,
                            title = "4. Market Valuation & Options",
                            badge = Formatters.currentValuationDate()
                        )

                        val valRes = formState.valuationResult
                        if (valRes == null) {
                            OutlinedButton(
                                onClick = onRequestManualSummary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("check_market_valuation_button")
                            ) {
                                Text("Check Live Market Valuation Status")
                            }
                        }

                        val isManual = valRes == null || valRes is MarketValuationResult.ManualRequired
                        val option1Text = when (valRes) {
                            is MarketValuationResult.Verified -> Formatters.formatInr(valRes.estimatedMarketValue)
                            else -> stringResource(R.string.manual_valuation_required)
                        }
                        val option2Text = when (valRes) {
                            is MarketValuationResult.Verified -> Formatters.formatInr(
                                Formatters.calculatePotentialFinance50(valRes.estimatedMarketValue)
                            )
                            else -> stringResource(R.string.manual_valuation_required)
                        }

                        Surface(
                            color = if (isManual) StatusAmberBg else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isManual) StatusAmber.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isManual) {
                                    Text(
                                        text = "MANUAL VALUATION REQUIRED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                KeyValueRow("Estimated Market Value", option1Text, highlight = true, useMono = !isManual)
                                KeyValueRow(
                                    "Valuation Date",
                                    valRes?.let {
                                        when (it) {
                                            is MarketValuationResult.Verified -> it.valuationDate
                                            is MarketValuationResult.ManualRequired -> it.valuationDate
                                        }
                                    } ?: Formatters.currentValuationDate()
                                )
                                KeyValueRow(
                                    "Estimated Price Range",
                                    when (valRes) {
                                        is MarketValuationResult.Verified ->
                                            "${Formatters.formatInr(valRes.priceRangeMin)} – ${Formatters.formatInr(valRes.priceRangeMax)}"
                                        else -> "Pending manual verification"
                                    }
                                )
                                KeyValueRow(
                                    "Vehicle Condition",
                                    formState.aiResult?.approximateCondition ?: formState.customerCondition
                                )
                                KeyValueRow(
                                    "Valuation Confidence",
                                    when (valRes) {
                                        is MarketValuationResult.Verified -> valRes.confidence
                                        else -> "Manual Required"
                                    }
                                )
                                KeyValueRow(
                                    "Data Source",
                                    when (valRes) {
                                        is MarketValuationResult.Verified -> valRes.dataSource
                                        is MarketValuationResult.ManualRequired -> valRes.dataSource
                                        null -> "Live market-price API not connected — Manual Valuation Required"
                                    }
                                )
                            }
                        }

                        ValuationOptionsGrid(
                            option1Display = option1Text,
                            option2Display = option2Text,
                            isManualRequired = isManual
                        )
                    }

                    // 6. Existing Loan Consideration (Separate Card)
                    if (formState.existingLoanStatus == ExistingLoanStatus.YES) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "EXISTING LOAN LIABILITY (SEPARATE)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val parsedAmt = formState.existingLoanAmountText.toDoubleOrNull()
                                KeyValueRow(
                                    "Outstanding Loan Amount",
                                    if (parsedAmt != null && parsedAmt > 0.0) Formatters.formatInr(parsedAmt) else "Not entered",
                                    useMono = parsedAmt != null && parsedAmt > 0.0
                                )
                                KeyValueRow(
                                    "Bank / Finance Company",
                                    formState.existingLenderName.ifBlank { "Not specified" }
                                )
                                Text(
                                    text = stringResource(R.string.existing_loan_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    DisclaimerBanner(text = stringResource(R.string.valuation_disclaimer))
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        val bmp = remember(photo.filePath) { ImageUtils.decodeFileBitmap(photo.filePath, maxEdge = 1024) }
        if (bmp != null) {
            PhotoPreviewDialog(
                title = photo.label,
                bitmap = bmp,
                onDismiss = { previewPhoto = null }
            )
        }
    }
}

@Composable
private fun PhotoSlotCard(
    slot: PhotoSlot,
    photos: List<LocalCapturedPhoto>,
    onPickFromGallery: () -> Unit,
    onCaptureWithCamera: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onPreviewPhoto: (LocalCapturedPhoto) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (photos.isNotEmpty()) StatusEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = slot.title,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (photos.isNotEmpty()) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Photo added",
                                tint = StatusEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = slot.helper,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (photos.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    photos.take(3).forEach { photo ->
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPreviewPhoto(photo) }
                        ) {
                            AsyncImage(
                                model = File(photo.filePath),
                                contentDescription = photo.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { onRemovePhoto(photo.localId) },
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onCaptureWithCamera,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camera_${slot.name.lowercase()}")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onPickFromGallery,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gallery_${slot.name.lowercase()}")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
