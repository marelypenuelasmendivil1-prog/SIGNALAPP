
package com.example.signalapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.signalapp.ui.theme.SignalBackground
import com.example.signalapp.ui.theme.SignalPink
import com.example.signalapp.ui.theme.SignalTextSecondary
import com.example.signalapp.ui.theme.SignalWhite

@Composable
fun NewChatScreen(
    onBack: () -> Unit,
    onStartChat: (String) -> Unit
) {
    var contactName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SignalBackground)
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        TextButton(onClick = onBack) {
            Text(
                text = "← Regresar",
                color = SignalPink
            )
        }

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "Nuevo chat",
            color = SignalWhite,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Escribe el nombre de la persona con quien deseas conversar.",
            color = SignalTextSecondary,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(30.dp))

        OutlinedTextField(
            value = contactName,
            onValueChange = { contactName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nombre del contacto") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SignalPink,
                unfocusedBorderColor = Color.Gray,
                focusedLabelColor = SignalPink,
                cursorColor = SignalPink,
                focusedTextColor = SignalWhite,
                unfocusedTextColor = SignalWhite
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val name = contactName.trim()
                if (name.isNotEmpty()) {
                    onStartChat(name)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = contactName.trim().isNotEmpty(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SignalPink,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Iniciar conversación",
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Por ahora, el nombre identifica la conversación de forma local. La conexión con otros dispositivos se implementará después.",
            color = SignalTextSecondary,
            fontSize = 12.sp
        )
    }
}
