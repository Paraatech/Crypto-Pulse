package com.parastech.cryptopricetracker.network

import com.parastech.cryptopricetracker.model.CoinPaprikaOhlcv
import com.parastech.cryptopricetracker.model.CoinPaprikaTicker
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface CoinPaprikaApi {
    @GET("tickers")
    suspend fun getTickers(
        @Query("quotes") quotes: String = "USD",
        @Query("limit") limit: Int = 50
    ): List<CoinPaprikaTicker>

    @GET("coins/{id}/ohlcv/today")
    suspend fun getTodayOhlcv(
        @Path("id") id: String,
        @Query("quote") quote: String = "usd"
    ): List<CoinPaprikaOhlcv>
}
