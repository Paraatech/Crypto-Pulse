package com.parastech.cryptopricetracker.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitInstance {

    private const val BASE_URL =
        "https://api.coingecko.com/api/v3/"

    private const val PAPRIKA_BASE_URL =
        "https://api.coinpaprika.com/v1/"

    val api: CoinApi by lazy {

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CoinApi::class.java)
    }

    val paprikaApi: CoinPaprikaApi by lazy {
        Retrofit.Builder()
            .baseUrl(PAPRIKA_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CoinPaprikaApi::class.java)
    }
}