package com.kr.molehunter

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.random.Random

class MainActivity : AppCompatActivity() {
    private lateinit var startScreen: View
    private lateinit var mapScreen: View
    private lateinit var gameScreen: View
    private lateinit var moneyStartText: TextView
    private lateinit var moneyGameText: TextView
    private lateinit var mapMoneyText: TextView
    private lateinit var hammerText: TextView
    private lateinit var mapHammerText: TextView
    private lateinit var upgradeButton: Button
    private lateinit var enterGameButton: Button
    private lateinit var backToLobbyButton: Button
    private lateinit var lobbyButton: Button
    private lateinit var stageInfoText: TextView
    private lateinit var moleHealthText: TextView
    private lateinit var stageButtons: List<Button>

    private lateinit var scoreText: TextView
    private lateinit var timeText: TextView
    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private lateinit var holes: List<ImageButton>

    private val handler = Handler(Looper.getMainLooper())
    private var gameTimer: CountDownTimer? = null
    private var moleRunnable: Runnable? = null

    private var isRunning = false
    private var score = 0
    private var activeIndex = -1
    private var money = DEFAULT_MONEY
    private var hammerLevel = DEFAULT_HAMMER_LEVEL
    private var maxUnlockedStage = DEFAULT_MAX_STAGE
    private var currentStage: StageConfig? = null
    private var currentIntervalMs = DEFAULT_MOLE_INTERVAL_MS
    private var currentMoleHealth = 0
    private var currentMoleMaxHealth = 0

    private val stages = listOf(
        StageConfig(1, 20, 900L, 6, 80, 2),
        StageConfig(2, 20, 850L, 8, 90, 3),
        StageConfig(3, 20, 800L, 10, 100, 3),
        StageConfig(4, 25, 750L, 12, 120, 4),
        StageConfig(5, 25, 700L, 14, 140, 4),
        StageConfig(6, 25, 650L, 16, 160, 5),
        StageConfig(7, 30, 600L, 18, 180, 6),
        StageConfig(8, 30, 550L, 20, 200, 7),
        StageConfig(9, 30, 500L, 22, 220, 8)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_MoleHunter)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        startScreen = findViewById(R.id.startScreen)
        mapScreen = findViewById(R.id.mapScreen)
        gameScreen = findViewById(R.id.gameScreen)
        moneyStartText = findViewById(R.id.moneyStartText)
        moneyGameText = findViewById(R.id.moneyGameText)
        mapMoneyText = findViewById(R.id.mapMoneyText)
        hammerText = findViewById(R.id.hammerText)
        mapHammerText = findViewById(R.id.mapHammerText)
        upgradeButton = findViewById(R.id.upgradeButton)
        enterGameButton = findViewById(R.id.enterGameButton)
        backToLobbyButton = findViewById(R.id.backToLobbyButton)
        lobbyButton = findViewById(R.id.lobbyButton)

        scoreText = findViewById(R.id.scoreText)
        timeText = findViewById(R.id.timeText)
        statusText = findViewById(R.id.statusText)
        startButton = findViewById(R.id.startButton)
        stageInfoText = findViewById(R.id.stageInfoText)
        moleHealthText = findViewById(R.id.moleHealthText)

        holes = listOf(
            findViewById(R.id.hole0),
            findViewById(R.id.hole1),
            findViewById(R.id.hole2),
            findViewById(R.id.hole3),
            findViewById(R.id.hole4),
            findViewById(R.id.hole5),
            findViewById(R.id.hole6),
            findViewById(R.id.hole7),
            findViewById(R.id.hole8)
        )

        stageButtons = listOf(
            findViewById(R.id.stageButton1),
            findViewById(R.id.stageButton2),
            findViewById(R.id.stageButton3),
            findViewById(R.id.stageButton4),
            findViewById(R.id.stageButton5),
            findViewById(R.id.stageButton6),
            findViewById(R.id.stageButton7),
            findViewById(R.id.stageButton8),
            findViewById(R.id.stageButton9)
        )

        holes.forEachIndexed { index, hole ->
            hole.setOnClickListener { onHoleTapped(index) }
        }

        upgradeButton.setOnClickListener { upgradeHammer() }
        enterGameButton.setOnClickListener { showMapScreen() }
        startButton.setOnClickListener { restartStage() }
        backToLobbyButton.setOnClickListener { showStartScreen() }
        lobbyButton.setOnClickListener {
            stopGame(showGameOver = false)
            showMapScreen()
        }

