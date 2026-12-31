package ru.bravia.optimizer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.media.MediaCodecList
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvRamStatus: TextView
    private lateinit var tvLogOutput: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvRamStatus = findViewById(R.id.tvRamStatus)
        tvLogOutput = findViewById(R.id.tvLogOutput)

        val btnCleanRam = findViewById<LinearLayout>(R.id.btnCleanRam)
        val btnStorageCache = findViewById<LinearLayout>(R.id.btnStorageCache)
        val btnCheck4k = findViewById<LinearLayout>(R.id.btnCheck4k)
        val btnDisplaySettings = findViewById<LinearLayout>(R.id.btnDisplaySettings)

        // Запуск фонового авто-очистителя при пробуждении ТВ
        try {
            startService(Intent(this, AutoCleanService::class.java))
        } catch (_: Exception) {
        }

        btnCleanRam.requestFocus()
        updateRamHeader()
        showInitialStatus()

        btnCleanRam.setOnClickListener {
            performRamCleanup()
        }

        btnStorageCache.setOnClickListener {
            openStorageSettings()
        }

        btnCheck4k.setOnClickListener {
            run4kDiagnostics()
        }

        btnDisplaySettings.setOnClickListener {
            openDisplaySettings()
        }
    }

    override fun onResume() {
        super.onResume()
        updateRamHeader()
    }

    private fun updateRamHeader() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024 * 1024)
        val availMb = memInfo.availMem / (1024 * 1024)
        val usedPercent = (((totalMb - availMb).toDouble() / totalMb.toDouble()) * 100).toInt()

        tvRamStatus.text = "ОЗУ: свободно $availMb МБ из $totalMb МБ ($usedPercent% занято)"
    }

    private fun showInitialStatus() {
        val uptimeHours = SystemClock.elapsedRealtime() / (1000 * 60 * 60)
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024 * 1024)

        val sb = StringBuilder()
        sb.appendLine("Модель устройства: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        sb.appendLine("Свободно во внутренней памяти: $freeStorageMb МБ")
        sb.appendLine("Время работы ТВ без полной перезагрузки: $uptimeHours ч.")
        if (uptimeHours >= 24) {
            sb.appendLine("ВНИМАНИЕ: ТВ не перезагружался более суток. Для максимальной плавности зажмите кнопку питания на пульте на 5 секунд и выберите «Перезагрузить».")
        }
        sb.appendLine()
        sb.appendLine("Фоновый авто-очиститель при включении экрана: АКТИВЕН.")
        tvLogOutput.text = sb.toString()
    }

    private fun performRamCleanup() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val beforeMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(beforeMem)
        val beforeAvailMb = beforeMem.availMem / (1024 * 1024)

        val pm = packageManager
        val packages = pm.getInstalledApplications(0)
        var killedCount = 0

        val protectedKeywords = listOf(
            packageName,
            "sony",
            "google",
            "android",
            "leanback",
            "bluetooth",
            "wifi",
            "inputmethod"
        )

        for (appInfo in packages) {
            val pkg = appInfo.packageName
            val isProtected = protectedKeywords.any { pkg.lowercase(Locale.ROOT).contains(it) }
            if (!isProtected) {
                try {
                    am.killBackgroundProcesses(pkg)
                    killedCount++
                } catch (_: Exception) {
                }
            }
        }

        // Очистка собственного кэша
        try {
            cacheDir.deleteRecursively()
        } catch (_: Exception) {
        }

        val afterMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(afterMem)
        val afterAvailMb = afterMem.availMem / (1024 * 1024)
        val freedMb = (afterAvailMb - beforeAvailMb).coerceAtLeast(0)

        updateRamHeader()

        val sb = StringBuilder()
        sb.appendLine("ОЧИСТКА ОПЕРАТИВНОЙ ПАМЯТИ ЗАВЕРШЕНА")
        sb.appendLine("• Обработано фоновых пакетов: $killedCount")
        sb.appendLine("• Свободно ОЗУ до очистки: $beforeAvailMb МБ")
        sb.appendLine("• Свободно ОЗУ после очистки: $afterAvailMb МБ (освобождено: +$freedMb МБ)")
        sb.appendLine()
        sb.appendLine("Совет: чтобы сбросить накопившийся кэш всех приложений разом, нажмите соседнюю кнопку «Очистка кэша ТВ» -> Внутренний общий накопитель -> Данные кэша.")
        tvLogOutput.text = sb.toString()
    }

    private fun openStorageSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            Intent(Settings.ACTION_MEMORY_CARD_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
    }

    private fun openDisplaySettings() {
        val intents = listOf(
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
    }

    private fun run4kDiagnostics() {
        val sb = StringBuilder()
        sb.appendLine("ДИАГНОСТИКА АППАРАТНЫХ ДЕКОДЕРОВ 4K И ЭКРАНА")

        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }

        if (display != null) {
            val mode = display.mode
            sb.appendLine("• Текущее разрешение экрана: ${mode.physicalWidth}x${mode.physicalHeight} @ ${mode.refreshRate.toInt()} Гц")

            val hdrTypes = display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
            val hdrNames = hdrTypes.map {
                when (it) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                    else -> "HDR ($it)"
                }
            }
            sb.appendLine("• Поддержка HDR дисплеем: ${if (hdrNames.isEmpty()) "Стандартный SDR" else hdrNames.joinToString(", ")}")
        }

        val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
        var hasHevcHw = false
        var hasVp9Hw = false
        var hasAv1Hw = false

        for (info in codecList.codecInfos) {
            if (info.isEncoder) continue
            val name = info.name.lowercase(Locale.ROOT)
            val isHardware = !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
            if (!isHardware) continue

            for (type in info.supportedTypes) {
                when (type.lowercase(Locale.ROOT)) {
                    "video/hevc" -> hasHevcHw = true
                    "video/x-vnd.on2.vp9" -> hasVp9Hw = true
                    "video/av01" -> hasAv1Hw = true
                }
            }
        }

        sb.appendLine("• Аппаратный H.265 (HEVC 4K): ${if (hasHevcHw) "ПОДДЕРЖИВАЕТСЯ" else "Нет"}")
        sb.appendLine("• Аппаратный VP9 (YouTube 4K): ${if (hasVp9Hw) "ПОДДЕРЖИВАЕТСЯ" else "Нет"}")
        sb.appendLine("• Аппаратный AV1: ${if (hasAv1Hw) "ПОДДЕРЖИВАЕТСЯ" else "Не поддерживается (ожидаемо для MT5895)"}")
        sb.appendLine()
        sb.appendLine("ПРАВИЛА ВЫБОРА 4K-ФАЙЛОВ В ПЛЕЕРАХ (ZONA И ДР.) БЕЗ ЧЁРНОГО ЭКРАНА:")
        sb.appendLine("1. Выбирайте раздачи с кодеком HEVC (H.265) 10-bit в формате HDR10 или SDR.")
        sb.appendLine("2. ИЗБЕГАЙТЕ файлов с пометкой Dolby Vision (DV Profile 7 / MP4 DV) — на Android TV 10 они часто дают чёрный экран со звуком.")
        sb.appendLine("3. Избегайте роликов в кодеке AV1 — процессор телевизора будет декодировать их программно с рывками.")

        tvLogOutput.text = sb.toString()
    }
}
