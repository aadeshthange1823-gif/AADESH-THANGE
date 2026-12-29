package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.Formatters
import com.example.core.ImageUtils
import com.example.core.ValuationPdfPrinter
import com.example.data.EnquiryPhoto
import com.example.data.EnquiryStatus
import com.example.data.ExistingLoanStatus
import com.example.data.VehicleEnquiry
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.ValuationOptionsGrid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.viewmodel.ActionState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    allEnquiriesState: UiState<List<VehicleEnquiry>>,
    selectedPhotosState: UiState<List<EnquiryPhoto>>,
    adminActionState: ActionState,
    onOpenEnquiry: (VehicleEnquiry) -> Unit,
    onCloseEnquiry: () -> Unit,
    onSaveReview: (
        enquiryId: String,
        status: EnquiryStatus,
        marketValueText: String,
        priceMinText: String,
        priceMaxText: String,
        confidence: String,
        dataSource: String,
        condition: String,
        remarks: String
    ) -> Unit,
    onDeleteEnquiry: (String) -> Unit,
    onClearAdminActionState: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var searchQuery by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf<EnquiryStatus?>(null) }
    var selectedEnquiry by remember { mutableStateOf<VehicleEnquiry?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Admin Valuation Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Verify AI valuations, assess loans & print PDF reports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (allEnquiriesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = allEnquiriesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is UiState.Success -> {
                    val all = allEnquiriesState.data
                    val filtered = remember(all, searchQuery, filterStatus) {
                        all.filter { item ->
                            val matchesStatus = filterStatus == null || item.status == filterStatus!!.name
                            val q = searchQuery.trim().lowercase()
                            val matchesQuery = q.isEmpty() ||
                                item.customerName.lowercase().contains(q) ||
                                item.referenceCode.lowercase().contains(q) ||
                                item.aiBrand.orEmpty().lowercase().contains(q) ||
                                item.aiModel.orEmpty().lowercase().contains(q) ||
                                item.customerPhone.lowercase().contains(q)
                            matchesStatus && matchesQuery
                        }
                    }

                    // Keep active dialog synced when Firestore pushes an update
                    LaunchedEffect(all, selectedEnquiry?.id) {
                        selectedEnquiry?.id?.let { id ->
                            all.firstOrNull { it.id == id }?.let { updated ->
                                selectedEnquiry = updated
                            }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // KPI Metrics Row
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminStatCard("Total", all.size.toString(), NavyPrimary, Modifier.weight(1f))
                                AdminStatCard(
                                    "Manual Rev.",
                                    all.count { it.status == EnquiryStatus.MANUAL_VALUATION_REQUIRED.name }.toString(),
                                    StatusAmber,
                                    Modifier.weight(1f)
                                )
                                AdminStatCard(
                                    "Approved",
                                    all.count { it.status == EnquiryStatus.APPROVED.name }.toString(),
                                    StatusEmerald,
                                    Modifier.weight(1f)
                                )
                                AdminStatCard(
                                    "Rejected",
                                    all.count { it.status == EnquiryStatus.REJECTED.name }.toString(),
                                    StatusCrimson,
                                    Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search name, ref code, phone or brand") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_search_input")
                            )
                        }

                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = filterStatus == null,
                                    onClick = { filterStatus = null },
                                    label = { Text("All") }
                                )
                                EnquiryStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = filterStatus == st,
                                        onClick = { filterStatus = st },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = "No matching enquiries found.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(24.dp)
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.id.ifBlank { it.referenceCode } }) { enquiry ->
                                EnquirySummaryCard(
                                    enquiry = enquiry,
                                    onClick = {
                                        selectedEnquiry = enquiry
                                        onClearAdminActionState()
                                        onOpenEnquiry(enquiry)
                                    }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    selectedEnquiry?.let { enquiry ->
        AdminEnquiryReviewDialog(
            enquiry = enquiry,
            photosState = selectedPhotosState,
            adminActionState = adminActionState,
            onSaveReview = { status, market, min, max, conf, src, cond, remarks ->
                onSaveReview(enquiry.id, status, market, min, max, conf, src, cond, remarks)
            },
            onDelete = {
                onDeleteEnquiry(enquiry.id)
                selectedEnquiry = null
                onCloseEnquiry()
            },
            onDismiss = {
                selectedEnquiry = null
                onCloseEnquiry()
                onClearAdminActionState()
            }
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    count: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminEnquiryReviewDialog(
    enquiry: VehicleEnquiry,
    photosState: UiState<List<EnquiryPhoto>>,
    adminActionState: ActionState,
    onSaveReview: (
        status: EnquiryStatus,
        marketValueText: String,
        priceMinText: String,
        priceMaxText: String,
        confidence: String,
        dataSource: String,
        condition: String,
        remarks: String
    ) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var marketValueText by remember(enquiry.id) {
        mutableStateOf(enquiry.estimatedMarketValue?.takeIf { it > 0 }?.toLong()?.toString().orEmpty())
    }
    var priceMinText by remember(enquiry.id) {
        mutableStateOf(enquiry.estimatedPriceMin?.takeIf { it > 0 }?.toLong()?.toString().orEmpty())
    }
    var priceMaxText by remember(enquiry.id) {
        mutableStateOf(enquiry.estimatedPriceMax?.takeIf { it > 0 }?.toLong()?.toString().orEmpty())
    }
    var confidenceText by remember(enquiry.id) {
        mutableStateOf(enquiry.valuationConfidence.orEmpty())
    }
    var dataSourceText by remember(enquiry.id) {
        mutableStateOf(enquiry.valuationDataSource.orEmpty())
    }
    var conditionText by remember(enquiry.id) {
        mutableStateOf(enquiry.aiCondition ?: enquiry.customerCondition.orEmpty())
    }
    var remarksText by remember(enquiry.id) {
        mutableStateOf(enquiry.adminRemarks.orEmpty())
    }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    val liveMarketVal = marketValueText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    val livePotential50 = liveMarketVal?.let { Formatters.calculatePotentialFinance50(it) }
    val photos = (photosState as? UiState.Success)?.data ?: emptyList()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = enquiry.referenceCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Admin Review & Valuation",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    StatusPill(statusRaw = enquiry.status)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close review dialog")
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Print PDF Button prominently at top
                    OutlinedButton(
                        onClick = {
                            val updatedSnapshot = enquiry.copy(
                                estimatedMarketValue = liveMarketVal ?: enquiry.estimatedMarketValue,
                                estimatedPriceMin = priceMinText.toDoubleOrNull() ?: enquiry.estimatedPriceMin,
                                estimatedPriceMax = priceMaxText.toDoubleOrNull() ?: enquiry.estimatedPriceMax,
                                potentialFinanceAmount50 = livePotential50 ?: enquiry.potentialFinanceAmount50,
                                valuationConfidence = confidenceText.ifBlank { enquiry.valuationConfidence },
                                valuationDataSource = dataSourceText.ifBlank { enquiry.valuationDataSource },
                                aiCondition = conditionText.ifBlank { enquiry.aiCondition },
                                adminRemarks = remarksText.ifBlank { enquiry.adminRemarks }
                            )
                            ValuationPdfPrinter.printValuationReport(context, updatedSnapshot, photos)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("print_pdf_report_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Print Vehicle Valuation Report (PDF)", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    }

                    // Customer Summary
                    KeyValueRow("Applicant", enquiry.customerName, highlight = true)
                    KeyValueRow("Phone", enquiry.customerPhone)
                    KeyValueRow("Email / City", listOfNotNull(enquiry.customerEmail, enquiry.customerCity).joinToString(" • ").ifBlank { "—" })
                    KeyValueRow("Finance Type", enquiry.financeType)
                    enquiry.vehicleSummary?.let { KeyValueRow("Vehicle Summary", it) }

                    // Uploaded Vehicle Photos
                    HorizontalDivider()
                    Text("Uploaded Vehicle Photos (${photos.size})", style = MaterialTheme.typography.titleMedium)
                    when (photosState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        is UiState.Error -> Text(photosState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            if (photosState.data.isEmpty()) {
                                Text("No vehicle photos attached.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(photosState.data, key = { it.id.ifBlank { it.label } }) { photo ->
                                        val bmp = remember(photo.thumbnailBase64) {
                                            ImageUtils.decodeBase64Bitmap(photo.thumbnailBase64)
                                        }
                                        if (bmp != null) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.clickable {
                                                    zoomedPhoto = photo.label to bmp
                                                }
                                            ) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = photo.label,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(110.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                                Text(
                                                    text = photo.label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 110.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // AI Identification Results
                    HorizontalDivider()
                    Text("AI Identification Results", style = MaterialTheme.typography.titleMedium)
                    KeyValueRow("Brand", enquiry.aiBrand ?: "Not identified")
                    KeyValueRow("Model", enquiry.aiModel ?: "Not identified")
                    KeyValueRow("Variant", enquiry.aiVariant ?: "Not identifiable")
                    KeyValueRow("Mfg. Year / KM", "${enquiry.manufacturingYear ?: "—"} / ${enquiry.kilometresDriven?.let { "${Formatters.formatNumber(it.toLong())} km" } ?: "—"}")
                    KeyValueRow("Odometer (Photo)", enquiry.aiOdometerReading ?: "—", useMono = true)
                    KeyValueRow("AI Confidence", enquiry.aiConfidence ?: "—")
                    enquiry.aiNotes?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // Existing Loan Details (Separate Liability)
                    HorizontalDivider()
                    Text("Existing Vehicle Loan Details (Separate)", style = MaterialTheme.typography.titleMedium)
                    KeyValueRow("Existing Loan", ExistingLoanStatus.safeFrom(enquiry.existingLoanStatus).label)
                    KeyValueRow("Outstanding Amount", Formatters.formatInr(enquiry.existingLoanAmount), useMono = true)
                    KeyValueRow("Bank / Finance Co.", enquiry.existingLenderName ?: "—")

                    // Edit Valuation + Live 50% Calculation Preview
                    HorizontalDivider()
                    Text("Edit & Verify Valuation", style = MaterialTheme.typography.titleMedium)
                    ValuationOptionsGrid(
                        option1Display = liveMarketVal?.let { Formatters.formatInr(it) } ?: "Manual Valuation Required",
                        option2Display = livePotential50?.let { Formatters.formatInr(it) } ?: "Manual Valuation Required",
                        isManualRequired = liveMarketVal == null
                    )

                    OutlinedTextField(
                        value = marketValueText,
                        onValueChange = { raw -> marketValueText = raw.filter { it.isDigit() } },
                        label = { Text("Estimated Full Market Value (₹)") },
                        placeholder = { Text("e.g., 850000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_market_value_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = priceMinText,
                            onValueChange = { raw -> priceMinText = raw.filter { it.isDigit() } },
                            label = { Text("Range Min (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = priceMaxText,
                            onValueChange = { raw -> priceMaxText = raw.filter { it.isDigit() } },
                            label = { Text("Range Max (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = conditionText,
                            onValueChange = { conditionText = it },
                            label = { Text("Condition") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = confidenceText,
                            onValueChange = { confidenceText = it },
                            label = { Text("Confidence") },
                            placeholder = { Text("High / Medium") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = dataSourceText,
                        onValueChange = { dataSourceText = it },
                        label = { Text("Data Source") },
                        placeholder = { Text("Verified by Seagull Enterprise Authorized Team") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = remarksText,
                        onValueChange = { remarksText = it },
                        label = { Text("Admin Remarks") },
                        placeholder = { Text("Add assessment notes regarding existing liabilities, vehicle condition or verification") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_remarks_input")
                    )

                    if (adminActionState is ActionState.Success) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                                Text(adminActionState.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else if (adminActionState is ActionState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = adminActionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Action Buttons
                    val busy = adminActionState is ActionState.Working
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onSaveReview(
                                    EnquiryStatus.APPROVED, marketValueText, priceMinText, priceMaxText,
                                    confidenceText, dataSourceText, conditionText, remarksText
                                )
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_approve_button")
                        ) {
                            Text("Approve", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = {
                                onSaveReview(
                                    EnquiryStatus.REJECTED, marketValueText, priceMinText, priceMaxText,
                                    confidenceText, dataSourceText, conditionText, remarksText
                                )
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_reject_button")
                        ) {
                            Text("Reject", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                onSaveReview(
                                    EnquiryStatus.MANUAL_VALUATION_REQUIRED, marketValueText, priceMinText, priceMaxText,
                                    confidenceText, dataSourceText, conditionText, remarksText
                                )
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Save / Manual Review", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(
                            onClick = onDelete,
                            enabled = !busy,
                            modifier = Modifier.testTag("admin_delete_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete enquiry",
                                tint = StatusCrimson
                            )
                        }
                    }

                    DisclaimerBanner(text = stringResource(R.string.valuation_disclaimer))
                }
            }
        }
    }

    zoomedPhoto?.let { (title, bmp) ->
        PhotoPreviewDialog(title = title, bitmap = bmp, onDismiss = { zoomedPhoto = null })
    }
}
