package com.example.livestockfarm // Use your project's package name

import android.content.Context

class FarmSaveManager(context: Context) {
    private val prefs = context.getSharedPreferences("livestock_farm_v2", Context.MODE_PRIVATE)

    fun save(e: FarmEngine) {
        prefs.edit().apply {
            putLong("coins", e.coins); putLong("goods", e.goods); putLong("value", e.goodsValue)
            putLong("earned", e.earned); putLong("lifetime", e.lifetime); putLong("eggs", e.eggs); putLong("wh", e.warehouseLevel)
            putLong("pen", e.penLevel); putLong("market", e.marketLevel); putLong("last", e.lastSec)
            putInt("goal", e.goalIndex)
            e.animals.forEach { putLong("a_${it.id}", it.count) }
            e.workers.forEach { putLong("w_${it.id}", it.count) }
        }.apply()
    }

    fun load(e: FarmEngine) {
        if (!prefs.contains("coins")) return
        fun get(k: String, d: Long = 0L) = prefs.getLong(k, d).coerceAtLeast(0L)
        e.coins = get("coins"); e.goods = get("goods"); e.goodsValue = get("value")
        e.earned = get("earned"); e.lifetime = get("lifetime", e.earned); e.eggs = get("eggs"); e.warehouseLevel = get("wh")
        e.penLevel = get("pen"); e.marketLevel = get("market"); e.lastSec = get("last")
        e.goalIndex = prefs.getInt("goal", 0)
        e.animals.forEach { it.count = get("a_${it.id}", it.count) }
        e.workers.forEach { it.count = get("w_${it.id}") }
    }
}
