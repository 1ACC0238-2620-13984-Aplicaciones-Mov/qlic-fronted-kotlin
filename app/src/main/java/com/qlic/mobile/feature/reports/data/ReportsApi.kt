package com.qlic.mobile.feature.reports.data

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Body
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ReportsApi {
    @GET("api/v1/consumption/reports/period")
    suspend fun getPeriod(
        @Query("from") from: String,
        @Query("to") to: String,
    ): Response<PeriodReportDto>

    @GET("api/v1/consumption/reports/comparison")
    suspend fun getComparison(
        @Query("from") from: String,
        @Query("to") to: String,
    ): Response<PeriodComparisonDto>

    @GET("api/v1/consumption/tariff")
    suspend fun getTariff(): Response<TariffDto>

    @PUT("api/v1/consumption/tariff")
    suspend fun updateTariff(@Body request: UpdateTariffRequest): Response<TariffDto>

    @GET("api/v1/consumption/goals/{month}")
    suspend fun getGoal(@Path("month") month: String): Response<SustainabilityGoalDto>

    @PUT("api/v1/consumption/goals/{month}")
    suspend fun updateGoal(
        @Path("month") month: String,
        @Body request: UpdateGoalRequest,
    ): Response<SustainabilityGoalDto>
}

data class TariffDto(
    @SerializedName("category") val category: String,
    @SerializedName("pricePerCubicMeter") val pricePerCubicMeter: BigDecimal,
    @SerializedName("custom") val custom: Boolean,
)

data class UpdateTariffRequest(
    @SerializedName("category") val category: String,
    @SerializedName("customPricePerCubicMeter") val customPricePerCubicMeter: BigDecimal? = null,
)

data class SustainabilityGoalDto(
    @SerializedName("month") val month: String,
    @SerializedName("reductionPercentage") val reductionPercentage: Int,
    @SerializedName("baselineLiters") val baselineLiters: BigDecimal,
    @SerializedName("targetLiters") val targetLiters: BigDecimal,
    @SerializedName("consumedLiters") val consumedLiters: BigDecimal,
    @SerializedName("targetUsedPercentage") val targetUsedPercentage: BigDecimal,
    @SerializedName("monthElapsedPercentage") val monthElapsedPercentage: BigDecimal,
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
)

data class UpdateGoalRequest(
    @SerializedName("reductionPercentage") val reductionPercentage: Int,
)

data class PeriodReportDto(
    @SerializedName("from") val from: String,
    @SerializedName("to") val to: String,
    @SerializedName("hasData") val hasData: Boolean,
    @SerializedName("totalLiters") val totalLiters: BigDecimal,
    @SerializedName("estimatedCost") val estimatedCost: ReportCostDto?,
    @SerializedName("byWaterPoint") val byWaterPoint: List<ReportWaterPointDto>,
)

data class ReportCostDto(
    @SerializedName("amount") val amount: BigDecimal,
    @SerializedName("currency") val currency: String,
)

data class ReportWaterPointDto(
    @SerializedName("waterPointName") val waterPointName: String?,
    @SerializedName("liters") val liters: BigDecimal,
)

data class PeriodComparisonDto(
    @SerializedName("currentFrom") val currentFrom: String,
    @SerializedName("currentTo") val currentTo: String,
    @SerializedName("currentLiters") val currentLiters: BigDecimal,
    @SerializedName("previousFrom") val previousFrom: String,
    @SerializedName("previousTo") val previousTo: String,
    @SerializedName("previousLiters") val previousLiters: BigDecimal,
    @SerializedName("comparable") val comparable: Boolean,
    @SerializedName("variationLiters") val variationLiters: BigDecimal?,
    @SerializedName("variationPercentage") val variationPercentage: BigDecimal?,
)
