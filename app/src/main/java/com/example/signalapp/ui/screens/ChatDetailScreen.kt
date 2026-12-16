
package com.example.signalapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.signalapp.SignalApplication
import com.example.signalapp.data.local.MessageEntity
import com.example.signalapp.ui.theme.*
import com.example.signalapp.ui.viewmodel.MessageViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun ChatDetailScreen(
    username: String,
    viewModel: MessageViewModel,
    onBack: () -> Unit,
    contactName: String = "Mi conversación",
    conversationId: String = "local"
) {
    val context = LocalContext.current
    val application = context.applicationContext as SignalApplication
    val bleManager = application.bleManager

    val identity by application.identityRepository.identity.collectAsState(
        initial = null
    )

    val allMessages by viewModel.messages.collectAsState()

    val messages = allMessages
        .filter { it.conversationId == conversationId }
        .sortedBy { it.timestamp }

    var messageText by remember {
        mutableStateOf("")
    }

    var sendStatus by remember {
        mutableStateOf("Conversación local")
    }

    val listState = rememberLazyListState()

    val remoteDeviceId = remember(conversationId) {
        conversationId
            .takeIf { it.startsWith("contact_") }
            ?.removePrefix("contact_")
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SignalBackground)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SignalSurface)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text(
                    "‹",
                    color = SignalPink,
                    fontSize = 28.sp
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = contactName,
                    color = SignalWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = sendStatus,
                    color = SignalTextSecondary,
                    fontSize = 12.sp
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = SignalSurfaceVariant
            ) {
                Text(
                    text = "BLE",
                    color = SignalGreen,
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 7.dp
                    ),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 18.dp)
        ) {
            items(
                items = messages,
                key = { it.messageId }
            ) { message ->

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.isOutgoing) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    }
                ) {

                    Column(
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .background(
                                color = if (message.isOutgoing) {
                                    SignalPink.copy(alpha = 0.20f)
                                } else {
                                    SignalSurfaceVariant
                                },
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (message.isOutgoing) 18.dp else 4.dp,
                                    bottomEnd = if (message.isOutgoing) 4.dp else 18.dp
                                )
                            )
                            .padding(13.dp)
                    ) {

                        if (!message.isOutgoing) {
                            Text(
                                text = message.senderName,
                                color = SignalPinkSoft,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(5.dp))
                        }

                        Text(
                            text = message.content,
                            color = SignalWhite,
                            fontSize = 14.sp
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = SimpleDateFormat(
                                "HH:mm",
                                Locale.getDefault()
                            ).format(Date(message.timestamp)),
                            color = SignalTextSecondary,
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SignalSurface)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        "Escribe un mensaje...",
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
                shape = RoundedCornerShape(20.dp),
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    val content = messageText.trim()
                    val deviceId = identity?.deviceId.orEmpty()
                    val deviceName = identity?.username
                        ?.takeIf { it.isNotBlank() }
                        ?: username

                    if (content.isNotEmpty()) {
                        if (deviceId.isBlank()) {
                            sendStatus =
                                "No se encontró la identidad del dispositivo."
                        } else {
                            val receiverId = remoteDeviceId

                            val message = MessageEntity(
                                messageId = UUID.randomUUID().toString(),
                                conversationId = conversationId,
                                senderId = deviceId,
                                senderName = deviceName,
                                receiverId = receiverId,
                                content = content,
                                timestamp = System.currentTimeMillis(),
                                status = "Guardado",
                                isOutgoing = true
                            )

                            viewModel.saveMessage(message)

                            val sent = if (receiverId != null) {
                                bleManager.sendMessage(message)
                            } else {
                                false
                            }

                            sendStatus = when {
                                receiverId == null ->
                                    "Conversación local · Conecta un dispositivo"

                                sent ->
                                    "Mensaje enviado por BLE"

                                else ->
                                    "Guardado localmente · Sin conexión"
                            }

                            messageText = ""
                        }
                    }
                },
                enabled = messageText.isNotBlank(),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalPink,
                    contentColor = SignalBackground
                )
            ) {
                Text(
                    text = "➤",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
