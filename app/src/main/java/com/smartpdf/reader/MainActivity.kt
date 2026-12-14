package com.smartpdf.reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.smartpdf.reader.engine.PdfDocumentManager
import com.smartpdf.reader.ui.MainReaderScreen
import com.smartpdf.reader.ui.theme.GoogleSansTypography

class MainActivity : ComponentActivity() {

    private lateinit var pdfManager: PdfDocumentManager
    private val incomingPdfUri = mutableStateOf<Uri?>(null)
    private var windowInsetsController: WindowInsetsControllerCompat? = null
    // Pair<timestamp, direction> where +1 = scroll down, -1 = scroll up
    private val volumeScrollEvent = mutableStateOf<Pair<Long, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        windowInsetsController = WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Initialize PDFBox Android
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)

        pdfManager = PdfDocumentManager(applicationContext)

        handleIncomingIntent(intent)

        setContent {
            // Pure AMOLED True Black Material 3 Color Scheme
            val amoledDarkColors = darkColorScheme(
                primary = Color(0xFF4FC3F7),
                onPrimary = Color(0xFF000000),
                primaryContainer = Color(0xFF003548),
                onPrimaryContainer = Color(0xFFC0E8FF),
                secondary = Color(0xFF69F0AE),
                onSecondary = Color(0xFF000000),
                secondaryContainer = Color(0xFF00391F),
                onSecondaryContainer = Color(0xFF87F8BE),
                tertiary = Color(0xFFFFB74D),
                background = Color(0xFF000000),         // Pure AMOLED pitch black
                onBackground = Color(0xFFEEEEEE),
                surface = Color(0xFF000000),            // Pure AMOLED surface
                onSurface = Color(0xFFEEEEEE),
                surfaceVariant = Color(0xFF121212),     // Subtle contrast tier
                onSurfaceVariant = Color(0xFFCCCCCC),
                outline = Color(0xFF333333),
                outlineVariant = Color(0xFF1E1E1E)
            )

            MaterialTheme(
                colorScheme = amoledDarkColors,
                typography = GoogleSansTypography
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainReaderScreen(
                        pdfManager = pdfManager,
                        initialUri = incomingPdfUri.value,
                        isOpenedFromExternalIntent = incomingPdfUri.value != null,
                        volumeScrollEvent = volumeScrollEvent.value,
                        onCloseApp = { finish() },
                        onSetSystemBarsVisible = { visible ->
                            if (visible) {
                                windowInsetsController?.show(WindowInsetsCompat.Type.statusBars())
                            } else {
                                windowInsetsController?.hide(WindowInsetsCompat.Type.statusBars())
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val data = intent.data
        if (action == Intent.ACTION_VIEW && data != null) {
            incomingPdfUri.value = data
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (pdfManager.pageCount > 0) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    volumeScrollEvent.value = System.nanoTime() to 1
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    volumeScrollEvent.value = System.nanoTime() to -1
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        pdfManager.close()
    }
}
