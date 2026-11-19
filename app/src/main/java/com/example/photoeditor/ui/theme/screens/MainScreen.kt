package com.example.photoeditor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MainScreen(
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onEditor: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF17191E))
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("PhotoApp", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Знімайте та редагуйте фото", color = Color(0xFFA6CDFF))
        Spacer(Modifier.height(48.dp))

        MenuButton("Камера", Icons.Default.CameraAlt, Color(0xFF283A55), onCamera)
        Spacer(Modifier.height(16.dp))
        MenuButton("Галерея", Icons.Default.PhotoLibrary, Color(0xFF282C35), onGallery)
        Spacer(Modifier.height(16.dp))
        MenuButton("Редактор", Icons.Default.Edit, Color(0xFF282C35), onEditor)
    }
}

@Composable
private fun MenuButton(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Icon(icon, null, tint = Color(0xFFA6CDFF))
        Spacer(Modifier.width(12.dp))
        Text(text, color = Color.White, fontSize = 18.sp)
    }
}