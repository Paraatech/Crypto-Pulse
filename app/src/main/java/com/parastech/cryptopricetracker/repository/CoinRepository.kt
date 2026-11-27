package com.parastech.cryptopricetracker.repository

import com.parastech.cryptopricetracker.model.Coin
import com.parastech.cryptopricetracker.network.CoinPaprikaApi
import com.parastech.cryptopricetracker.network.CoinApi
import android.util.Log
import kotlinx.coroutines.CancellationException

class CoinRepository(
    private val api: CoinApi,
    private val paprikaApi: CoinPaprikaApi
) {

    suspend fun getCoins(): List<Coin> {
        return try {
            api.getCoins(
                vsCurrency = "usd",
                order = "market_cap_desc",
                perPage = 50,
                page = 1
            ).map { it.copy(provider = PROVIDER_COINGECKO) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.w(TAG, "CoinGecko unavailable; switching to CoinPaprika", exception)
            try {
                paprikaApi.getTickers().mapNotNull { ticker ->
                    val quote = ticker.quotes["USD"] ?: return@mapNotNull null
                    val price = quote.price?.takeIf { it.isFinite() } ?: return@mapNotNull null
                    Coin(
                        id = ticker.id,
                        name = ticker.name,
                        symbol = ticker.symbol,
                        image = "",
                        currentPrice = price,
                        priceChangePercentage24h = quote.percent_change_24h,
                        marketCap = quote.market_cap,
                        totalVolume = quote.volume_24h,
                        marketCapRank = ticker.rank,
                        provider = PROVIDER_COINPAPRIKA
                    )
                }.also { coins ->
                    if (coins.isEmpty()) error("CoinPaprika returned no usable coin prices")
                }
            } catch (fallbackException: CancellationException) {
                throw fallbackException
            } catch (fallbackException: Exception) {
                Log.e(TAG, "CoinPaprika fallback failed", fallbackException)
                throw fallbackException
            }
        }
    }

    companion object {
        const val PROVIDER_COINGECKO = "coingecko"
        const val PROVIDER_COINPAPRIKA = "coinpaprika"
        private const val TAG = "CoinRepository"
    }
}