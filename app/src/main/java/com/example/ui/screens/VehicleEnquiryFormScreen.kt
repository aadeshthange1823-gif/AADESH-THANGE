package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.ImageUtils
import com.example.data.PhotoSlot
import com.example.ui.components.AiValuationSection
import com.example.ui.components.SeagullPrimaryButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.viewmodel.ActionState
import com.example.ui.viewmodel.AiScanState
import com.example.ui.viewmodel.EnquiryFormState
import java.io.File

private val FINANCE_TYPES = listOf(
    "Used Vehicle Finance",
    "Vehicle Refinance",
    "Commercial Vehicle Finance",
    "Vehicle Top-Up Enquiry"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleEnquiryFormScreen(
    formState: EnquiryFormState,
    aiScanState: AiScanState,
    submitState: ActionState,
    onUpdateForm: ((EnquiryFormState) -> EnquiryFormState) -> Unit,
    onToggleValuation: (Boolean) -> Unit,
    onAddPhoto: (PhotoSlot, String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onRunAiScan: () -> Unit,
    onRequestManualSummary: () -> Unit,
    onSubmit: () -> Unit,
    onDismissSubmitState: () -> Unit,
    onSubmittedNavigate: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var pendingSlot by remember { mutableStateOf(PhotoSlot.FRONT) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = ImageUtils.persistUriToAppStorage(context, uri)
            if (saved != null) {
                onAddPhoto(pendingSlot, saved.absolutePath)
            } else {
                Toast.makeText(context, "Could not load selected image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCaptureFile
        if (success && file != null && file.exists()) {
            val saved = ImageUtils.persistUriToAppStorage(context, Uri.fromFile(file))
            if (saved != null) {
                onAddPhoto(pendingSlot, saved.absolutePath)
            } else {
                onAddPhoto(pendingSlot, file.absolutePath)
            }
        }
    }

    val launchCameraForPendingSlot: () -> Unit = {
        val (uri, file) = ImageUtils.createCameraCaptureUri(context)
        pendingCaptureFile = file
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraForPendingSlot()
        } else {
            Toast.makeText(
                context,
                "Camera permission is required to capture photos. You can also upload from Gallery.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("enquiry_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "Vehicle Finance Enquiry",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Seagull Enterprise Private Finance",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Standard Customer App Enquiry Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionHeaderRow(
                            icon = Icons.Outlined.Description,
                            title = "Applicant & Enquiry Details",
                            badge = "STANDARD FORM"
                        )

                        OutlinedTextField(
                            value = formState.customerName,
                            onValueChange = { v -> onUpdateForm { it.copy(customerName = v) } },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_name_input")
                        )

                        OutlinedTextField(
                            value = formState.customerPhone,
                            onValueChange = { v -> onUpdateForm { it.copy(customerPhone = v.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }) } },
                            label = { Text("Phone Number *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_phone_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = formState.customerEmail,
                                onValueChange = { v -> onUpdateForm { it.copy(customerEmail = v) } },
                                label = { Text("Email (optional)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = formState.customerCity,
                                onValueChange = { v -> onUpdateForm { it.copy(customerCity = v) } },
                                label = { Text("City (optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Finance Requirement",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FINANCE_TYPES.forEach { type ->
                                FilterChip(
                                    selected = formState.financeType == type,
                                    onClick = { onUpdateForm { it.copy(financeType = type) } },
                                    label = { Text(type) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = formState.vehicleSummary,
                            onValueChange = { v -> onUpdateForm { it.copy(vehicleSummary = v) } },
                            label = { Text("Vehicle Make / Model (optional)") },
                            placeholder = { Text("e.g., Hyundai Creta SX") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = formState.notes,
                            onValueChange = { v -> onUpdateForm { it.copy(notes = v) } },
                            label = { Text("Additional Remarks (optional)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Optional AI Vehicle Valuation System Section
            item {
                AiValuationSection(
                    formState = formState,
                    aiScanState = aiScanState,
                    onToggleEnabled = onToggleValuation,
                    onUpdateForm = onUpdateForm,
                    onPickFromGallery = { slot ->
                        pendingSlot = slot
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCaptureWithCamera = { slot ->
                        pendingSlot = slot
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            launchCameraForPendingSlot()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onRemovePhoto = onRemovePhoto,
                    onRunAiScan = onRunAiScan,
                    onRequestManualSummary = onRequestManualSummary
                )
            }

            if (submitState is ActionState.Error) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = submitState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                SeagullPrimaryButton(
                    text = if (formState.includeValuation) {
                        "Submit Enquiry & Valuation Request"
                    } else {
                        "Submit Finance Enquiry"
                    },
                    icon = Icons.Outlined.Send,
                    loading = submitState is ActionState.Working,
                    onClick = onSubmit,
                    testTag = "submit_enquiry_button"
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (submitState is ActionState.Success) {
        AlertDialog(
            onDismissRequest = {
                onDismissSubmitState()
                onSubmittedNavigate()
            },
            title = { Text("Enquiry Submitted") },
            text = {
                Text("${submitState.message}\n\nNote: Any valuation shown is an estimate pending verification by Seagull Enterprise's authorized team.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissSubmitState()
                        onSubmittedNavigate()
                    }
                ) {
                    Text("View My Enquiries")
                }
            }
        )
    }
}
