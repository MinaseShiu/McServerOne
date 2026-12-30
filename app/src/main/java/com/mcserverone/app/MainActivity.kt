package com.mcserverone.app

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.SideEffect
import kotlin.math.roundToInt
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.material3.DropdownMenu
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import com.mcserverone.app.ui.BottomSelectionSheet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.File
import java.util.concurrent.TimeUnit
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A fresh app entry starts a new visible console session; this only clears the in-memory UI buffer,
        // never the server's on-disk logs or the running Java process.
        if (savedInstanceState == null) ServerRuntimeState.clearLogs()
        // Edge-to-edge: draw behind the system bars and into the display cutout; Scaffold, the cutout padding and
        // the IME padding below keep content clear of them.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            val preferences = remember { getSharedPreferences("download_settings", Context.MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(preferences.getString("theme_mode", "light") ?: "light") }
            var themeColor by remember { mutableStateOf(preferences.getString("theme_color", "blue") ?: "blue") }
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                "light" -> false
                "system" -> systemDark
                else -> true
            }
            val accent = when (themeColor) {
                "blue" -> Color(0xFF2196F3)
                "green" -> Color(0xFF24B86B)
                "purple" -> Color(0xFF7656A8)
                "red" -> Color(0xFFBA3B42)
                "orange" -> Color(0xFFB66A22)
                "teal" -> Color(0xFF168477)
                else -> Color(0xFF2196F3)
            }
            // Neutral grey surfaces: the accent only marks actions and selected states, it never tints backgrounds.
            val scheme = if (useDarkTheme) {
                val base = Color(0xFF121214)
                darkColorScheme(
                    primary = accent, secondary = accent, tertiary = accent,
                    background = base, surface = base,
                    surfaceContainerLowest = Color(0xFF0E0E10), surfaceContainerLow = Color(0xFF1A1A1C),
                    surfaceContainer = Color(0xFF1E1E21), surfaceContainerHigh = Color(0xFF28282B),
                    surfaceContainerHighest = Color(0xFF333336), surfaceVariant = Color(0xFF2C2C30),
                    surfaceBright = Color(0xFF38383B), surfaceDim = base,
                    onBackground = Color(0xFFE4E4E6), onSurface = Color(0xFFE4E4E6), onSurfaceVariant = Color(0xFFA8A9AD),
                    outline = Color(0xFF78797D), outlineVariant = Color(0xFF3F4044),
                    primaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFF28282B), accent, 0.22f),
                    onPrimaryContainer = Color(0xFFF1F1F3),
                    secondaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFF28282B), accent, 0.22f),
                    onSecondaryContainer = Color(0xFFF1F1F3),
                    tertiaryContainer = Color(0xFF333336), onTertiaryContainer = Color(0xFFE4E4E6)
                )
            } else {
                val base = Color(0xFFF4F4F5)
                lightColorScheme(
                    primary = accent, secondary = accent, tertiary = accent,
                    background = base, surface = base,
                    surfaceContainerLowest = base, surfaceContainerLow = Color(0xFFEDEDEF),
                    surfaceContainer = Color(0xFFE8E8EA), surfaceContainerHigh = Color(0xFFE2E2E4),
                    surfaceContainerHighest = Color(0xFFDCDCDF), surfaceVariant = Color(0xFFE3E3E6),
                    surfaceBright = base, surfaceDim = Color(0xFFD9D9DC),
                    onBackground = Color(0xFF1C1C1E), onSurface = Color(0xFF1C1C1E), onSurfaceVariant = Color(0xFF5F6063),
                    outline = Color(0xFF8A8B8F), outlineVariant = Color(0xFFCFD0D3),
                    primaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFFE8E8EA), accent, 0.20f),
                    onPrimaryContainer = Color(0xFF1C1C1E),
                    secondaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFFE8E8EA), accent, 0.20f),
                    onSecondaryContainer = Color(0xFF1C1C1E),
                    tertiaryContainer = Color(0xFFDCDCDF), onTertiaryContainer = Color(0xFF1C1C1E)
                )
            }
            androidx.compose.runtime.SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars = !useDarkTheme
                }
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                  val rootFocus = LocalFocusManager.current
                  androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        // App-wide: tapping any blank area drops the text-field focus (cursor + keyboard).
                        .pointerInput(Unit) { detectTapGestures { rootFocus.clearFocus(force = true) } }
                  ) {
                    MCServerOneHome(
                        themeMode = themeMode,
                        themeColor = themeColor,
                        onThemeModeChange = { value ->
                            themeMode = value
                            preferences.edit().putString("theme_mode", value).apply()
                        },
                        onThemeColorChange = { value ->
                            themeColor = value
                            preferences.edit().putString("theme_color", value).apply()
                        }
                    )
                  }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MCServerOneHome(
    themeMode: String,
    themeColor: String,
    onThemeModeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { HomeState(context, scope, context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)) }
    state.HomeContent(themeMode, themeColor, onThemeModeChange, onThemeColorChange)
}
