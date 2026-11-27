package com.parastech.cryptopricetracker

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.util.Log
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.parastech.cryptopricetracker.model.CoinPaprikaOhlcv
import com.parastech.cryptopricetracker.network.CoinPaprikaApi
import com.parastech.cryptopricetracker.network.RetrofitInstance
import com.parastech.cryptopricetracker.network.toApiErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class CryptoDetailActivity : AppCompatActivity() {

    private lateinit var coinId: String
    private lateinit var coinName: String
    private lateinit var coinSymbol: String
    private lateinit var coinProvider: String
    private lateinit var chart: PriceChartView
    private lateinit var chartStatus: TextView
    private lateinit var priceValue: TextView
    private lateinit var favoriteButton: TextView
    private var selectedDays = 1
    private var chartJob: Job? = null
    private val periodButtons = mutableMapOf<Int, TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        coinId = intent.getStringExtra(EXTRA_ID) ?: run {
            finish()
            return
        }

        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val symbol = intent.getStringExtra(EXTRA_SYMBOL).orEmpty().uppercase(Locale.US)
        coinName = name
        coinSymbol = symbol
        coinProvider = intent.getStringExtra(EXTRA_PROVIDER) ?: "coingecko"
        val imageUrl = intent.getStringExtra(EXTRA_IMAGE).orEmpty()
        val price = intent.getDoubleExtra(EXTRA_PRICE, 0.0)
        val change = intent.getDoubleExtra(EXTRA_CHANGE, 0.0)

        val scroll = ScrollView(this).apply {
            setBackgroundResource(R.drawable.app_background)
            isFillViewport = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)

        val toolbar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        toolbar.addView(text("‹", 34, R.color.text_primary).apply {
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
            contentDescription = "Go back"
        }, LinearLayout.LayoutParams(dp(42), dp(48)))
        toolbar.addView(text("ASSET ANALYSIS", 12, R.color.text_secondary, true).apply {
            letterSpacing = 0.12f
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        favoriteButton = text("", 24, R.color.accent_bright).apply {
            gravity = Gravity.CENTER
            setOnClickListener { toggleFavorite() }
            contentDescription = "Toggle watchlist"
        }
        toolbar.addView(favoriteButton, LinearLayout.LayoutParams(dp(44), dp(48)))
        content.addView(toolbar)

        val identity = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(18), 0, dp(10))
        }
        val coinImage = ImageView(this).apply {
            contentDescription = "$name logo"
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        Glide.with(this).load(imageUrl).into(coinImage)
        identity.addView(coinImage, LinearLayout.LayoutParams(dp(54), dp(54)))
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        labels.addView(text(name, 22, R.color.text_primary, true))
        labels.addView(text(symbol, 13, R.color.text_secondary).apply {
            setPadding(0, dp(3), 0, 0)
        })
        identity.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(identity)

        priceValue = text(formatPrice(price), 32, R.color.text_primary, true)
        content.addView(priceValue)
        content.addView(text(
            "${if (change >= 0) "+" else ""}${String.format(Locale.US, "%.2f%%", change)}  ·  24h",
            14,
            if (change >= 0) R.color.positive else R.color.negative,
            true
        ).apply { setPadding(0, dp(5), 0, dp(18)) })

        val chartPanel = panel()
        chartPanel.addView(text("PRICE PERFORMANCE", 11, R.color.text_secondary, true).apply {
            letterSpacing = 0.1f
        })
        chartStatus = text("Loading historical prices...", 12, R.color.text_secondary)
        chartStatus.setPadding(0, dp(7), 0, 0)
        chartPanel.addView(chartStatus)
        chart = PriceChartView(this).apply {
            lineColor = ContextCompat.getColor(
                this@CryptoDetailActivity,
                if (change >= 0) R.color.positive else R.color.negative
            )
        }
        chartPanel.addView(chart, LinearLayout.LayoutParams(-1, dp(205)))
        val periods = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        listOf(1 to "1D", 7 to "7D", 30 to "30D", 90 to "90D").forEach { (days, label) ->
            val button = text(label, 12, R.color.text_secondary, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener { loadChart(days) }
            }
            periodButtons[days] = button
            periods.addView(button, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        chartPanel.addView(periods)
        content.addView(chartPanel, marginParams(top = 4))

        content.addView(text("Market statistics", 18, R.color.text_primary, true).apply {
            setPadding(0, dp(24), 0, dp(12))
        })
        val marketCap = intent.getDoubleExtra(EXTRA_MARKET_CAP, 0.0)
        val volume = intent.getDoubleExtra(EXTRA_VOLUME, 0.0)
        val high = intent.getDoubleExtra(EXTRA_HIGH, 0.0)
        val low = intent.getDoubleExtra(EXTRA_LOW, 0.0)
        val rank = intent.getIntExtra(EXTRA_RANK, 0)
        val metrics = listOf(
            "Market cap" to formatCompact(marketCap),
            "24h volume" to formatCompact(volume),
            "24h high" to formatPrice(high),
            "24h low" to formatPrice(low),
            "Market rank" to if (rank > 0) "#$rank" else "—"
        )
        metrics.chunked(2).forEach { row ->
            val rowView = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { (label, value) ->
                val cell = panel().apply {
                    addView(text(label, 11, R.color.text_secondary))
                    addView(text(value, 15, R.color.text_primary, true).apply {
                        setPadding(0, dp(7), 0, 0)
                    })
                }
                rowView.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginEnd = dp(8)
                })
            }
            if (row.size == 1) rowView.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            content.addView(rowView, marginParams(bottom = 9))
        }

        updateFavoriteIcon()
        loadChart(selectedDays)
    }

    private fun loadChart(days: Int) {
        selectedDays = days
        periodButtons.forEach { (period, button) ->
            val selected = period == days
            button.setTextColor(ContextCompat.getColor(
                this,
                if (selected) R.color.accent_bright else R.color.text_secondary
            ))
            button.setBackgroundResource(if (selected) R.drawable.filter_selected else 0)
        }
        chartStatus.text = "Loading historical prices..."
        chartJob?.cancel()
        chartJob = lifecycleScope.launch {
            try {
                if (coinProvider == "coinpaprika") {
                    val candle = loadPaprikaCandle(RetrofitInstance.paprikaApi)
                    showDailyCandle(candle, days, "CoinPaprika")
                } else {
                    try {
                        val response = RetrofitInstance.api.getMarketChart(coinId, "usd", days)
                        val points = response.prices.mapNotNull { it.getOrNull(1) }.filter { it.isFinite() }
                        chart.setPrices(points)
                        chartStatus.text = if (points.isEmpty()) {
                            "No historical data available"
                        } else {
                            "${points.size} price points  ·  ${if (days == 1) "24 hours" else "$days days"}"
                        }
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        Log.w("CryptoDetailActivity", "CoinGecko chart unavailable; trying CoinPaprika", exception)
                        val candle = loadPaprikaCandle(RetrofitInstance.paprikaApi)
                        showDailyCandle(candle, days, "CoinGecko unavailable")
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                chart.setPrices(emptyList())
                Log.e("CryptoDetailActivity", "Failed to load $days-day chart for $coinId", exception)
                chartStatus.text = exception.toApiErrorMessage("chart data")
            }
        }

    }

    private suspend fun loadPaprikaCandle(api: CoinPaprikaApi): CoinPaprikaOhlcv {
        val paprikaId = if (coinProvider == "coinpaprika") {
            coinId
        } else {
            api.getTickers().firstOrNull {
                it.symbol.equals(coinSymbol, ignoreCase = true) &&
                    it.name.equals(coinName, ignoreCase = true)
            }?.id ?: throw IllegalStateException("No matching CoinPaprika chart is available")
        }
        return api.getTodayOhlcv(paprikaId).firstOrNull()
            ?: throw IllegalStateException("No daily market candle is available")
    }

    private fun showDailyCandle(candle: CoinPaprikaOhlcv, days: Int, source: String) {
        val open = candle.open?.takeIf { it.isFinite() } ?: 0.0
        val high = candle.high?.takeIf { it.isFinite() } ?: 0.0
        val low = candle.low?.takeIf { it.isFinite() } ?: 0.0
        val close = candle.close?.takeIf { it.isFinite() } ?: 0.0
        if (listOf(open, high, low, close).any { it <= 0.0 } || high < low) {
            throw IllegalStateException("The backup provider returned an invalid daily candle")
        }
        chart.setOhlc(open, high, low, close)
        chartStatus.text =
            "$source · today's OHLC candle${if (days > 1) " (multi-day history unavailable)" else ""}"
    }

    private fun toggleFavorite() {
        val preferences = getSharedPreferences("crypto_preferences", Context.MODE_PRIVATE)
        val favorites = preferences.getStringSet("watchlist", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (!favorites.add(coinId)) favorites.remove(coinId)
        preferences.edit().putStringSet("watchlist", favorites).apply()
        updateFavoriteIcon()
    }

    private fun updateFavoriteIcon() {
        val favorites = getSharedPreferences("crypto_preferences", Context.MODE_PRIVATE)
            .getStringSet("watchlist", emptySet())
        val favorite = coinId in (favorites ?: emptySet())
        favoriteButton.text = if (favorite) "★" else "☆"
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(14))
        setBackgroundResource(R.drawable.glass_panel)
    }

    private fun text(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(ContextCompat.getColor(this@CryptoDetailActivity, color))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun marginParams(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply {
            if (top > 0) topMargin = dp(top)
            if (bottom > 0) bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun formatPrice(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return "—"
        return NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = when {
                value >= 1.0 -> 2
                value >= 0.01 -> 4
                else -> 8
            }
            minimumFractionDigits = if (value >= 1.0) 2 else 2
        }.format(value)
    }

    private fun formatCompact(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return "—"
        val suffix = when {
            value >= 1_000_000_000_000 -> "T"
            value >= 1_000_000_000 -> "B"
            value >= 1_000_000 -> "M"
            value >= 1_000 -> "K"
            else -> ""
        }
        val divisor = when (suffix) {
            "T" -> 1_000_000_000_000.0
            "B" -> 1_000_000_000.0
            "M" -> 1_000_000.0
            "K" -> 1_000.0
            else -> 1.0
        }
        return "$${String.format(Locale.US, "%.2f", value / divisor)}$suffix"
    }

    companion object {
        const val EXTRA_ID = "coin_id"
        const val EXTRA_NAME = "coin_name"
        const val EXTRA_SYMBOL = "coin_symbol"
        const val EXTRA_IMAGE = "coin_image"
        const val EXTRA_PROVIDER = "coin_provider"
        const val EXTRA_PRICE = "coin_price"
        const val EXTRA_CHANGE = "coin_change"
        const val EXTRA_MARKET_CAP = "coin_market_cap"
        const val EXTRA_VOLUME = "coin_volume"
        const val EXTRA_HIGH = "coin_high"
        const val EXTRA_LOW = "coin_low"
        const val EXTRA_RANK = "coin_rank"
    }
}
