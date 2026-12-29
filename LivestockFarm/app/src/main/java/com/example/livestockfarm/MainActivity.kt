package com.example.livestockfarm // Use your project's package name

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun now() = System.currentTimeMillis() / 1000L

private fun fmt(n: Long): String = when {
    n >= 1_000_000_000 -> "%.2fB".format(n / 1e9)
    n >= 1_000_000 -> "%.2fM".format(n / 1e6)
    n >= 10_000 -> "%.1fK".format(n / 1e3)
    else -> n.toString()
}

class MainActivity : ComponentActivity() {
    private val engine = FarmEngine()
    private lateinit var saver: FarmSaveManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saver = FarmSaveManager(this)
        saver.load(engine)
        val away = engine.advance(now())
        val hello = if (away > 0) "Welcome back! Your farm made ${fmt(away)} coins." else "Welcome, Boss!"
        val colors = lightColorScheme(
            primary = Color(0xFF2E7D32), background = Color(0xFFF4F1E4),
            secondaryContainer = Color(0xFFFFE082))
        setContent {
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) { FarmScreen(engine, saver, hello) }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        saver.save(engine)
    }
}

@Composable
fun FarmScreen(e: FarmEngine, saver: FarmSaveManager, hello: String) {
    var status by remember { mutableStateOf(hello) }
    var tab by remember { mutableStateOf(0) }
    var qty by remember { mutableStateOf(1) }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var beats = 0
        while (true) {
            delay(1000)
            e.advance(now())
            if (++beats % 5 == 0) saver.save(e)
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp))) {
            FarmScene(e, Modifier.fillMaxSize())
            Column(Modifier.padding(10.dp).background(Color(0x99000000), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("💰 ${fmt(e.coins)}", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("${e.rank} · 🥚 ${e.eggs} · 🐾 ${e.usedSlots}/${e.maxSlots}", color = Color.White, fontSize = 12.sp)
                if (e.rushLeft > 0) Text("🔥 RUSH x2: ${e.rushLeft}s", color = Color(0xFFFFC14D), fontWeight = FontWeight.Bold)
            }
        }
        LinearProgressIndicator(
            progress = { (e.goods.toFloat() / e.capacity).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp))
        Text("📦 ${fmt(e.goods)} / ${fmt(e.capacity)}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { e.sell() }, modifier = Modifier.weight(1f), enabled = e.goods > 0) {
                Text("Sell +${fmt((e.goodsValue * e.priceMult).toLong())}")
            }
            OutlinedButton(onClick = { e.tapWork() }, modifier = Modifier.weight(1f)) {
                Text("👆 Work farm")
            }
        }
        e.goals.getOrNull(e.goalIndex)?.let { g ->
            Item("🎯", g.text, "Reward: ${fmt(g.reward / 2)}", "Claim", g.done(e)) { e.claimGoal() }
        }
        Text(status, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Animals", "Workers", "Upgrades").forEachIndexed { i, name ->
                FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(name) })
            }
        }
        if (tab == 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "x1", 5 to "x5", 0 to "MAX").forEach { (q, label) ->
                FilterChip(selected = qty == q, onClick = { qty = q }, label = { Text(label) })
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (tab) {
                0 -> items(e.animals) { a ->
                    Item(a.icon, "${a.name}  ×${a.count}",
                        "${a.goods * a.bonus} goods/sec · worth ${a.value} · ${a.slots} pen" +
                            (a.nextBonus?.let { " · x2 at $it" } ?: " · MAX bonus"),
                        fmt(e.animalCost(a)), e.coins >= e.animalCost(a),
                        onSell = if (a.count > 0) ({ e.sellAnimal(a) }) else null
                    ) { status = e.buyAnimal(a, qty) }
                }
                1 -> items(e.workers) { w ->
                    val open = e.lifetime >= w.unlockAt
                    Item(if (open) w.icon else "🔒", "${w.name}  ×${w.count}",
                        if (open) w.effect
                        else "${w.effect}\nUnlock: ${fmt(e.lifetime)} / ${fmt(w.unlockAt)} earned",
                        if (open) fmt(e.workerCost(w)) else "Locked",
                        open && e.coins >= e.workerCost(w)) { status = e.hire(w) }
                }
                else -> {
                    val ups = listOf(
                        Triple("📦", "Warehouse", e.warehouseLevel),
                        Triple("🏡", "Pens (+10)", e.penLevel),
                        Triple("🏪", "Market (+10%)", e.marketLevel))
                    items(ups.size) { i ->
                        val (icon, name, level) = ups[i]
                        Item(icon, name, "Level $level", fmt(e.upgradeCost(i)),
                            e.coins >= e.upgradeCost(i)) { status = e.upgrade(i) }
                    }
                    item {
                        Item("🥚", "Start new season", "Reset for ${e.eggsOnReset} golden eggs (+10% each)",
                            "Reset", e.eggsOnReset > 0) { confirm = true }
                    }
                }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Start new season?") },
        text = { Text("Coins, animals, workers and upgrades reset. You keep goals and golden eggs.") },
        confirmButton = {
            TextButton(onClick = { e.prestige(); saver.save(e); confirm = false }) { Text("Reset") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}

@Composable
fun Item(icon: String, title: String, detail: String, action: String, enabled: Boolean,
         onSell: (() -> Unit)? = null, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 28.sp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall)
                if (onSell != null) TextButton(onClick = onSell, contentPadding = PaddingValues(0.dp)) {
                    Text("Sell 1 (half price)")
                }
            }
            Button(onClick = onClick, enabled = enabled) { Text(action) }
        }
    }
}
