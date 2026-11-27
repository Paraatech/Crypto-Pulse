package com.parastech.cryptopricetracker

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.parastech.cryptopricetracker.adapter.CoinAdapter
import com.parastech.cryptopricetracker.model.Coin
import com.parastech.cryptopricetracker.viewmodel.CoinViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var coinAdapter: CoinAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var errorContainer: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var loadingContainer: LinearLayout
    private lateinit var searchEditText: EditText
    private lateinit var emptyState: TextView
    private lateinit var assetCount: TextView
    private lateinit var marketPulse: TextView
    private val filterViews = mutableMapOf<CoinViewModel.CoinFilter, TextView>()

    private val viewModel: CoinViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, bars.top, view.paddingRight, bars.bottom)
            insets
        }

        recyclerView = findViewById(R.id.coinRecyclerView)
        errorContainer = findViewById(R.id.errorContainer)
        errorText = findViewById(R.id.errorText)
        loadingContainer = findViewById(R.id.loadingContainer)
        searchEditText = findViewById(R.id.searchEditText)
        emptyState = findViewById(R.id.emptyState)
        assetCount = findViewById(R.id.assetCount)
        marketPulse = findViewById(R.id.marketPulse)

        setupRecyclerView()
        setupSearch()
        setupFilters()
        findViewById<TextView>(R.id.refreshButton).setOnClickListener { viewModel.loadCoins(this) }
        findViewById<TextView>(R.id.retryButton).setOnClickListener { viewModel.loadCoins(this) }
        observeViewModel()
        viewModel.loadFavorites(this)
        viewModel.loadCoins(this)
    }

    override fun onResume() {
        super.onResume()
        if (::coinAdapter.isInitialized) {
            viewModel.loadFavorites(this)
            coinAdapter.notifyDataSetChanged()
        }
    }

    private fun setupRecyclerView() {
        coinAdapter = CoinAdapter(
            emptyList(),
            isFavorite = viewModel::isFavorite,
            onCoinClick = ::openCoin,
            onFavoriteClick = { coin ->
                viewModel.toggleFavorite(this, coin.id)
                coinAdapter.notifyDataSetChanged()
            }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = coinAdapter
    }

    private fun setupSearch() {
        searchEditText.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.searchCoins(s.toString())
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
    }

    private fun setupFilters() {
        filterViews[CoinViewModel.CoinFilter.ALL] = findViewById(R.id.filterAll)
        filterViews[CoinViewModel.CoinFilter.GAINERS] = findViewById(R.id.filterGainers)
        filterViews[CoinViewModel.CoinFilter.LOSERS] = findViewById(R.id.filterLosers)
        filterViews[CoinViewModel.CoinFilter.WATCHLIST] = findViewById(R.id.filterWatchlist)
        filterViews.forEach { (filter, view) ->
            view.setOnClickListener {
                viewModel.setFilter(filter)
                updateSelectedFilter(filter)
            }
        }
        updateSelectedFilter(CoinViewModel.CoinFilter.ALL)
    }

    private fun updateSelectedFilter(selected: CoinViewModel.CoinFilter) {
        filterViews.forEach { (filter, view) ->
            view.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (filter == selected) R.color.text_primary else R.color.text_secondary
                )
            )
            view.setBackgroundResource(
                if (filter == selected) R.drawable.filter_selected else R.drawable.glass_panel
            )
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.coins.collectLatest { coins ->
                coinAdapter.updateCoins(coins)
                loadingContainer.visibility =
                    if (coins.isEmpty() && viewModel.isLoading.value) View.VISIBLE else View.GONE
                emptyState.visibility = if (coins.isEmpty()) View.VISIBLE else View.GONE
                assetCount.text = "${coins.size} assets"
                findViewById<TextView>(R.id.marketSub).text =
                    if (coins.firstOrNull()?.provider == "coinpaprika") {
                        "CoinPaprika backup feed · USD"
                    } else {
                        "Live prices · USD"
                    }
                updateMarketPulse(coins)
            }
        }
        lifecycleScope.launch {
            viewModel.isLoading.collectLatest { loading ->
                loadingContainer.visibility =
                    if (loading && coinAdapter.itemCount == 0) View.VISIBLE else View.GONE
            }
        }
        lifecycleScope.launch {
            viewModel.error.collectLatest { error ->
                errorContainer.visibility = if (error == null) View.GONE else View.VISIBLE
                if (error != null) errorText.text = error
            }
        }
    }

    private fun updateMarketPulse(coins: List<Coin>) {
        val mover = coins.maxByOrNull { kotlin.math.abs(it.priceChangePercentage24h ?: 0.0) }
        marketPulse.text = mover?.let {
            val change = it.priceChangePercentage24h ?: 0.0
            "${it.name} ${if (change >= 0) "up" else "down"} ${String.format(Locale.US, "%.2f%%", kotlin.math.abs(change))} today"
        } ?: "Your watchlist is ready"
    }

    private fun openCoin(coin: Coin) {
        startActivity(Intent(this, CryptoDetailActivity::class.java).apply {
            putExtra(CryptoDetailActivity.EXTRA_ID, coin.id)
            putExtra(CryptoDetailActivity.EXTRA_NAME, coin.name)
            putExtra(CryptoDetailActivity.EXTRA_SYMBOL, coin.symbol)
            putExtra(CryptoDetailActivity.EXTRA_IMAGE, coin.image)
            putExtra(CryptoDetailActivity.EXTRA_PROVIDER, coin.provider)
            putExtra(CryptoDetailActivity.EXTRA_PRICE, coin.currentPrice)
            putExtra(CryptoDetailActivity.EXTRA_CHANGE, coin.priceChangePercentage24h ?: 0.0)
            putExtra(CryptoDetailActivity.EXTRA_MARKET_CAP, coin.marketCap ?: 0.0)
            putExtra(CryptoDetailActivity.EXTRA_VOLUME, coin.totalVolume ?: 0.0)
            putExtra(CryptoDetailActivity.EXTRA_HIGH, coin.high24h ?: 0.0)
            putExtra(CryptoDetailActivity.EXTRA_LOW, coin.low24h ?: 0.0)
            putExtra(CryptoDetailActivity.EXTRA_RANK, coin.marketCapRank ?: 0)
        })
    }
}
