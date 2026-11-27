package com.parastech.cryptopricetracker.network

import com.parastech.cryptopricetracker.model.Coin
import com.parastech.cryptopricetracker.model.MarketChart
import retrofit2.http.GET
import retrofit2.http.Query

interface CoinApi {

    @GET("coins/markets")
    suspend fun getCoins(
        @Query("vs_currency") vsCurrency: String,
        @Query("order") order: String,
        @Query("per_page") perPage: Int,
        @Query("page") page: Int
    ): List<Coin>

    @GET("coins/{id}/market_chart")
    suspend fun getMarketChart(
        @retrofit2.http.Path("id") id: String,
        @Query("vs_currency") vsCurrency: String,
        @Query("days") days: Int
    ): MarketChart
}