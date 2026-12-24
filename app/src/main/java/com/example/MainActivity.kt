package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.DarkroomEditorScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.state.CameraViewModel
import com.example.ui.theme.LumenCamTheme
import com.example.ui.theme.ObsidianBlack

class MainActivity : ComponentActivity() {

    private val viewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            LumenCamTheme {
                Surface(
                    color = ObsidianBlack,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    Crossfade(
                        targetState = state.currentScreen,
                        label = "screen_crossfade"
                    ) { screen ->
                        when (screen) {
                            AppScreen.CAMERA -> CameraScreen(
                                viewModel = viewModel,
                                onOpenGallery = { viewModel.navigateTo(AppScreen.GALLERY) }
                            )
                            AppScreen.GALLERY -> GalleryScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo(AppScreen.CAMERA) }
                            )
                            AppScreen.EDITOR -> DarkroomEditorScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo(AppScreen.GALLERY) }
                            )
                            AppScreen.VIDEO_PLAYER -> VideoPlayerScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo(AppScreen.GALLERY) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            viewModel.uiState.value.currentScreen == AppScreen.CAMERA &&
            event?.repeatCount == 0
        ) {
            val hasAudio = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.onShutterClicked(hasAudio)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        viewModel.startSensors()
    }

    override fun onPause() {
        viewModel.stopSensors()
        super.onPause()
    }
}
