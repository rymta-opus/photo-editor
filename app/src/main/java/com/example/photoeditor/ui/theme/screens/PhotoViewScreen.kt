package com.example.photoeditor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.photoeditor.model.Photo
import com.example.photoeditor.model.PhotoViewModel

@Composable
fun PhotoViewScreen(
    viewModel: PhotoViewModel,
    onBack: () -> Unit,
    onEdit: (Photo) -> Unit
) {
    val photo by viewModel.selected.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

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
            Button(
                onClick = { onEdit(current) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283A55))
            ) {
                Icon(Icons.Default.Edit, null, tint = Color(0xFFA6CDFF))
                Spacer(Modifier.width(8.dp))
                Text("Редактор", color = Color.White)
            }
        }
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