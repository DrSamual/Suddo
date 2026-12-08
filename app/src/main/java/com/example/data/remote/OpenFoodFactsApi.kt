package com.example.data.remote

import com.example.data.model.OpenFoodFactsResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path

interface OpenFoodFactsApi {

    @Headers("User-Agent: ShuddhoProductScanner/1.0 (Android; contact: abdullahgalib0@gmail.com)")
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProductByBarcode(
        @Path("barcode") barcode: String
    ): Response<OpenFoodFactsResponse>
}
