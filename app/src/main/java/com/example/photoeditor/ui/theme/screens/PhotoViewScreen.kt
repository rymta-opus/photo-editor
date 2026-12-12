package com.example.photoeditor.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.photoeditor.model.Photo
import com.example.photoeditor.model.PhotoViewModel
import kotlinx.coroutines.launch

@Composable
fun PhotoViewScreen(
    viewModel: PhotoViewModel,
    onBack: () -> Unit,
    onEdit: (Photo) -> Unit
) {
    val photo by viewModel.selected.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCloudDialog by remember { mutableStateOf(false) }
    val cloudIds by viewModel.cloudIds.collectAsState()
    val uploading by viewModel.isUploading.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Android 17+: доступ до локальної мережі (сервер 10.0.2.2) потребує дозволу
    val localNetworkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.selected.value?.let { viewModel.uploadToCloud(it) }
            viewModel.refreshCloud()
        } else {
            scope.launch { snackbar.showSnackbar("Без дозволу на доступ до локальної мережі сервер недоступний") }
        }
    }

    fun uploadWithPermission(target: Photo) {
        val needsPermission = Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(context, LOCAL_NETWORK_PERMISSION) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) localNetworkLauncher.launch(LOCAL_NETWORK_PERMISSION)
        else viewModel.uploadToCloud(target)
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    LaunchedEffect(photo) {
        if (photo == null) onBack()
    }

    val current = photo ?: return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AsyncImage(
            model = current.uri,
            contentDescription = current.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(8.dp).align(Alignment.TopStart)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF282C35))
            ) {
                Icon(Icons.Default.Delete, null, tint = Color(0xFFA6CDFF))
                Spacer(Modifier.width(8.dp))
                Text("Видалити", color = Color.White)
            }
            IconButton(onClick = { viewModel.toggleFavorite(current) }) {
                Icon(
                    imageVector = if (current.isFavorite) Icons.Default.Favorite
                    else Icons.Default.FavoriteBorder,
                    contentDescription = "Обране",
                    tint = Color(0xFFA6CDFF)
                )
            }
            val inCloud = cloudIds.containsKey(current.id)
            IconButton(
                onClick = { if (inCloud) showCloudDialog = true else uploadWithPermission(current) },
                enabled = !uploading
            ) {
                if (uploading) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Color(0xFFA6CDFF), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = if (inCloud) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                        contentDescription = if (inCloud) "Збережено на сервері" else "Зберегти на сервер",
                        tint = Color(0xFFA6CDFF)
                    )
                }
            }
            Button(
                onClick = { onEdit(current) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283A55))
            ) {
                Icon(Icons.Default.Edit, null, tint = Color(0xFFA6CDFF))
                Spacer(Modifier.width(8.dp))
                Text("Редактор", color = Color.White)
            }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
        )
    }

    if (showCloudDialog) {
        AlertDialog(
            onDismissRequest = { showCloudDialog = false },
            title = { Text("Копія на сервері") },
            text = { Text("Фото вже збережено на сервері. Видалити серверну копію?") },
            confirmButton = {
                TextButton(onClick = {
                    showCloudDialog = false
                    viewModel.deleteFromCloud(current)
                }) { Text("Видалити копію") }
            },
            dismissButton = {
                TextButton(onClick = { showCloudDialog = false }) { Text("Залишити") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Видалити фото?") },
            text = { Text("Цю дію не можна скасувати.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deletePhoto(current)
                }) { Text("Видалити") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Скасувати") }
            }
        )
    }
}

private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
