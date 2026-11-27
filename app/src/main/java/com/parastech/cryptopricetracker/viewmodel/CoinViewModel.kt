package com.parastech.cryptopricetracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.parastech.cryptopricetracker.model.Coin
import com.parastech.cryptopricetracker.network.toApiErrorMessage
import com.parastech.cryptopricetracker.network.RetrofitInstance
import com.parastech.cryptopricetracker.repository.CoinRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import android.content.Context
import androidx.core.content.edit

class CoinViewModel : ViewModel() {

    private val repository =
        CoinRepository(RetrofitInstance.api, RetrofitInstance.paprikaApi)

    private val _allCoins = MutableStateFlow<List<Coin>>(emptyList())
    
    private val _coins = MutableStateFlow<List<Coin>>(emptyList())
    val coins: StateFlow<List<Coin>> = _coins

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private var searchQuery = ""
    private var selectedFilter = CoinFilter.ALL
    private var favorites = emptySet<String>()

    enum class CoinFilter { ALL, GAINERS, LOSERS, WATCHLIST }

    fun loadFavorites(context: Context) {
        favorites = context.getSharedPreferences("crypto_preferences", Context.MODE_PRIVATE)
            .getStringSet("watchlist", emptySet())
            ?.toSet()
            ?: emptySet()
        applyFilters()
    }

    fun isFavorite(coinId: String): Boolean = coinId in favorites

    fun toggleFavorite(context: Context, coinId: String): Boolean {
        favorites = if (coinId in favorites) favorites - coinId else favorites + coinId
        context.getSharedPreferences("crypto_preferences", Context.MODE_PRIVATE).edit {
            putStringSet("watchlist", favorites)
        }
        applyFilters()
        return coinId in favorites
    }

    fun loadCoins(context: Context) {
        if (_isLoading.value) return
        val preferences = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        if (_allCoins.value.isEmpty()) {
            val cached = preferences.getString(CACHED_COINS_KEY, null)
            if (!cached.isNullOrBlank()) {
                try {
                    val coinListType = object : TypeToken<List<Coin>>() {}.type
                    _allCoins.value = Gson().fromJson(cached, coinListType) ?: emptyList()
                    applyFilters()
                } catch (exception: Exception) {
                    Log.w(TAG, "Ignoring invalid cached market data", exception)
                }
            }
        }

        viewModelScope.launch {

            _isLoading.value = true
            _error.value = null

            try {

                val result = repository.getCoins()
                _allCoins.value = result
                applyFilters()
                preferences.edit {
                    putString(CACHED_COINS_KEY, Gson().toJson(result))
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load cryptocurrency prices", e)
                _error.value = e.toApiErrorMessage("cryptocurrency prices", "CoinPaprika")

            } finally {

                _isLoading.value = false
            }
        }
    }

    fun searchCoins(query: String) {
        searchQuery = query
        applyFilters()
    }

    fun setFilter(filter: CoinFilter) {
        selectedFilter = filter
        applyFilters()
    }

    private fun applyFilters() {
        val matching = _allCoins.value.filter { coin ->
            (searchQuery.isBlank() ||
                coin.name.contains(searchQuery, ignoreCase = true) ||
                coin.symbol.contains(searchQuery, ignoreCase = true)) &&
                when (selectedFilter) {
                    CoinFilter.ALL -> true
                    CoinFilter.GAINERS -> (coin.priceChangePercentage24h ?: 0.0) > 0.0
                    CoinFilter.LOSERS -> (coin.priceChangePercentage24h ?: 0.0) < 0.0
                    CoinFilter.WATCHLIST -> coin.id in favorites
                }
        }
        _coins.value = when (selectedFilter) {
            CoinFilter.GAINERS -> matching.sortedByDescending { it.priceChangePercentage24h ?: 0.0 }
            CoinFilter.LOSERS -> matching.sortedBy { it.priceChangePercentage24h ?: 0.0 }
            else -> matching
        }
    }

    companion object {
        private const val TAG = "CoinViewModel"
        private const val PREFERENCES_NAME = "crypto_preferences"
        private const val CACHED_COINS_KEY = "cached_market_coins"
    }
}