        stageButtons.forEachIndexed { index, button ->
            button.setOnClickListener { startStage(index) }
        }

        loadEconomy()
        updateEconomyViews()
        updateStageButtons()

        updateScore(0)
        updateTime(DEFAULT_STAGE_DURATION_SECONDS)
        stageInfoText.text = getString(R.string.stage_info_placeholder)
        statusText.text = getString(R.string.status_ready)
        startButton.text = getString(R.string.start)
        holes.forEach { it.isEnabled = false }
        hideMole()
        showStartScreen()
    }

    override fun onStop() {
        super.onStop()
        stopGame(showGameOver = false)
    }

    private fun startStage(stageIndex: Int) {
        if (stageIndex !in stages.indices) return
        val stage = stages[stageIndex]
        if (stage.number > maxUnlockedStage) return
        currentStage = stage
        currentIntervalMs = stage.intervalMs
        startStageGame()
    }

    private fun restartStage() {
        if (currentStage == null) {
            showMapScreen()
            return
        }
        startStageGame()
    }

    private fun startStageGame() {
        val stage = currentStage ?: return
        stopGame(showGameOver = false)
        showGameScreen()
        isRunning = true
        score = 0

        updateScore(score)
        updateTime(stage.durationSeconds)
        updateStageInfo(stage)
        statusText.text = getString(R.string.status_playing)
        startButton.text = getString(R.string.restart)
        holes.forEach { it.isEnabled = true }

        startTimer(stage.durationSeconds)
        scheduleNextMole()
    }

    private fun stopGame(showGameOver: Boolean) {
        isRunning = false
        moleRunnable?.let { handler.removeCallbacks(it) }
        moleRunnable = null
        gameTimer?.cancel()
        gameTimer = null
        hideMole()
        holes.forEach { it.isEnabled = false }

        statusText.text = if (showGameOver) {
            getString(R.string.status_game_over)
        } else {
            getString(R.string.status_ready)
        }
        startButton.text = if (showGameOver) {
            getString(R.string.restart)
        } else {
            getString(R.string.start)
        }

        if (showGameOver) {
            Toast.makeText(this, getString(R.string.game_over_toast, score), Toast.LENGTH_SHORT).show()
        }
    }

    private fun startTimer(durationSeconds: Int) {
        gameTimer?.cancel()
        gameTimer = object : CountDownTimer(durationSeconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                updateTime((millisUntilFinished / 1000L).toInt())
            }

            override fun onFinish() {
                updateTime(0)
                finishStage()
            }
        }.start()
    }

    private fun scheduleNextMole() {
        if (!isRunning) return

        moleRunnable?.let { handler.removeCallbacks(it) }
        hideMole()

        val nextIndex = Random.nextInt(holes.size)
        showMole(nextIndex)

        val runnable = Runnable { scheduleNextMole() }
        moleRunnable = runnable
        handler.postDelayed(runnable, currentIntervalMs)
    }

    private fun onHoleTapped(index: Int) {
        if (!isRunning) return
        if (index == activeIndex) {
            if (currentMoleHealth <= 0) return
            currentMoleHealth = (currentMoleHealth - hammerLevel).coerceAtLeast(0)
            if (currentMoleHealth == 0) {
                score += 1
                money += MONEY_PER_KILL
                persistEconomy()
                updateScore(score)
                updateEconomyViews()
                scheduleNextMole()
            } else {
                updateMoleHealthText()
            }
        }
    }

    private fun showMole(index: Int) {
        val stage = currentStage ?: return
        activeIndex = index
        holes[index].setImageResource(R.drawable.mole)
        currentMoleMaxHealth = stage.moleHealth
        currentMoleHealth = currentMoleMaxHealth
        updateMoleHealthText()
    }

    private fun hideMole() {
        if (activeIndex >= 0) {
            holes[activeIndex].setImageDrawable(null)
        }
        activeIndex = -1
        currentMoleHealth = 0
        currentMoleMaxHealth = 0
        updateMoleHealthText()
    }

    private fun updateScore(value: Int) {
        scoreText.text = getString(R.string.score_format, value)
    }

    private fun updateTime(value: Int) {
        timeText.text = getString(R.string.time_format, value)
    }

    private fun showStartScreen() {
        startScreen.visibility = View.VISIBLE
        mapScreen.visibility = View.GONE
        gameScreen.visibility = View.GONE
        updateEconomyViews()
    }

    private fun showMapScreen() {
        startScreen.visibility = View.GONE
        mapScreen.visibility = View.VISIBLE
        gameScreen.visibility = View.GONE
        updateEconomyViews()
        updateStageButtons()
    }

    private fun showGameScreen() {
        startScreen.visibility = View.GONE
        mapScreen.visibility = View.GONE
        gameScreen.visibility = View.VISIBLE
    }

    private fun loadEconomy() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        money = prefs.getInt(KEY_MONEY, DEFAULT_MONEY)
        hammerLevel = prefs.getInt(KEY_HAMMER_LEVEL, DEFAULT_HAMMER_LEVEL)
        maxUnlockedStage = prefs.getInt(KEY_MAX_STAGE, DEFAULT_MAX_STAGE)
            .coerceIn(DEFAULT_MAX_STAGE, stages.size)
    }

    private fun persistEconomy() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putInt(KEY_MONEY, money)
            .putInt(KEY_HAMMER_LEVEL, hammerLevel)
            .putInt(KEY_MAX_STAGE, maxUnlockedStage)
            .apply()
    }

    private fun updateEconomyViews() {
        val cost = upgradeCost(hammerLevel)
        moneyStartText.text = getString(R.string.money_format, money)
        moneyGameText.text = getString(R.string.money_format, money)
        mapMoneyText.text = getString(R.string.money_format, money)
        hammerText.text = getString(R.string.hammer_format, hammerLevel)
        mapHammerText.text = getString(R.string.hammer_format, hammerLevel)
        upgradeButton.text = getString(R.string.upgrade_hammer_cost, cost)
        upgradeButton.isEnabled = money >= cost
    }

    private fun upgradeHammer() {
        val cost = upgradeCost(hammerLevel)
        if (money < cost) {
            Toast.makeText(this, getString(R.string.upgrade_failed), Toast.LENGTH_SHORT).show()
            return
        }
        money -= cost
        hammerLevel += 1
        persistEconomy()
        updateEconomyViews()
        Toast.makeText(this, getString(R.string.upgrade_success, hammerLevel), Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("StringFormatMatches")
    private fun updateStageInfo(stage: StageConfig) {
        stageInfoText.text = getString(
            R.string.stage_info_format,
            stage.number,
            stage.targetScore,
            stage.moleHealth
        )
    }

    private fun updateMoleHealthText() {
        if (currentMoleMaxHealth <= 0) {
            moleHealthText.text = getString(R.string.mole_health_placeholder)
            return
        }
        moleHealthText.text = getString(
            R.string.mole_health_format,
            currentMoleHealth,
            currentMoleMaxHealth
        )
    }

    private fun updateStageButtons() {
        stageButtons.forEachIndexed { index, button ->
            val stageNumber = index + 1
            val isUnlocked = stageNumber <= maxUnlockedStage
            button.isEnabled = isUnlocked
            button.text = if (isUnlocked) {
                getString(R.string.stage_format, stageNumber)
            } else {
                getString(R.string.stage_locked)
            }
        }
    }

    private fun finishStage() {
        val stage = currentStage ?: return
        stopGame(showGameOver = false)

        val cleared = score >= stage.targetScore
        if (cleared) {
            money += stage.clearReward
            if (stage.number == maxUnlockedStage && stage.number < stages.size) {
                maxUnlockedStage += 1
            }
            persistEconomy()
            updateEconomyViews()
            updateStageButtons()
            Toast.makeText(
                this,
                getString(R.string.stage_cleared_toast, stage.number, stage.clearReward),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                getString(R.string.stage_failed_toast, stage.number, stage.targetScore),
                Toast.LENGTH_SHORT
            ).show()
        }

        showMapScreen()
    }

    private fun upgradeCost(level: Int): Int {
        return UPGRADE_COST_BASE * level
    }

    private data class StageConfig(
        val number: Int,
        val durationSeconds: Int,
        val intervalMs: Long,
        val targetScore: Int,
        val clearReward: Int,
        val moleHealth: Int
    )

    companion object {
        private const val DEFAULT_STAGE_DURATION_SECONDS = 20
        private const val DEFAULT_MOLE_INTERVAL_MS = 900L
        private const val PREFS_NAME = "mole_prefs"
        private const val KEY_MONEY = "money"
        private const val KEY_HAMMER_LEVEL = "hammer_level"
        private const val KEY_MAX_STAGE = "max_stage"
        private const val DEFAULT_MONEY = 200
        private const val DEFAULT_HAMMER_LEVEL = 1
        private const val DEFAULT_MAX_STAGE = 1
        private const val UPGRADE_COST_BASE = 200
        private const val MONEY_PER_KILL = 10
    }
}
