package com.parastech.cryptopricetracker.model

data class MarketChart(
    val prices: List<List<Double>> = emptyList()
)
