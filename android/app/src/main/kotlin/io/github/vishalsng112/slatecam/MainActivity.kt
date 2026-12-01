package io.github.vishalsng112.slatecam

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.github.vishalsng112.slatecam.bridge.SlateCamBridge
import io.github.vishalsng112.slatecam.feature.devicereport.DeviceReportService
import java.io.File

class MainActivity : FlutterActivity() {

    private var bridge: SlateCamBridge? = null

    private val lutPicker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "*/*"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(EXTRA_RUN_PROBE, false) == true) {
            // Device testing hook: adb shell am start ... --ez run_probe true
            runProbeInBackground()
        }
        requestCameraPermission()
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val installed = SlateCamBridge.install(flutterEngine, applicationContext)
        installed.applyStartupOverrides(
            profile = intent?.getStringExtra(EXTRA_PROFILE),
            zebra = intent?.getBooleanExtra(EXTRA_ZEBRA, false) == true,
            zebraThreshold = intent?.getFloatExtra(EXTRA_ZEBRA_THRESHOLD, 0.7f) ?: 0.7f,
            falseColor = intent?.getBooleanExtra(EXTRA_FALSE_COLOR, false) == true,
            peaking = intent?.getBooleanExtra(EXTRA_PEAKING, false) == true,
            peakingSensitivity = intent?.getFloatExtra(EXTRA_PEAKING_SENSITIVITY, 0.5f) ?: 0.5f,
            level = intent?.getBooleanExtra(EXTRA_LEVEL, false) == true,
        )
        installed.setProbeMode(intent?.getBooleanExtra(EXTRA_RUN_PROBE, false) == true)
        installed.permissionRequester = { requestCameraPermission() }
        installed.orientationToggler = { toggleOrientation() }
        installed.lutPicker = { startActivityForResult(lutPicker, LUT_REQUEST) }
        bridge = installed
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != LUT_REQUEST) return
        val uri = data?.data
        if (resultCode == Activity.RESULT_OK && uri != null) {
            bridge?.importLut(uri)
        } else {
            bridge?.cancelLutImport()
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        // Create the preview texture only after the Flutter view is attached;
        // doing it in configureFlutterEngine aborts release builds.
        bridge?.prepareTexture()
    }

    override fun onDestroy() {
        bridge?.permissionRequester = null
        bridge?.dispose()
        bridge = null
        super.onDestroy()
    }

    /**
     * Native orientation switch. The sensor variants pick the landscape side
     * the device is actually held in (90 or 270), so a tablet is never flipped
     * upside down relative to the user. They keep working with auto-rotate off
     * and are not a fixed single-direction landscape request.
     */
    private fun toggleOrientation() {
        val portrait =
            resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        requestedOrientation = if (portrait) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The activity keeps the Flutter view alive across rotation, so the
        // camera pipeline must recompute its display-relative rotation.
        bridge?.onDisplayRotationChanged()
    }

    override fun onPause() {
        bridge?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        bridge?.resume()
    }

    private fun requestCameraPermission() {
        val missing = buildList {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), CAMERA_REQUEST_CODE)
        }
    }

    private fun runProbeInBackground() {
        // Retained for the future device-report action; not called on launch.
        Thread {
            runCatching { DeviceReportService(applicationContext).runAndPersist() }
                .onSuccess { file: File ->
                    Log.i(TAG, "probe report written: ${file.absolutePath}")
                }
                .onFailure { error ->
                    Log.e(TAG, "probe failed", error)
                }
        }.start()
    }

    private companion object {
        const val TAG = "SlateCam"
        const val CAMERA_REQUEST_CODE = 1001
        const val EXTRA_RUN_PROBE = "run_probe"
        const val EXTRA_PROFILE = "profile"
        const val EXTRA_ZEBRA = "zebra"
        const val EXTRA_ZEBRA_THRESHOLD = "zebra_threshold"
        const val EXTRA_FALSE_COLOR = "false_color"
        const val EXTRA_PEAKING = "peaking"
        const val EXTRA_PEAKING_SENSITIVITY = "peaking_sensitivity"
        const val EXTRA_LEVEL = "level"
        const val LUT_REQUEST = 1002
    }
}
