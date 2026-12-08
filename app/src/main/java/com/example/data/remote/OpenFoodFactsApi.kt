package com.example.data.remote

import com.example.data.model.OpenFoodFactsResponse
import com.example.data.model.UpcItemDbResponse
import com.example.data.model.WikipediaSearchResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface OpenFoodFactsApi {

    @Headers("User-Agent: ShuddhoProductScanner/1.0 (Android; contact: abdullahgalib0@gmail.com)")
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProductByBarcode(
        @Path("barcode") barcode: String
    ): Response<OpenFoodFactsResponse>

    @Headers("User-Agent: ShuddhoProductScanner/1.0 (Android; contact: abdullahgalib0@gmail.com)")
    @GET
    suspend fun getProductFromUrl(
        @Url fullUrl: String
    ): Response<OpenFoodFactsResponse>
}

interface UpcItemDbApi {
    @Headers("User-Agent: ShuddhoProductScanner/1.0 (Android)")
    @GET("prod/trial/lookup")
    suspend fun lookupUpc(
        @Query("upc") barcode: String
    ): Response<UpcItemDbResponse>
}

interface WikipediaSearchApi {
    @Headers("User-Agent: ShuddhoProductScanner/1.0 (Android)")
    @GET("w/api.php?action=query&list=search&utf8=1&format=json&srlimit=3")
    suspend fun searchTopic(
        @Query("srsearch") query: String
    ): Response<WikipediaSearchResponse>
}
