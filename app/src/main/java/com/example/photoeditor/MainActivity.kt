package com.example.photoeditor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.photoeditor.ui.screens.CameraScreen
import com.example.photoeditor.ui.screens.EditorScreen
import com.example.photoeditor.ui.screens.GalleryScreen
import com.example.photoeditor.ui.screens.MainScreen
import com.example.photoeditor.ui.screens.PhotoViewScreen
import com.example.photoeditor.ui.theme.PhotoEditorTheme
import com.example.photoeditor.model.PhotoViewModel
import com.example.photoeditor.model.EditorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoEditorTheme {
                val nav = rememberNavController()
                val vm: PhotoViewModel = viewModel()
                val editorVm: EditorViewModel = viewModel()

                NavHost(navController = nav, startDestination = "main") {

                    composable("main") {
                        MainScreen(
                            onCamera = { nav.navigate("camera") },
                            onGallery = { nav.navigate("gallery") },
                            onEditor = {
                                vm.select(null)
                                nav.navigate("editor")
                            }
                        )
                    }

                    composable("camera") {
                        CameraScreen(
                            viewModel = vm,
                            onBack = { nav.popBackStack() },
                            onOpenGallery = { nav.navigate("gallery") }
                        )
                    }

                    composable("gallery") {
                        GalleryScreen(
                            viewModel = vm,
                            onBack = { nav.popBackStack() },
                            onPhotoClick = {
                                vm.select(it)
                                nav.navigate("view")
                            }
                        )
                    }

                    composable("view") {
                        PhotoViewScreen(
                            viewModel = vm,
                            onBack = { nav.popBackStack() },
                            onEdit = {
                                vm.select(it)
                                nav.navigate("editor")
                            }
                        )
                    }

                    composable("editor") {
                        EditorScreen(
                            photoViewModel = vm,
                            editorViewModel = editorVm,
                            onBack = {
                                nav.popBackStack()
                            },
                            onOpenGallery = {
                                vm.select(null)
                                nav.navigate("gallery") {
                                    popUpTo("main") {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    PhotoEditorTheme {
        Greeting("Android")
    }
}