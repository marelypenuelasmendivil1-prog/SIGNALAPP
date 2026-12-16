
package com.example.signalapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.signalapp.data.local.ContactEntity
import com.example.signalapp.data.local.MessageEntity
import com.example.signalapp.ui.theme.*
import com.example.signalapp.ui.viewmodel.ContactViewModel
import com.example.signalapp.ui.viewmodel.MessageViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatsScreen(
    viewModel: MessageViewModel,
    contactViewModel: ContactViewModel,
    onBack: () -> Unit,
    onNewMessage: () -> Unit,
    onOpenChat: (String, String) -> Unit
) {
    val messages by viewModel.messages.collectAsState()
    val contacts by contactViewModel.contacts.collectAsState()

    val latestMessages = messages
        .groupBy { it.conversationId }
        .mapValues { (_, conversationMessages) ->
            conversationMessages.maxByOrNull { it.timestamp }!!
        }

    val knownContactIds = contacts.map { it.contactId }.toSet()

    val oldConversations = latestMessages.values
        .filter { it.conversationId !in knownContactIds }
        .sortedByDescending { it.timestamp }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SignalBackground)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Volver", color = SignalPink, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "S I G N A L",
                color = SignalPink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Mensajes",
            color = SignalWhite,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "Tus contactos y conversaciones",
            color = SignalTextSecondary,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(25.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTACTOS",
                    color = SignalTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = "${contacts.size + oldConversations.size} contactos y chats",
                    color = SignalPinkSoft,
                    fontSize = 13.sp
                )
            }

            Surface(
                onClick = onNewMessage,
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = SignalPink
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+",
                        color = SignalBackground,
                        fontSize = 32.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        if (contacts.isEmpty() && oldConversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(85.dp),
                        shape = CircleShape,
                        color = SignalSurfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "✉",
                                color = SignalPink,
                                fontSize = 36.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Todavía no tienes contactos",
                        color = SignalWhite,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Pulsa + para agregar tu primer contacto.",
                        color = SignalTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(
                    items = contacts,
                    key = { it.contactId }
                ) { contact ->

                    val lastMessage = latestMessages[contact.contactId]

                    ContactRow(
                        name = contact.name,
                        preview = lastMessage?.content
                            ?: "Inicia una conversación",
                        time = lastMessage?.timestamp,
                        status = lastMessage?.status,
                        onClick = {
                            onOpenChat(
                                contact.contactId,
                                contact.name
                            )
                        }
                    )
                }

                items(
                    items = oldConversations,
                    key = { it.conversationId }
                ) { message ->

                    val contactName = if (message.isOutgoing) {
                        message.receiverId ?: "Mi conversación"
                    } else {
                        message.senderName
                    }

                    ContactRow(
                        name = contactName,
                        preview = message.content,
                        time = message.timestamp,
                        status = message.status,
                        onClick = {
                            onOpenChat(
                                message.conversationId,
                                contactName
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactRow(
    name: String,
    preview: String,
    time: Long?,
    status: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = SignalSurface,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = SignalSurfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = name.firstOrNull()?.uppercase() ?: "?",
                    color = SignalPink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = SignalWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = preview,
                color = SignalTextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )

            if (status != null) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = status,
                    color = SignalGreen,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (time != null) {
            Text(
                text = SimpleDateFormat(
                    "HH:mm",
                    Locale.getDefault()
                ).format(Date(time)),
                color = SignalTextSecondary,
                fontSize = 10.sp
            )
        }
    }
}
