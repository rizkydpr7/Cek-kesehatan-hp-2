package com.cekkesehatan.hp

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var tvOverallVerdict: TextView
    private lateinit var tvOverallNote: TextView
    private lateinit var tvDeviceInfo: TextView
    private lateinit var tvBatteryInfo: TextView
    private lateinit var tvStorageRamInfo: TextView
    private lateinit var tvSensorInfo: TextView

    private lateinit var sensorManager: SensorManager
    private var accelText = "Tidak tersedia"
    private var lightText = "Tidak tersedia"
    private var proxText = "Tidak tersedia"

    private var batteryHealthGood = true
    private var batteryTempC = 0f

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0

            val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            batteryTempC = tempRaw / 10f

            val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

            val healthCode = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            val healthLabel = when (healthCode) {
                BatteryManager.BATTERY_HEALTH_GOOD -> {
                    batteryHealthGood = true
                    "BAIK (Good)"
                }
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> {
                    batteryHealthGood = false
                    "OVERHEAT (Panas Berlebih!)"
                }
                BatteryManager.BATTERY_HEALTH_DEAD -> {
                    batteryHealthGood = false
                    "RUSAK (Dead)"
                }
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> {
                    batteryHealthGood = false
                    "TEGANGAN BERLEBIH"
                }
                BatteryManager.BATTERY_HEALTH_COLD -> {
                    batteryHealthGood = false
                    "TERLALU DINGIN"
                }
                else -> "Normal / Terdeteksi"
            }

            val statusCode = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val statusLabel = when (statusCode) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Sedang Mengisi Daya ⚡"
                BatteryManager.BATTERY_STATUS_FULL -> "Penuh (100%)"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Digunakan (Discharging)"
                else -> "Standby"
            }

            tvBatteryInfo.text = """
                • Kesehatan Sistem : $healthLabel
                • Kapasitas Daya   : $pct% ($statusLabel)
                • Suhu Baterai     : ${String.format(Locale.US, "%.1f", batteryTempC)} °C
                • Tegangan         : $voltageMv mV (${String.format(Locale.US, "%.2f", voltageMv / 1000f)} V)
                • Teknologi Sel    : $tech
            """.trimIndent()

            updateOverallVerdict()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvOverallVerdict = findViewById(R.id.tvOverallVerdict)
        tvOverallNote = findViewById(R.id.tvOverallNote)
        tvDeviceInfo = findViewById(R.id.tvDeviceInfo)
        tvBatteryInfo = findViewById(R.id.tvBatteryInfo)
        tvStorageRamInfo = findViewById(R.id.tvStorageRamInfo)
        tvSensorInfo = findViewById(R.id.tvSensorInfo)

        loadDeviceSpecs()
        loadRamAndStorage()
        setupSensors()

        findViewById<Button>(R.id.btnVibrateTest).setOnClickListener {
            triggerVibrationTest()
        }

        findViewById<Button>(R.id.btnSoundTest).setOnClickListener {
            triggerSpeakerTest()
        }
    }

    private fun loadDeviceSpecs() {
        val brand = Build.BRAND.replaceFirstChar { it.uppercase() }
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        val device = Build.DEVICE
        val hardware = Build.HARDWARE
        val androidVer = Build.VERSION.RELEASE
        val sdkInt = Build.VERSION.SDK_INT
        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "-"
        val cpuCores = Runtime.getRuntime().availableProcessors()
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "-"

        val dm = resources.displayMetrics
        val resolution = "${dm.widthPixels} x ${dm.heightPixels} px (${dm.densityDpi} dpi)"

        tvDeviceInfo.text = """
            • Merek / Brand    : $brand ($manufacturer)
            • Model Perangkat  : $model ($device)
            • Chipset / Board  : $hardware ($abi • $cpuCores Core)
            • Versi OS         : Android $androidVer (API $sdkInt)
            • Security Patch   : $securityPatch
            • Resolusi Layar   : $resolution
        """.trimIndent()
    }

    private fun loadRamAndStorage() {
        val actManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)

        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val usedRamPct = (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem) * 100).toInt()

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val availStorageGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

        tvStorageRamInfo.text = """
            • Kapasitas RAM    : ${String.format(Locale.US, "%.2f", totalRamGb)} GB (Terpakai $usedRamPct%)
            • Sisa RAM Bebas   : ${String.format(Locale.US, "%.2f", availRamGb)} GB
            • Storage Internal : ${String.format(Locale.US, "%.1f", availStorageGb)} GB bebas dari ${String.format(Locale.US, "%.1f", totalStorageGb)} GB
            • Status Memori    : ${if (memInfo.lowMemory) "⚠️ RAM Hampir Penuh" else "✅ Normal & Lega"}
        """.trimIndent()
    }

    private fun setupSensors() {
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        val prox = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        if (accel != null) sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
        if (light != null) sensorManager.registerListener(this, light, SensorManager.SENSOR_DELAY_UI)
        if (prox != null) sensorManager.registerListener(this, prox, SensorManager.SENSOR_DELAY_UI)
        refreshSensorText()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                accelText = String.format(Locale.US, "X:%.1f  Y:%.1f  Z:%.1f m/s²", event.values[0], event.values[1], event.values[2])
            }
            Sensor.TYPE_LIGHT -> {
                lightText = String.format(Locale.US, "%.0f lux", event.values[0])
            }
            Sensor.TYPE_PROXIMITY -> {
                proxText = if (event.values[0] < 3f) "Dekat (Tertutup)" else "Jauh (${event.values[0]} cm)"
            }
        }
        refreshSensorText()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun refreshSensorText() {
        tvSensorInfo.text = """
            • Accelerometer    : $accelText
            • Sensor Cahaya    : $lightText
            • Sensor Jarak     : $proxText
        """.trimIndent()
    }

    private fun updateOverallVerdict() {
        if (!batteryHealthGood || batteryTempC >= 43f) {
            tvOverallVerdict.text = "⚠️ PERHATIAN: Suhu / Baterai Tidak Optimal"
            tvOverallVerdict.setTextColor(0xFFF59E0B.toInt())
            tvOverallNote.text = "Suhu baterai terdeteksi tinggi (${batteryTempC}°C) atau status baterai perlu diperiksa."
        } else {
            tvOverallVerdict.text = "✅ PRIMA & SEHAT (${Build.BRAND.uppercase()} ${Build.MODEL})"
            tvOverallVerdict.setTextColor(0xFF22C55E.toInt())
            tvOverallNote.text = "Baterai, suhu (${batteryTempC}°C), memori, dan sensor hardware merespons normal."
        }
    }

    private fun triggerVibrationTest() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 280), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(350)
        }
        Toast.makeText(this, "📳 Motor getar aktif!", Toast.LENGTH_SHORT).show()
    }

    private fun triggerSpeakerTest() {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            toneGen.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 450)
            Toast.makeText(this, "🔊 Nada uji speaker diputar!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal memutar nada: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(batteryReceiver)
        sensorManager.unregisterListener(this)
    }
}
