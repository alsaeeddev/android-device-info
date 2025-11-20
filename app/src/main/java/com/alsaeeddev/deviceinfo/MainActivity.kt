package com.alsaeeddev.deviceinfo

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.opengl.GLES20
import android.os.*
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.pow
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DeviceInfoApp()
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun DeviceInfoApp() {
        val colors = listOf(
            Color(0xFFE57373), // Red
            Color(0xFF64B5F6), // Blue
            Color(0xFF81C784), // Green
            Color(0xFFFFB74D), // Orange
            Color(0xFFBA68C8), // Purple
            Color(0xFFFF8A65), // Coral
            Color(0xFFA1887F), // Brown
            Color(0xFF4DD0E1), // Cyan
            Color(0xFFDCE775), // Lime
            Color(0xFF9575CD)  // Indigo
        )

        val info = getDeviceInfo(LocalContext.current)

        MaterialTheme {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Device Info",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            titleContentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            ) { paddingValues ->
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(info) { item ->
                            val color = colors[info.indexOf(item) % colors.size]
                            InfoCard(title = item.first, value = item.second, color)
                        }
                    }
                }
            }
        }
    }


    @Composable
    fun InfoCard(title: String, value: String, color: Color) {

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            colors = CardDefaults.cardColors(containerColor = color)

        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = value, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }


    fun getDeviceInfo(context: Context): List<Pair<String, String>> {
        val info = mutableListOf<Pair<String, String>>()

        // --- Device & Build Info ---
        info.add("Manufacturer" to Build.MANUFACTURER)
        info.add("Model" to Build.MODEL)
        info.add("Brand" to Build.BRAND)
        info.add("Device" to Build.DEVICE)
        info.add("Product" to Build.PRODUCT)
        info.add("Android Version" to Build.VERSION.RELEASE)
        info.add("SDK Int" to Build.VERSION.SDK_INT.toString())
        info.add("Fingerprint" to Build.FINGERPRINT)

        // --- Display Info ---
        val metrics = context.resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val densityDpi = metrics.densityDpi
        val diagonalInches = sqrt(
            (width / metrics.xdpi).toDouble().pow(2.0) +
                    (height / metrics.ydpi).toDouble().pow(2.0)
        )
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = wm.defaultDisplay
        val refreshRate = display.refreshRate

        info.add("Resolution" to "${width}x$height px")
        info.add("Density DPI" to "$densityDpi dpi")
        info.add("Screen Size" to String.format("%.2f inches", diagonalInches))
        info.add("Refresh Rate" to "$refreshRate Hz")

        // --- Battery Info ---
        val batteryIntent =
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val statusStr = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }
        info.add("Battery Level" to "$level%")
        info.add("Battery Status" to statusStr)

        // --- RAM & Storage ---
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(mi)
        info.add("Total RAM" to "${mi.totalMem / (1024 * 1024)} MB")
        info.add("Available RAM" to "${mi.availMem / (1024 * 1024)} MB")

        val stat = StatFs(Environment.getDataDirectory().path)
        info.add("Total Storage" to "${stat.blockSizeLong * stat.blockCountLong / (1024 * 1024 * 1024)} GB")
        info.add("Free Storage" to "${stat.blockSizeLong * stat.availableBlocksLong / (1024 * 1024 * 1024)} GB")

        // --- Sensors ---
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensors = sensorManager.getSensorList(Sensor.TYPE_ALL)
        info.add("Total Sensors" to sensors.size.toString())
        sensors.forEachIndexed { index, sensor ->
            info.add("Sensor ${index + 1}" to "${sensor.name} (${sensor.vendor})")
        }

        // --- Camera Info ---
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            for (cameraId in cameraManager.cameraIdList) {
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                val lens = when (lensFacing) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                    CameraCharacteristics.LENS_FACING_BACK -> "Back"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "External"
                    else -> "Unknown"
                }
                info.add("Camera $cameraId" to lens)
            }
        } catch (e: Exception) {
            info.add("Camera Info" to "Not available")
        }

        // --- Network Info ---
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val nc = cm.getNetworkCapabilities(network)
        val networkType = when {
            nc == null -> "None"
            nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }
        info.add("Network Type" to networkType)

        // --- GPU Info ---
        val gpuVendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
        val gpuRenderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown"
        val gpuVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "Unknown"

        info.add("GPU Vendor" to gpuVendor)
        info.add("GPU Renderer" to gpuRenderer)
        info.add("GPU Version" to gpuVersion)


        // -------------------------------
        // --- PROCESSOR / CHIPSET INFO ---
        // -------------------------------

        // Android 12+ SoC model
        val socModel =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                (Build.SOC_MODEL ?: "Unknown")
            else
                "Unknown"

        // system props
        fun getProp(prop: String): String {
            return try {
                val p = Runtime.getRuntime().exec("getprop $prop")
                p.inputStream.bufferedReader().readLine()?.trim() ?: ""
            } catch (e: Exception) {
                ""
            }
        }

        val propList = listOf(
            "ro.soc.model",
            "ro.board.platform",
            "ro.hardware",
            "ro.chipname",
            "ro.mediatek.platform",
            "ro.boot.hardware",
            "ro.boot.hwname"
        )

        val chipsetProp = propList
            .map { getProp(it) }
            .firstOrNull { it.isNotEmpty() } ?: "Unknown"

        // /proc/cpuinfo
        val cpuHardware = try {
            val text = File("/proc/cpuinfo").readText()
            text.lines().firstOrNull { it.startsWith("Hardware") }
                ?.split(":")?.getOrNull(1)?.trim()
                ?: "Unknown"
        } catch (e: Exception) {
            "Unknown"
        }

        // pick best chipset info
        val chipset = when {
            socModel != "Unknown" -> socModel
            chipsetProp != "Unknown" -> chipsetProp
            cpuHardware != "Unknown" -> cpuHardware
            else -> "Unknown"
        }

        info.add("Chipset" to chipset)

        // CPU Architecture
        val cpuArch = Build.SUPPORTED_ABIS.joinToString(", ")
        info.add("CPU Architecture" to cpuArch)

        // Number of cores
        val coreCount = try {
            File("/sys/devices/system/cpu/")
                .listFiles { file -> file.name.matches(Regex("cpu[0-9]+")) }
                ?.size ?: Runtime.getRuntime().availableProcessors()
        } catch (e: Exception) {
            Runtime.getRuntime().availableProcessors()
        }
        info.add("CPU Cores" to coreCount.toString())

        // Max frequency per core
        val maxFreq = try {
            (0 until coreCount).map { core ->
                val f = File("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")
                val hz = if (f.exists()) f.readText().trim().toLongOrNull() else null
                hz?.let { "${it / 1_000_000} MHz" } ?: "Unknown"
            }.joinToString(", ")
        } catch (e: Exception) {
            "Unknown"
        }

        info.add("Max Frequency" to maxFreq)

        return info
    }


    /* fun getDeviceInfo(context: Context): List<Pair<String, String>> {
         val info = mutableListOf<Pair<String, String>>()

         // --- Device & Build Info ---
         info.add("Manufacturer" to Build.MANUFACTURER)
         info.add("Model" to Build.MODEL)
         info.add("Brand" to Build.BRAND)
         info.add("Device" to Build.DEVICE)
         info.add("Product" to Build.PRODUCT)
         info.add("Android Version" to Build.VERSION.RELEASE)
         info.add("SDK Int" to Build.VERSION.SDK_INT.toString())
         info.add("Fingerprint" to Build.FINGERPRINT)

         // --- Display Info ---
         val metrics = context.resources.displayMetrics
         val width = metrics.widthPixels
         val height = metrics.heightPixels
         val densityDpi = metrics.densityDpi
         val diagonalInches = sqrt(
             (width / metrics.xdpi).toDouble().pow(2.0) +
                     (height / metrics.ydpi).toDouble().pow(2.0)
         )
         val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
         val display = wm.defaultDisplay
         val refreshRate = display.refreshRate

         info.add("Resolution" to "${width}x$height px")
         info.add("Density DPI" to "$densityDpi dpi")
         info.add("Screen Size" to String.format("%.2f inches", diagonalInches))
         info.add("Refresh Rate" to "$refreshRate Hz")

         // --- Battery Info ---
         val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
         val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
         val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
         val statusStr = when (status) {
             BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
             BatteryManager.BATTERY_STATUS_FULL -> "Full"
             BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
             BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
             else -> "Unknown"
         }
         info.add("Battery Level" to "$level%")
         info.add("Battery Status" to statusStr)

         // --- RAM & Storage ---
         val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
         val mi = ActivityManager.MemoryInfo()
         activityManager.getMemoryInfo(mi)
         info.add("Total RAM" to "${mi.totalMem / (1024 * 1024)} MB")
         info.add("Available RAM" to "${mi.availMem / (1024 * 1024)} MB")

         val stat = StatFs(Environment.getDataDirectory().path)
         info.add("Total Storage" to "${stat.blockSizeLong * stat.blockCountLong / (1024 * 1024 * 1024)} GB")
         info.add("Free Storage" to "${stat.blockSizeLong * stat.availableBlocksLong / (1024 * 1024 * 1024)} GB")

         // --- Sensors ---
         val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
         val sensors = sensorManager.getSensorList(Sensor.TYPE_ALL)
         info.add("Total Sensors" to sensors.size.toString())
         sensors.forEachIndexed { index, sensor ->
             info.add("Sensor ${index + 1}" to "${sensor.name} (${sensor.vendor})")
         }

         // --- Camera Info ---
         val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
         try {
             for (cameraId in cameraManager.cameraIdList) {
                 val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                 val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                 val lens = when (lensFacing) {
                     CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                     CameraCharacteristics.LENS_FACING_BACK -> "Back"
                     CameraCharacteristics.LENS_FACING_EXTERNAL -> "External"
                     else -> "Unknown"
                 }
                 info.add("Camera $cameraId" to lens)
             }
         } catch (e: Exception) {
             info.add("Camera Info" to "Not available")
         }

         // --- Network Info ---
         val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
         val network = cm.activeNetwork
         val nc = cm.getNetworkCapabilities(network)
         val networkType = when {
             nc == null -> "None"
             nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
             nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
             nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
             else -> "Other"
         }
         info.add("Network Type" to networkType)

         // --- GPU Info ---
       //  info.add("GPU Info" to GLES20.glGetString(GLES20.GL_RENDERER).toString())

         val gpuVendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
         val gpuRenderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown"
         val gpuVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "Unknown"

         info.add("GPU Vendor" to gpuVendor)
         info.add("GPU Renderer" to gpuRenderer)
         info.add("GPU Version" to gpuVersion)


         return info
     }*/
}
