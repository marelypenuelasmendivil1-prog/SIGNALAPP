
package com.example.signalapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.signalapp.data.local.MessageEntity
import com.example.signalapp.ui.theme.*
import com.example.signalapp.ui.viewmodel.MessageViewModel
import java.util.UUID

@Composable
fun NewMessageScreen(
    username: String,
    viewModel: MessageViewModel,
    onBack: () -> Unit
) {
    var messageText by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SignalBackground)
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹ Volver", color = SignalPink, fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            text = "Nuevo mensaje",
            color = SignalWhite,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Escribe un mensaje para guardarlo en SIGNAL.",
            color = SignalTextSecondary,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(30.dp))

        OutlinedTextField(
            value = messageText,
            onValueChange = {
                messageText = it
                savedMessage = false
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            placeholder = {
                Text(
                    "Escribe tu mensaje...",
                    color = SignalTextSecondary
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SignalWhite,
                unfocusedTextColor = SignalWhite,
                focusedBorderColor = SignalPink,
                unfocusedBorderColor = SignalSurfaceVariant,
                cursorColor = SignalPink
            ),
            shape = RoundedCornerShape(16.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val content = messageText.trim()

                if (content.isNotEmpty()) {
                    val message = MessageEntity(
                        messageId = UUID.randomUUID().toString(),
                        conversationId = "local",
                        senderId = "local-user",
                        senderName = username,
                        receiverId = null,
                        content = content,
                        timestamp = System.currentTimeMillis(),
                        status = "Guardado",
                        isOutgoing = true
                    )

                    viewModel.saveMessage(message)
                    messageText = ""
                    savedMessage = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            enabled = messageText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SignalPink,
                contentColor = SignalBackground
            ),
            shape = RoundedCornerShape(15.dp)
        ) {
            Text(
                text = "Guardar mensaje",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        if (savedMessage) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "✓ Mensaje guardado correctamente",
                color = SignalGreen,
                fontSize = 14.sp
            )
        }
    }
}
