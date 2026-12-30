package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.camera.CameraScreen
import com.example.ui.splash.BootSplashScreen
import com.example.ui.splash.PeelReveal

private const val SPLASH_HOLD_MS = 0L   // parte subito la sfogliata
private const val PEEL_MS = 500         // durata della sfogliata

open class MainActivity : ComponentActivity() {
  private val notificationPermission = registerForActivityResult(
      androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
  ) { }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    com.example.ui.camera.ProfileLinks.handle(intent)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    com.example.ui.motion.PerfTier.override =
        com.example.ui.camera.CameraPreferences.getSmoothAnimationsOverride(this)
    enableEdgeToEdge()
    if (savedInstanceState == null) com.example.ui.camera.ProfileLinks.handle(intent)
    if (android.os.Build.VERSION.SDK_INT >= 33 &&
        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    setContent {
      MyApplicationTheme {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
        ) { _ ->
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = androidx.compose.ui.graphics.Color.Black
          ) {
            // La camera parte SUBITO sotto la splash e la sfogliata inizia istantaneamente
            var reveal by remember { mutableStateOf(false) }
            var splashDone by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                reveal = true
            }

            Box(modifier = Modifier.fillMaxSize()) {
                CameraScreen()
                com.example.ui.camera.ProfileLinkHost()
                if (!splashDone) {
                    PeelReveal(
                        revealed = reveal,
                        durationMillis = PEEL_MS,
                        onFinished = { splashDone = true }
                    ) {
                        BootSplashScreen()
                    }
                }
            }
          }
        }
      }
    }
  }
}

class LauncherBlackXP : MainActivity()
class LauncherOriginalXP : MainActivity()
class LauncherChristmasXP : MainActivity()

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
  Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
  MyApplicationTheme { Greeting("Android") }
}
