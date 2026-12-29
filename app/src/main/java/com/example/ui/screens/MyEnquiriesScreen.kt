package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.Formatters
import com.example.core.ImageUtils
import com.example.data.EnquiryPhoto
import com.example.data.ExistingLoanStatus
import com.example.data.ValuationStatus
import com.example.data.VehicleEnquiry
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.SeagullPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.ValuationOptionsGrid
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.UiState

@Composable
fun MyEnquiriesScreen(
    enquiriesState: UiState<List<VehicleEnquiry>>,
    selectedPhotosState: UiState<List<EnquiryPhoto>>,
    onOpenEnquiry: (VehicleEnquiry) -> Unit,
    onCloseEnquiry: () -> Unit,
    onNewEnquiry: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var activeEnquiry by remember { mutableStateOf<VehicleEnquiry?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("my_enquiries_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "My Enquiries",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Track vehicle finance & valuation status",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (enquiriesState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = enquiriesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    if (enquiriesState.data.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No enquiries submitted yet",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Start a Vehicle Finance Enquiry and optionally attach AI vehicle photos for valuation review.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            SeagullPrimaryButton(
                                text = "New Enquiry",
                                onClick = onNewEnquiry
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(enquiriesState.data, key = { it.id.ifBlank { it.referenceCode } }) { enquiry ->
                                EnquirySummaryCard(
                                    enquiry = enquiry,
                                    onClick = {
                                        activeEnquiry = enquiry
                                        onOpenEnquiry(enquiry)
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }

    activeEnquiry?.let { selected ->
        CustomerEnquiryDetailDialog(
            enquiry = selected,
            photosState = selectedPhotosState,
            onDismiss = {
                activeEnquiry = null
                onCloseEnquiry()
            }
        )
    }
}

@Composable
fun EnquirySummaryCard(
    enquiry: VehicleEnquiry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasVerifiedValue = enquiry.estimatedMarketValue != null &&
        enquiry.estimatedMarketValue > 0.0 &&
        enquiry.valuationStatus != ValuationStatus.MANUAL_REQUIRED.name

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = enquiry.referenceCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusPill(statusRaw = enquiry.status)
            }
            Text(
                text = listOfNotNull(
                    listOfNotNull(enquiry.aiBrand, enquiry.aiModel).joinToString(" ").ifBlank { null },
                    enquiry.vehicleSummary
                ).firstOrNull() ?: enquiry.financeType,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${enquiry.customerName} · ${enquiry.customerPhone}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        hasVerifiedValue -> "Est. Value: ${Formatters.formatInr(enquiry.estimatedMarketValue)}"
                        enquiry.valuationIncluded -> "Manual Valuation Required"
                        else -> "Standard Enquiry"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = if (hasVerifiedValue) JetBrainsMono else MaterialTheme.typography.labelMedium.fontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${enquiry.photoCount} photo(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CustomerEnquiryDetailDialog(
    enquiry: VehicleEnquiry,
    photosState: UiState<List<EnquiryPhoto>>,
    onDismiss: () -> Unit
) {
    var zoomedPhoto by remember { mutableStateOf<Pair<String, android.graphics.Bitmap>?>(null) }
    val hasNumeric = enquiry.estimatedMarketValue != null &&
        enquiry.estimatedMarketValue > 0.0 &&
        enquiry.valuationStatus != ValuationStatus.MANUAL_REQUIRED.name

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                            text = "Enquiry Details",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    StatusPill(statusRaw = enquiry.status)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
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
                    KeyValueRow("Applicant", enquiry.customerName, highlight = true)
                    KeyValueRow("Phone", enquiry.customerPhone)
                    KeyValueRow("Finance Type", enquiry.financeType)
                    KeyValueRow("Submitted", Formatters.formatTimestamp(enquiry.createdAt))
                    enquiry.vehicleSummary?.let { KeyValueRow("Vehicle Summary", it) }

                    if (enquiry.valuationIncluded) {
                        HorizontalDivider()
                        Text("AI Vehicle Identification", style = MaterialTheme.typography.titleMedium)
                        KeyValueRow("Brand", enquiry.aiBrand ?: "Pending")
                        KeyValueRow("Model", enquiry.aiModel ?: "Pending")
                        KeyValueRow("Variant", enquiry.aiVariant ?: "Not identifiable")
                        KeyValueRow("Condition", enquiry.aiCondition ?: enquiry.customerCondition ?: "Pending")
                        KeyValueRow("Visible Odometer", enquiry.aiOdometerReading ?: "—", useMono = true)
                        enquiry.aiNotes?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider()
                        val option1 = if (hasNumeric) Formatters.formatInr(enquiry.estimatedMarketValue) else "Manual Valuation Required"
                        val option2 = if (hasNumeric) {
                            Formatters.formatInr(
                                enquiry.potentialFinanceAmount50 ?: Formatters.calculatePotentialFinance50(enquiry.estimatedMarketValue!!)
                            )
                        } else "Manual Valuation Required"
                        ValuationOptionsGrid(
                            option1Display = option1,
                            option2Display = option2,
                            isManualRequired = !hasNumeric
                        )
                        KeyValueRow("Valuation Date", enquiry.valuationDate.ifBlank { "—" })
                        KeyValueRow(
                            "Price Range",
                            if (enquiry.estimatedPriceMin != null && enquiry.estimatedPriceMax != null && enquiry.estimatedPriceMax > 0.0) {
                                "${Formatters.formatInr(enquiry.estimatedPriceMin)} – ${Formatters.formatInr(enquiry.estimatedPriceMax)}"
                            } else "Pending manual verification"
                        )
                        KeyValueRow("Confidence", enquiry.valuationConfidence ?: "Manual Required")
                        KeyValueRow("Data Source", enquiry.valuationDataSource ?: "Manual Valuation Required")

                        HorizontalDivider()
                        Text("Existing Loan Details (Separate)", style = MaterialTheme.typography.titleMedium)
                        KeyValueRow(
                            "Existing Loan",
                            ExistingLoanStatus.safeFrom(enquiry.existingLoanStatus).label
                        )
                        if (enquiry.existingLoanStatus == ExistingLoanStatus.YES.name) {
                            KeyValueRow("Outstanding Amount", Formatters.formatInr(enquiry.existingLoanAmount), useMono = true)
                            KeyValueRow("Bank / Finance Co.", enquiry.existingLenderName ?: "Not specified")
                            Text(
                                text = stringResource(R.string.existing_loan_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (photosState is UiState.Success && photosState.data.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Uploaded Vehicle Photos", style = MaterialTheme.typography.titleMedium)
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
                                                .size(100.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Text(
                                            text = photo.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 100.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!enquiry.adminRemarks.isNullOrBlank()) {
                        HorizontalDivider()
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Admin Remarks",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = enquiry.adminRemarks,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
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
