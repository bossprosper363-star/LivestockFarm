package com.example.livestockfarm // Use your project's package name

import androidx.compose.runtime.*
import kotlin.math.*

class Animal(val id: String, val icon: String, val name: String, val baseCost: Long,
             val goods: Long, val value: Long, val slots: Long, start: Long = 0L) {
    var count by mutableStateOf(start)
    // output doubles at 25, 50 and 100 owned
    val bonus get() = if (count >= 100) 8L else if (count >= 50) 4L else if (count >= 25) 2L else 1L
    val nextBonus get() = listOf(25L, 50L, 100L).firstOrNull { count < it }
}

class Worker(val id: String, val icon: String, val name: String, val effect: String, val baseCost: Long,
             val unlockAt: Long = 0L) {
    var count by mutableStateOf(0L)
}

class Goal(val text: String, val reward: Long, val done: (FarmEngine) -> Boolean)

class FarmEngine {
    val animals = listOf(
        Animal("chicken", "🐔", "Chicken", 150, 1, 1, 1, start = 2),
        Animal("duck", "🦆", "Duck", 1500, 2, 3, 1),
        Animal("goat", "🐐", "Goat", 12000, 3, 7, 1),
        Animal("sheep", "🐑", "Sheep", 90000, 4, 18, 1),
        Animal("pig", "🐖", "Pig", 660000, 5, 50, 2),
        Animal("cow", "🐄", "Cow", 4800000, 6, 150, 2),
        Animal("horse", "🐎", "Horse", 36000000, 7, 460, 2),
        Animal("ostrich", "🦤", "Ostrich", 270000000, 8, 1_500, 2)
    )
    val workers = listOf(
        Worker("hand", "🧑‍🌾", "Farmhand", "+8% production", 250),
        Worker("vet", "🩺", "Vet", "+10% goods value", 1_200, 1_000),
        Worker("seller", "🛒", "Seller", "Auto-sells 10 goods/sec", 500),
        Worker("marketer", "📣", "Marketer", "+6% sale price", 4_000, 5_000),
        Worker("foreman", "📋", "Foreman", "Animals 3% cheaper (max 30%)", 8_000, 15_000),
        Worker("feeder", "🥕", "Feeder", "+25% Work farm tap", 3_000, 8_000),
        Worker("guard", "🌙", "Night Guard", "+1 offline hour (max +8)", 10_000, 30_000),
        Worker("builder", "🔨", "Builder", "+2 pen slots", 25_000, 75_000),
        Worker("driver", "🚚", "Truck Driver", "Auto-sells 100 goods/sec", 60_000, 200_000),
        Worker("chef", "🧑‍🍳", "Chef", "+20% goods value", 300_000, 1_000_000),
        Worker("manager", "👔", "Manager", "+25% production", 2_000_000, 5_000_000)
    )
    val goals = listOf(
        Goal("Own 5 chickens", 200) { it.animals[0].count >= 5 },
        Goal("Hire a Seller", 300) { it.workers[2].count >= 1 },
        Goal("Buy your first goat", 800) { it.animals[2].count >= 1 },
        Goal("Upgrade the warehouse 3 times", 2_000) { it.warehouseLevel >= 3 },
        Goal("Earn 50,000 coins", 8_000) { it.earned >= 50_000 },
        Goal("Buy your first cow", 25_000) { it.animals[5].count >= 1 },
        Goal("Own 40 animals", 100_000) { g -> g.animals.sumOf { it.count } >= 40 },
        Goal("Buy an ostrich", 500_000) { it.animals[7].count >= 1 }
    )

    var coins by mutableStateOf(350L)
    var goods by mutableStateOf(0L)
    var goodsValue by mutableStateOf(0L) // real worth of the stored goods
    var earned by mutableStateOf(0L)     // sales since last prestige
    var eggs by mutableStateOf(0L)       // golden eggs, permanent bonus
    var warehouseLevel by mutableStateOf(0L)
    var penLevel by mutableStateOf(0L)
    var marketLevel by mutableStateOf(0L)
    var goalIndex by mutableStateOf(0)
    var rushLeft by mutableStateOf(0L)
    var lifetime by mutableStateOf(0L) // never resets, unlocks workers
    var lastSec = 0L

