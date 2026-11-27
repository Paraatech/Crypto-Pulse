package com.parastech.cryptopricetracker.network

import java.io.IOException
import retrofit2.HttpException

fun Throwable.toApiErrorMessage(
    dataName: String,
    provider: String = "market data provider"
): String = when (this) {
    is HttpException -> when (code()) {
        401, 403 -> "$provider denied access to $dataName. Please try again later."
        429 -> "$provider is rate-limiting requests. Wait a little, then tap retry."
        in 500..599 -> "$provider is temporarily unavailable. Please try again."
        else -> "Couldn't load $dataName (HTTP ${code()}). Please try again."
    }
    is IOException -> "Couldn't connect to $provider. Check your internet connection and retry."
    else -> "Couldn't load $dataName. Please try again."
}
