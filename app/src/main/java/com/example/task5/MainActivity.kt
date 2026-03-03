package com.example.task5

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var timerService: TimerService? = null
    private var isBound = false
    private var isRunning by mutableStateOf(false)

    // Запрос разрешения на уведомления (только Android 13+)
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startTimerServiceInternal()
        } else {
            Toast.makeText(this, "Без разрешения уведомления не будут показаны", Toast.LENGTH_LONG).show()
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as TimerService.TimerBinder
            timerService = binder.getService()
            isBound = true
            isRunning = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            isRunning = false
            timerService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                TimerScreen()
            }
        }
    }

    @Composable
    fun TimerScreen() {
        var seconds by remember { mutableStateOf(0) }

        LaunchedEffect(isBound) {
            while (isBound) {
                delay(500)
                timerService?.let { seconds = it.getCurrentSeconds() }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$seconds",
                style = MaterialTheme.typography.displayLarge
            )

            Spacer(modifier = Modifier.height(48.dp))

            Row {
                Button(
                    onClick = ::requestNotificationAndStart,
                    enabled = !isRunning
                ) {
                    Text("Старт")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Button(
                    onClick = ::stopTimerService,
                    enabled = isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Стоп")
                }
            }
        }
    }

    private fun requestNotificationAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                startTimerServiceInternal()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            startTimerServiceInternal()
        }
    }

    private fun startTimerServiceInternal() {
        val intent = Intent(this, TimerService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    private fun stopTimerService() {
        timerService?.stopTimer()
        if (isBound) {
            unbindService(connection)
            isBound = false
            isRunning = false
        }
    }

    override fun onDestroy() {
        if (isBound) unbindService(connection)
        super.onDestroy()
    }
}