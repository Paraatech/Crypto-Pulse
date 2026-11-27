package com.parastech.cryptopricetracker.model

data class CoinPaprikaTicker(
    val id: String,
    val name: String,
    val symbol: String,
    val rank: Int?,
    val quotes: Map<String, CoinPaprikaQuote> = emptyMap()
)

data class CoinPaprikaQuote(
    val price: Double?,
    val volume_24h: Double?,
    val market_cap: Double?,
    val percent_change_24h: Double?,
    val percent_change_7d: Double?,
    val ath_date: String?,
    val percent_from_price_ath: Double?
)

data class CoinPaprikaOhlcv(
    val open: Double?,
    val high: Double?,
    val low: Double?,
    val close: Double?
)
