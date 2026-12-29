package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.Formatters
import com.example.core.ImageUtils
import com.example.data.AiVehicleIdentificationResult
import com.example.data.AiVehicleVisionService
import com.example.data.DefaultMarketValuationProvider
import com.example.data.EnquiryPhoto
import com.example.data.EnquiryRepository
import com.example.data.EnquiryStatus
import com.example.data.ExistingLoanStatus
import com.example.data.LocalCapturedPhoto
import com.example.data.MarketValuationProvider
import com.example.data.MarketValuationResult
import com.example.data.PhotoSlot
import com.example.data.ValuationStatus
import com.example.data.VehicleEnquiry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiScanState {
    data object Idle : AiScanState
    data object Analyzing : AiScanState
    data class Success(val result: AiVehicleIdentificationResult) : AiScanState
    data class Error(val message: String) : AiScanState
}

sealed interface ActionState {
    data object Idle : ActionState
    data object Working : ActionState
    data class Success(val message: String) : ActionState
    data class Error(val message: String) : ActionState
}

data class EnquiryFormState(
    // Standard Customer Enquiry Fields
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerCity: String = "",
    val financeType: String = "Used Vehicle Finance",
    val vehicleSummary: String = "",
    val notes: String = "",
    // Optional AI Vehicle Valuation System toggle
    val includeValuation: Boolean = false,
    // 1. Existing Vehicle Loan Details (all optional)
    val existingLoanStatus: ExistingLoanStatus = ExistingLoanStatus.NOT_SPECIFIED,
    val existingLoanAmountText: String = "",
    val existingLenderName: String = "",
    // 2. AI Vehicle Photo Scanner (all optional)
    val photos: List<LocalCapturedPhoto> = emptyList(),
    // 3. Customer-entered vehicle details for AI fusion (all optional)
    val manufacturingYearText: String = "",
    val kilometresDrivenText: String = "",
    val customerCondition: String = "Good",
    // AI + Market Valuation outcomes
    val aiResult: AiVehicleIdentificationResult? = null,
    val valuationResult: MarketValuationResult? = null
)

