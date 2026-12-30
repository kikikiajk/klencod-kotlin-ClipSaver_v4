package com.clipsaver.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.clipsaver.app.ui.ClipSaverTheme
import com.clipsaver.app.ui.MainScreen

class MainActivity : ComponentActivity() {

    private val vm: DownloadViewModel by viewModels()
    private var downloadAfterPickingFolder = false

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val pickAudioFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            val shouldStart = downloadAfterPickingFolder
            downloadAfterPickingFolder = false
            if (uri != null) {
                val label = vm.saveAudioFolder(uri)
                Toast.makeText(this, "سيتم حفظ الصوتيات في: $label", Toast.LENGTH_SHORT).show()
                if (shouldStart) {
                    startDownloadNow()
                }
            } else if (shouldStart) {
                Toast.makeText(this, "اختر مجلداً لحفظ الصوتيات أولاً", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        askNotificationPermissionIfNeeded()

        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            ClipSaverTheme {
                MainScreen(
                    vm = vm,
                    onPickAudioFolder = {
                        downloadAfterPickingFolder = false
                        pickAudioFolder.launch(null)
                    },
                    onStartDownload = {
                        if (vm.needsAudioFolderSelection()) {
                            downloadAfterPickingFolder = true
                            Toast.makeText(
                                this,
                                "اختر مجلد حفظ الصوتيات (مرة واحدة فقط)",
                                Toast.LENGTH_SHORT
                            ).show()
                            pickAudioFolder.launch(null)
                        } else {
                            startDownloadNow()
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshAudioFolder()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun startDownloadNow() {
        val task = vm.enqueueBackgroundDownload()
        if (task != null) {
            Toast.makeText(this, "بدأ التنزيل في الخلفية", Toast.LENGTH_SHORT).show()
            vm.resetInput()
        }
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND && i.type?.startsWith("text/") == true) {
            i.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.onSharedText(it) }
        }
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}