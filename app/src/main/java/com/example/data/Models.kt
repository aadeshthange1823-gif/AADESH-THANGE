package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EnquiryStatus(val label: String) {
    PENDING("Pending"),
    UNDER_REVIEW("Under Review"),
    MANUAL_VALUATION_REQUIRED("Manual Valuation Required"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun safeFrom(raw: String?): EnquiryStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExistingLoanStatus(val label: String) {
    NOT_SPECIFIED("Not Specified"),
    YES("Yes"),
    NO("No");

    companion object {
        fun safeFrom(raw: String?): ExistingLoanStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_SPECIFIED
    }
}

enum class ValuationStatus(val label: String) {
    NOT_REQUESTED("Not Requested"),
    MANUAL_REQUIRED("Manual Valuation Required"),
    VERIFIED_ADMIN("Verified by Admin"),
    LIVE_API("Live Market Data");

    companion object {
        fun safeFrom(raw: String?): ValuationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_REQUESTED
    }
}

enum class PhotoSlot(val title: String, val helper: String, val allowMultiple: Boolean = false) {
    FRONT("Front View", "Clear shot of grille, bumper & registration angle"),
    REAR("Rear View", "Tail lights, boot & rear body condition"),
    SIDE("Left / Right Side View", "Full side profile showing panels & tyres"),
    ODOMETER("Odometer Photo", "Dashboard cluster with legible km reading"),
    ADDITIONAL("Additional Photos", "Interior, engine bay, dents or RC/docs", allowMultiple = true);

    companion object {
        fun safeFrom(raw: String?): PhotoSlot =
            entries.firstOrNull { it.name == raw } ?: ADDITIONAL
    }
}

@Keep
@IgnoreExtraProperties
data class VehicleEnquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referenceCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String? = null,
    val customerCity: String? = null,
    val financeType: String = "Used Vehicle Finance",
    val vehicleSummary: String? = null,
    val notes: String? = null,
    val status: String = EnquiryStatus.PENDING.name,
    val valuationIncluded: Boolean = false,
    val existingLoanStatus: String = ExistingLoanStatus.NOT_SPECIFIED.name,
    val existingLoanAmount: Double? = null,
    val existingLenderName: String? = null,
    val manufacturingYear: Int? = null,
    val kilometresDriven: Int? = null,
    val customerCondition: String? = null,
    val aiBrand: String? = null,
    val aiModel: String? = null,
    val aiVariant: String? = null,
    val aiCondition: String? = null,
    val aiOdometerReading: String? = null,
    val aiConfidence: String? = null,
    val aiNotes: String? = null,
    val valuationDate: String = "",
    val valuationStatus: String = ValuationStatus.NOT_REQUESTED.name,
    val estimatedMarketValue: Double? = null,
    val estimatedPriceMin: Double? = null,
    val estimatedPriceMax: Double? = null,
    val potentialFinanceAmount50: Double? = null,
    val valuationConfidence: String? = null,
    val valuationDataSource: String? = null,
    val photoCount: Int = 0,
    val adminRemarks: String? = null,
    val reviewedByEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EnquiryPhoto(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val slot: String = PhotoSlot.FRONT.name,
    val label: String = "",
    val mimeType: String = "image/jpeg",
    val thumbnailBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class LocalCapturedPhoto(
    val localId: String,
    val slot: PhotoSlot,
    val label: String,
    val filePath: String,
    val mimeType: String = "image/jpeg"
)

data class AiVehicleIdentificationResult(
    val brand: String,
    val model: String,
    val variant: String,
    val approximateCondition: String,
    val visibleOdometerReading: String,
    val confidence: String,
    val inspectionNotes: String
)

sealed interface MarketValuationResult {
    data class Verified(
        val estimatedMarketValue: Double,
        val priceRangeMin: Double,
        val priceRangeMax: Double,
        val valuationDate: String,
        val condition: String,
        val confidence: String,
        val dataSource: String
    ) : MarketValuationResult

    data class ManualRequired(
        val valuationDate: String,
        val condition: String,
        val confidence: String,
        val dataSource: String,
        val reason: String
    ) : MarketValuationResult
}

/**
 * Clean seam for connecting a licensed live vehicle market-price provider API
 * (e.g., OBV / IBB / CarInfo). Never invents or fabricates live market prices.
 */
interface MarketValuationProvider {
    suspend fun fetchLiveValuation(
        brand: String,
        model: String,
        variant: String?,
        manufacturingYear: Int?,
        kilometresDriven: Int?,
        condition: String?,
        valuationDate: String
    ): MarketValuationResult
}

class DefaultMarketValuationProvider : MarketValuationProvider {
    override suspend fun fetchLiveValuation(
        brand: String,
        model: String,
        variant: String?,
        manufacturingYear: Int?,
        kilometresDriven: Int?,
        condition: String?,
        valuationDate: String
    ): MarketValuationResult {
        return MarketValuationResult.ManualRequired(
            valuationDate = valuationDate,
            condition = condition?.ifBlank { "Pending Inspection" } ?: "Pending Inspection",
            confidence = "Manual Required",
            dataSource = "Live market-price API not connected — Manual Valuation Required",
            reason = "No verified live market-price feed is configured in this app build. Prices are never fabricated; Seagull Enterprise's authorized team will complete manual market valuation."
        )
    }
}