    val capacity get() = (80 * 1.6.pow(warehouseLevel.toDouble())).toLong() + 75 * warehouseLevel
    val maxSlots get() = 12 + 10 * penLevel + 2 * workers[7].count
    val usedSlots get() = animals.sumOf { it.count * it.slots }
    val boost get() = (1.0 + 0.08 * workers[0].count) * (1 + 0.25 * workers[10].count)
    val priceMult get() = (1 + 0.10 * marketLevel) * (1 + 0.06 * workers[3].count) *
        (1 + 0.10 * eggs) * (if (rushLeft > 0) 2.0 else 1.0)
    val goodsPerSec get() = (animals.sumOf { it.count * it.goods * it.bonus } * boost).toLong()
    val valuePerSec get() = animals.sumOf { it.count * it.goods * it.bonus * it.value } *
        boost * (1 + 0.10 * workers[1].count) * (1 + 0.20 * workers[9].count)
    val rank get() = listOf("Backyard", "Smallholder", "Rancher", "Farm Boss", "Tycoon")[
        when { earned < 5_000 -> 0; earned < 50_000 -> 1; earned < 500_000 -> 2
               earned < 5_000_000 -> 3; else -> 4 }]

    fun tick() {
        val made = goodsPerSec
        val total = goods + made
        if (total > 0) {
            val totalValue = goodsValue + valuePerSec.toLong()
            val sold = min(total, workers[2].count * 10 + workers[8].count * 100)
            val soldValue = (totalValue.toDouble() * sold / total).toLong()
            pay((soldValue * priceMult).toLong())
            val kept = min(total - sold, capacity)
            goodsValue = if (total > sold)
                ((totalValue - soldValue).toDouble() * kept / (total - sold)).toLong() else 0
            goods = kept
        }
        if (rushLeft > 0) rushLeft--
    }

    /** Runs the seconds that passed, live or offline (max 8 hours). Returns coins earned. */
    fun advance(now: Long): Long {
        val gap = if (lastSec == 0L) 0L else (now - lastSec).coerceIn(0L, 28_800L + 3_600L * min(8L, workers[6].count))
        lastSec = now
        if (gap > 5) rushLeft = 0
        val before = coins
        for (i in 0 until gap) tick()
        if (gap == 1L && rushLeft == 0L && (1..300).random() == 1) rushLeft = 30
        return coins - before
    }

    private fun pay(amount: Long) { coins += amount; earned += amount; lifetime += amount }

    fun sell() {
        pay((goodsValue * priceMult).toLong())
        goods = 0; goodsValue = 0
    }

    fun tapWork() = pay(max(2L, (valuePerSec * priceMult / 10 * (1 + 0.25 * workers[5].count)).toLong()))

    private fun scaled(base: Long, growth: Double, n: Long) = (base * growth.pow(n.toDouble())).toLong()

    fun animalCost(a: Animal, owned: Long = a.count) =
        (scaled(a.baseCost, 1.22, owned) * (1 - min(0.30, 0.03 * workers[4].count))).toLong()

    /** qty 0 means MAX */
    fun buyAnimal(a: Animal, qty: Int): String {
        val limit = if (qty == 0) 1000 else qty
        var n = 0L
        var total = 0L
        val free = (maxSlots - usedSlots) / a.slots
        while (n < min(limit.toLong(), free)) {
            val c = animalCost(a, a.count + n)
            if (c > coins - total) break
            total += c; n++
        }
        if (n == 0L) return if (free <= 0) "Pens full! Upgrade or sell an animal." else "Not enough coins."
        coins -= total; a.count += n
        return "Bought $n × ${a.name}"
    }

    fun sellAnimal(a: Animal) {
        if (a.count > 0) { a.count--; coins += animalCost(a) / 2 }
    }

    fun workerCost(w: Worker) = scaled(w.baseCost * 3, 1.8, w.count)
    fun hire(w: Worker): String {
        if (lifetime < w.unlockAt) return "${w.name} is still locked."
        val c = workerCost(w)
        if (coins < c) return "Not enough coins."
        coins -= c; w.count++
        return "Hired a ${w.name}"
    }

    fun upgradeCost(i: Int) = when (i) {
        0 -> scaled(400, 2.0, warehouseLevel)
        1 -> scaled(600, 2.4, penLevel)
        else -> scaled(900, 2.8, marketLevel)
    }
    fun upgrade(i: Int): String {
        val c = upgradeCost(i)
        if (coins < c) return "Not enough coins."
        coins -= c
        when (i) { 0 -> warehouseLevel++; 1 -> penLevel++; else -> marketLevel++ }
        return "Upgraded!"
    }

    fun claimGoal() {
        val g = goals.getOrNull(goalIndex) ?: return
        if (g.done(this)) { coins += g.reward / 2; goalIndex++ }
    }

    val eggsOnReset get() = sqrt(earned / 100_000_000.0).toLong()
    fun prestige() {
        if (eggsOnReset < 1) return
        eggs += eggsOnReset
        coins = 350; earned = 0; goods = 0; goodsValue = 0; rushLeft = 0
        warehouseLevel = 0; penLevel = 0; marketLevel = 0
        animals.forEach { it.count = if (it.id == "chicken") 2 else 0 }
        workers.forEach { it.count = 0 }
    }
}
