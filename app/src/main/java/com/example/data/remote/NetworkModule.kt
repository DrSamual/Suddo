package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    private const val OFF_BASE_URL = "https://world.openfoodfacts.org/"
    private const val UPC_ITEM_DB_BASE_URL = "https://api.upcitemdb.com/"
    private const val WIKIPEDIA_BASE_URL = "https://en.wikipedia.org/"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    val openFoodFactsApi: OpenFoodFactsApi = Retrofit.Builder()
        .baseUrl(OFF_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenFoodFactsApi::class.java)

    val upcItemDbApi: UpcItemDbApi = Retrofit.Builder()
        .baseUrl(UPC_ITEM_DB_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(UpcItemDbApi::class.java)

    val wikipediaSearchApi: WikipediaSearchApi = Retrofit.Builder()
        .baseUrl(WIKIPEDIA_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(WikipediaSearchApi::class.java)
}
