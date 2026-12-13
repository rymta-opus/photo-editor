package com.example.photoeditor.ui.theme.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ResultBackground = Color(0xFF17191E)
private val ResultAccent = Color(0xFFA6CDFF)
private val ResultButton = Color(0xFF283A55)

@Composable
fun SavePreviewScreen(
    bitmap: Bitmap?,
    isSaving: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ResultBackground)
            .systemBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            "Попередній перегляд",
            color = Color.White,
            fontSize = 23.sp
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Перевірте результат перед збереженням.",
            color = Color.LightGray
        )

        Spacer(Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {

            if (bitmap != null) {

                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Готова фотографія",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                )

            } else {

                CircularProgressIndicator(
                    color = ResultAccent
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onConfirm,
            enabled = bitmap != null && !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ResultButton
            )
        ) {

            if (isSaving) {

                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ResultAccent,
                    strokeWidth = 2.dp
                )

            } else {

                Text("Підтвердити збереження")
            }
        }

        TextButton(
            onClick = onBack,
            enabled = !isSaving
        ) {
            Text(
                "Повернутися до редагування",
                color = ResultAccent
            )
        }
    }
}

@Composable
fun SaveSuccessScreen(
    onGallery: () -> Unit,
    onContinue: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ResultBackground)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF79D69A),
            modifier = Modifier.size(88.dp)
        )

        Spacer(Modifier.height(24.dp))

        Text(
            "Копію створено!",
            color = Color.White,
            fontSize = 26.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Відредаговану фотографію успішно збережено в галереї.",
            color = Color.LightGray,
            fontSize = 15.sp
        )

        Spacer(Modifier.height(36.dp))

        Button(
            onClick = onGallery,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ResultButton
            )
        ) {
            Text("Перейти в галерею")
        }

        TextButton(
            onClick = onContinue
        ) {
            Text(
                "Продовжити редагування",
                color = ResultAccent
            )
        }
    }
}