class EnquiryViewModel(
    private val repository: EnquiryRepository,
    private val visionService: AiVehicleVisionService = AiVehicleVisionService(),
    private val marketProvider: MarketValuationProvider = DefaultMarketValuationProvider(),
    val currentUserId: String,
    val currentUserEmail: String?,
    val currentUserDisplayName: String?,
    val isAdmin: Boolean
) : ViewModel() {

    private val _formState = MutableStateFlow(
        EnquiryFormState(
            customerName = currentUserDisplayName.orEmpty(),
            customerEmail = currentUserEmail.orEmpty()
        )
    )
    val formState: StateFlow<EnquiryFormState> = _formState.asStateFlow()

    private val _aiScanState = MutableStateFlow<AiScanState>(AiScanState.Idle)
    val aiScanState: StateFlow<AiScanState> = _aiScanState.asStateFlow()

    private val _submitState = MutableStateFlow<ActionState>(ActionState.Idle)
    val submitState: StateFlow<ActionState> = _submitState.asStateFlow()

    private val _adminActionState = MutableStateFlow<ActionState>(ActionState.Idle)
    val adminActionState: StateFlow<ActionState> = _adminActionState.asStateFlow()

    private val _selectedPhotosState = MutableStateFlow<UiState<List<EnquiryPhoto>>>(UiState.Success(emptyList()))
    val selectedPhotosState: StateFlow<UiState<List<EnquiryPhoto>>> = _selectedPhotosState.asStateFlow()

    private var photosJob: Job? = null

    val myEnquiriesState: StateFlow<UiState<List<VehicleEnquiry>>> = repository.observeMyEnquiries(currentUserId)
        .map<List<VehicleEnquiry>, UiState<List<VehicleEnquiry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing user enquiries", root)
            emit(UiState.Error(root.message ?: "Unable to load your enquiries."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    val allEnquiriesState: StateFlow<UiState<List<VehicleEnquiry>>> = if (isAdmin) {
        repository.observeAllEnquiries()
            .map<List<VehicleEnquiry>, UiState<List<VehicleEnquiry>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing admin enquiries", root)
                emit(UiState.Error(root.message ?: "Unable to load enquiries."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )
    } else {
        MutableStateFlow<UiState<List<VehicleEnquiry>>>(UiState.Success(emptyList())).asStateFlow()
    }

    fun updateForm(transform: (EnquiryFormState) -> EnquiryFormState) {
        _formState.update(transform)
    }

    fun toggleIncludeValuation(enabled: Boolean) {
        _formState.update { it.copy(includeValuation = enabled) }
    }

    fun addPhoto(slot: PhotoSlot, filePath: String) {
        _formState.update { state ->
            val current = state.photos.toMutableList()
            if (slot.allowMultiple) {
                val existingAdditional = current.count { it.slot == PhotoSlot.ADDITIONAL }
                if (current.size >= MAX_TOTAL_PHOTOS) return@update state
                current.add(
                    LocalCapturedPhoto(
                        localId = UUID.randomUUID().toString(),
                        slot = slot,
                        label = "Additional Photo ${existingAdditional + 1}",
                        filePath = filePath
                    )
                )
            } else {
                val idx = current.indexOfFirst { it.slot == slot }
                val photo = LocalCapturedPhoto(
                    localId = UUID.randomUUID().toString(),
                    slot = slot,
                    label = slot.title,
                    filePath = filePath
                )
                if (idx >= 0) current[idx] = photo else if (current.size < MAX_TOTAL_PHOTOS) current.add(photo)
            }
            state.copy(photos = current, includeValuation = true)
        }
    }

    fun removePhoto(localId: String) {
        _formState.update { state ->
            state.copy(photos = state.photos.filterNot { it.localId == localId })
        }
    }

    fun runAiVehicleScan() {
        val snapshot = _formState.value
        if (snapshot.photos.isEmpty()) {
            _aiScanState.value = AiScanState.Error("Upload or capture at least one vehicle photo first.")
            return
        }

        viewModelScope.launch {
            _aiScanState.value = AiScanState.Analyzing
            val bitmaps = withContext(Dispatchers.IO) {
                snapshot.photos.take(6).mapNotNull { photo ->
                    ImageUtils.decodeFileBitmap(photo.filePath, maxEdge = 1024)?.let { photo.slot to it }
                }
            }
            if (bitmaps.isEmpty()) {
                _aiScanState.value = AiScanState.Error("Could not read selected vehicle photographs.")
                return@launch
            }

            val year = snapshot.manufacturingYearText.trim().toIntOrNull()
            val km = snapshot.kilometresDrivenText.replace(",", "").trim().toIntOrNull()

            val result = visionService.identifyVehicle(
                photos = bitmaps,
                manufacturingYear = year,
                kilometresDriven = km,
                customerCondition = snapshot.customerCondition,
                vehicleSummaryHint = snapshot.vehicleSummary
            )

            result.fold(
                onSuccess = { ai ->
                    val valuation = marketProvider.fetchLiveValuation(
                        brand = ai.brand,
                        model = ai.model,
                        variant = ai.variant.takeIf { !it.equals("Not identifiable", true) },
                        manufacturingYear = year,
                        kilometresDriven = km,
                        condition = ai.approximateCondition,
                        valuationDate = Formatters.currentValuationDate()
                    )
                    _formState.update { state ->
                        state.copy(
                            includeValuation = true,
                            aiResult = ai,
                            valuationResult = valuation
                        )
                    }
                    _aiScanState.value = AiScanState.Success(ai)
                },
                onFailure = { error ->
                    _aiScanState.value = AiScanState.Error(
                        error.localizedMessage ?: "AI vehicle recognition failed. You can still submit the enquiry for manual valuation."
                    )
                }
            )
        }
    }

    fun requestManualValuationSummary() {
        val state = _formState.value
        val year = state.manufacturingYearText.trim().toIntOrNull()
        val km = state.kilometresDrivenText.replace(",", "").trim().toIntOrNull()
        viewModelScope.launch {
            val result = marketProvider.fetchLiveValuation(
                brand = state.aiResult?.brand ?: "",
                model = state.aiResult?.model ?: state.vehicleSummary,
                variant = state.aiResult?.variant,
                manufacturingYear = year,
                kilometresDriven = km,
                condition = state.aiResult?.approximateCondition ?: state.customerCondition,
                valuationDate = Formatters.currentValuationDate()
            )
            _formState.update { it.copy(includeValuation = true, valuationResult = result) }
        }
    }

    fun submitEnquiry() {
        val state = _formState.value
        if (state.customerName.trim().isEmpty()) {
            _submitState.value = ActionState.Error("Please enter the applicant's full name.")
            return
        }
        if (state.customerPhone.trim().length < 5) {
            _submitState.value = ActionState.Error("Please enter a valid contact phone number.")
            return
        }

        val parsedYear = state.manufacturingYearText.trim().toIntOrNull()?.takeIf { it in 1980..2030 }
        val parsedKm = state.kilometresDrivenText.replace(",", "").trim().toIntOrNull()?.takeIf { it in 0..5_000_000 }
        val parsedLoanAmt = if (state.existingLoanStatus == ExistingLoanStatus.YES) {
            state.existingLoanAmountText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
        } else {
            null
        }

        val valResult = if (state.includeValuation) state.valuationResult else null
        val isManualRequired = state.includeValuation && (
            valResult == null || valResult is MarketValuationResult.ManualRequired
        )

        val (valStatus, estValue, estMin, estMax, potential50, valConfidence, valSource, valDate) =
            when (valResult) {
                is MarketValuationResult.Verified -> ValuationTuple(
                    status = ValuationStatus.LIVE_API.name,
                    marketValue = valResult.estimatedMarketValue,
                    min = valResult.priceRangeMin,
                    max = valResult.priceRangeMax,
                    potential50 = Formatters.calculatePotentialFinance50(valResult.estimatedMarketValue),
                    confidence = valResult.confidence,
                    source = valResult.dataSource,
                    date = valResult.valuationDate
                )
                is MarketValuationResult.ManualRequired -> ValuationTuple(
                    status = ValuationStatus.MANUAL_REQUIRED.name,
                    marketValue = null,
                    min = null,
                    max = null,
                    potential50 = null,
                    confidence = valResult.confidence,
                    source = valResult.dataSource,
                    date = valResult.valuationDate
                )
                null -> if (state.includeValuation) {
                    ValuationTuple(
                        status = ValuationStatus.MANUAL_REQUIRED.name,
                        marketValue = null,
                        min = null,
                        max = null,
                        potential50 = null,
                        confidence = "Manual Required",
                        source = "Manual Valuation Required by Seagull Enterprise team",
                        date = Formatters.currentValuationDate()
                    )
                } else {
                    ValuationTuple(
                        status = ValuationStatus.NOT_REQUESTED.name,
                        marketValue = null,
                        min = null,
                        max = null,
                        potential50 = null,
                        confidence = null,
                        source = null,
                        date = ""
                    )
                }
            }

        val draft = VehicleEnquiry(
            userId = currentUserId,
            referenceCode = Formatters.generateReferenceCode(),
            customerName = state.customerName.trim(),
            customerPhone = state.customerPhone.trim(),
            customerEmail = state.customerEmail.trim().takeIf { it.isNotEmpty() },
            customerCity = state.customerCity.trim().takeIf { it.isNotEmpty() },
            financeType = state.financeType,
            vehicleSummary = state.vehicleSummary.trim().takeIf { it.isNotEmpty() },
            notes = state.notes.trim().takeIf { it.isNotEmpty() },
            status = if (isManualRequired) EnquiryStatus.MANUAL_VALUATION_REQUIRED.name else EnquiryStatus.PENDING.name,
            valuationIncluded = state.includeValuation,
            existingLoanStatus = if (state.includeValuation) state.existingLoanStatus.name else ExistingLoanStatus.NOT_SPECIFIED.name,
            existingLoanAmount = if (state.includeValuation) parsedLoanAmt else null,
            existingLenderName = if (state.includeValuation && state.existingLoanStatus == ExistingLoanStatus.YES) {
                state.existingLenderName.trim().takeIf { it.isNotEmpty() }
            } else {
                null
            },
            manufacturingYear = if (state.includeValuation) parsedYear else null,
            kilometresDriven = if (state.includeValuation) parsedKm else null,
            customerCondition = if (state.includeValuation) state.customerCondition else null,
            aiBrand = if (state.includeValuation) state.aiResult?.brand else null,
            aiModel = if (state.includeValuation) state.aiResult?.model else null,
            aiVariant = if (state.includeValuation) state.aiResult?.variant else null,
            aiCondition = if (state.includeValuation) state.aiResult?.approximateCondition else null,
            aiOdometerReading = if (state.includeValuation) state.aiResult?.visibleOdometerReading else null,
            aiConfidence = if (state.includeValuation) state.aiResult?.confidence else null,
            aiNotes = if (state.includeValuation) state.aiResult?.inspectionNotes else null,
            valuationDate = valDate,
            valuationStatus = valStatus,
            estimatedMarketValue = estValue,
            estimatedPriceMin = estMin,
            estimatedPriceMax = estMax,
            potentialFinanceAmount50 = potential50,
            valuationConfidence = valConfidence,
            valuationDataSource = valSource
        )

        viewModelScope.launch {
            _submitState.value = ActionState.Working
            val res = repository.submitEnquiry(
                draft = draft,
                photos = if (state.includeValuation) state.photos else emptyList()
            )
            res.fold(
                onSuccess = { refCode ->
                    _submitState.value = ActionState.Success("Enquiry submitted successfully (Ref: $refCode).")
                    _aiScanState.value = AiScanState.Idle
                    _formState.value = EnquiryFormState(
                        customerName = currentUserDisplayName.orEmpty(),
                        customerEmail = currentUserEmail.orEmpty()
                    )
                },
                onFailure = { error ->
                    _submitState.value = ActionState.Error(
                        error.localizedMessage ?: "Failed to submit enquiry. Please check your connection."
                    )
                }
            )
        }
    }

    fun clearSubmitState() {
        _submitState.value = ActionState.Idle
    }

    fun clearAdminActionState() {
        _adminActionState.value = ActionState.Idle
    }

    fun observeEnquiryPhotos(enquiry: VehicleEnquiry) {
        photosJob?.cancel()
        if (enquiry.id.isBlank()) {
            _selectedPhotosState.value = UiState.Success(emptyList())
            return
        }
        _selectedPhotosState.value = UiState.Loading
        photosJob = viewModelScope.launch {
            repository.observePhotos(
                enquiryId = enquiry.id,
                ownerUserId = enquiry.userId,
                isAdmin = isAdmin
            ).catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                _selectedPhotosState.value = UiState.Error(
                    (fsError ?: error).message ?: "Could not load vehicle photographs."
                )
            }.collect { list ->
                _selectedPhotosState.value = UiState.Success(list)
            }
        }
    }

    fun stopObservingPhotos() {
        photosJob?.cancel()
        photosJob = null
    }

    fun saveAdminReview(
        enquiryId: String,
        status: EnquiryStatus,
        marketValueText: String,
        priceMinText: String,
        priceMaxText: String,
        confidence: String,
        dataSource: String,
        condition: String,
        remarks: String
    ) {
        val marketVal = marketValueText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val minVal = priceMinText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
        val maxVal = priceMaxText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it >= 0.0 }

        val valStatus = when {
            marketVal != null && marketVal > 0.0 -> ValuationStatus.VERIFIED_ADMIN
            status == EnquiryStatus.MANUAL_VALUATION_REQUIRED -> ValuationStatus.MANUAL_REQUIRED
            else -> ValuationStatus.MANUAL_REQUIRED
        }

        viewModelScope.launch {
            _adminActionState.value = ActionState.Working
            val res = repository.updateEnquiryByAdmin(
                enquiryId = enquiryId,
                newStatus = status,
                valuationStatus = valStatus,
                estimatedMarketValue = marketVal,
                estimatedPriceMin = minVal,
                estimatedPriceMax = maxVal,
                valuationConfidence = confidence.ifBlank { if (marketVal != null) "Verified" else "Manual Required" },
                valuationDataSource = dataSource.ifBlank {
                    if (marketVal != null) "Verified by Seagull Enterprise Authorized Team" else "Manual Valuation Required"
                },
                aiCondition = condition.ifBlank { null },
                adminRemarks = remarks
            )
            res.fold(
                onSuccess = {
                    _adminActionState.value = ActionState.Success("Updated enquiry as ${status.label}.")
                },
                onFailure = { error ->
                    _adminActionState.value = ActionState.Error(
                        error.localizedMessage ?: "Failed to save review update."
                    )
                }
            )
        }
    }

    fun deleteEnquiry(enquiryId: String) {
        viewModelScope.launch {
            _adminActionState.value = ActionState.Working
            val res = repository.deleteEnquiry(enquiryId)
            res.fold(
                onSuccess = { _adminActionState.value = ActionState.Success("Enquiry removed.") },
                onFailure = { e -> _adminActionState.value = ActionState.Error(e.localizedMessage ?: "Delete failed.") }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        photosJob?.cancel()
    }

    private data class ValuationTuple(
        val status: String,
        val marketValue: Double?,
        val min: Double?,
        val max: Double?,
        val potential50: Double?,
        val confidence: String?,
        val source: String?,
        val date: String
    )

    companion object {
        private const val TAG = "EnquiryViewModel"
        const val MAX_TOTAL_PHOTOS = 8
    }
}
