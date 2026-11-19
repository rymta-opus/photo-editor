package com.example.photoeditor.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun EditorScreen(photoUri: Uri?, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFF17191E))) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(8.dp).align(Alignment.TopStart)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
        }
        Text(
            text = if (photoUri != null) "Редактор (студент 2)\n$photoUri"
            else "Редактор (студент 2)\nФото не обрано",
            color = Color.White,
            modifier = Modifier.align(Alignment.Center).padding(24.dp)
        )
    }
}