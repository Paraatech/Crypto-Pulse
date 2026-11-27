package com.parastech.cryptopricetracker.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.parastech.cryptopricetracker.R
import com.parastech.cryptopricetracker.model.Coin
import java.text.NumberFormat
import java.util.Locale

class CoinAdapter(
    private var coins: List<Coin>,
    private val isFavorite: (String) -> Boolean,
    private val onCoinClick: (Coin) -> Unit,
    private val onFavoriteClick: (Coin) -> Unit
) : RecyclerView.Adapter<CoinAdapter.CoinViewHolder>() {

    class CoinViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        val coinImage: ImageView = itemView.findViewById(R.id.coinImage)
        val coinName: TextView = itemView.findViewById(R.id.coinName)
        val coinSymbol: TextView = itemView.findViewById(R.id.coinSymbol)
        val coinPrice: TextView = itemView.findViewById(R.id.coinPrice)
        val coinChange: TextView = itemView.findViewById(R.id.coinChange)
        val coinRank: TextView = itemView.findViewById(R.id.coinRank)
        val favoriteButton: TextView = itemView.findViewById(R.id.favoriteButton)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): CoinViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_coin, parent, false)

        return CoinViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: CoinViewHolder,
        position: Int
    ) {

        val coin = coins[position]

        holder.coinName.text = coin.name
        holder.coinSymbol.text = coin.symbol.uppercase()
        holder.coinRank.text = coin.marketCapRank?.let { "#$it" } ?: "•"

        holder.coinPrice.text = NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = if (coin.currentPrice >= 1.0) 2 else 2
            maximumFractionDigits = when {
                coin.currentPrice >= 1.0 -> 2
                coin.currentPrice >= 0.01 -> 4
                else -> 8
            }
        }.format(coin.currentPrice)

        val change = coin.priceChangePercentage24h

        if (change != null) {

            holder.coinChange.text =
                String.format(Locale.US, "%+.2f%%", change)

            when {
                change > 0 -> {
                    holder.coinChange.setTextColor(
                        ContextCompat.getColor(holder.itemView.context, R.color.positive)
                    )
                    holder.coinChange.backgroundTintList = ContextCompat.getColorStateList(
                        holder.itemView.context, R.color.positive_light
                    )
                }

                change < 0 -> {
                    holder.coinChange.setTextColor(
                        ContextCompat.getColor(holder.itemView.context, R.color.negative)
                    )
                    holder.coinChange.backgroundTintList = ContextCompat.getColorStateList(
                        holder.itemView.context, R.color.negative_light
                    )
                }

                else -> {
                    holder.coinChange.setTextColor(
                        ContextCompat.getColor(holder.itemView.context, R.color.text_tertiary)
                    )
                    holder.coinChange.backgroundTintList = null
                }
            }

        } else {

            holder.coinChange.text = "N/A"
            holder.coinChange.setTextColor(
                ContextCompat.getColor(holder.itemView.context, R.color.text_tertiary)
            )
            holder.coinChange.backgroundTintList = null
        }

        val favorite = isFavorite(coin.id)
        holder.favoriteButton.text = if (favorite) "★" else "☆"
        holder.favoriteButton.setTextColor(
            ContextCompat.getColor(
                holder.itemView.context,
                if (favorite) R.color.accent_bright else R.color.text_secondary
            )
        )
        holder.favoriteButton.setOnClickListener { onFavoriteClick(coin) }
        holder.itemView.setOnClickListener { onCoinClick(coin) }

        Glide.with(holder.itemView.context)
            .load(coin.image)
            .into(holder.coinImage)
    }

    override fun getItemCount(): Int {
        return coins.size
    }

    fun updateCoins(newCoins: List<Coin>) {
        coins = newCoins
        notifyDataSetChanged()
    }
}