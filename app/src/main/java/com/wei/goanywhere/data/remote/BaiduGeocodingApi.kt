package com.wei.goanywhere.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

@Serializable
data class ReverseGeocodingResponse(
    @SerialName("status") val status: Int = -1,
    @SerialName("message") val message: String? = null,
    @SerialName("result") val result: ReverseGeocodingResult? = null
)

@Serializable
data class ReverseGeocodingResult(
    @SerialName("formatted_address") val formattedAddress: String = ""
)

interface BaiduGeocodingApi {
    @GET("reverse_geocoding/v3/")
    suspend fun reverseGeocode(
        @Query("ak") ak: String,
        @Query("output") output: String = "json",
        @Query("coordtype") coordType: String = "bd09ll",
        @Query("location") location: String,
        @Query("mcode") mcode: String
    ): ReverseGeocodingResponse
}
