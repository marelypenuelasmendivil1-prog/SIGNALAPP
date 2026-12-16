
package com.example.signalapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.signalapp.data.IdentityDataStore
import com.example.signalapp.data.IdentityRepository
import com.example.signalapp.ui.screens.ChatDetailScreen
import com.example.signalapp.ui.screens.ChatsScreen
import com.example.signalapp.ui.screens.DevicesScreen
import com.example.signalapp.ui.screens.HomeScreen
import com.example.signalapp.ui.screens.NewChatScreen
import com.example.signalapp.ui.screens.NewMessageScreen
import com.example.signalapp.ui.screens.WelcomeScreen
import com.example.signalapp.ui.theme.SIGNALAPPTheme
import com.example.signalapp.ui.theme.SignalBackground
import com.example.signalapp.ui.theme.SignalPink
import com.example.signalapp.ui.viewmodel.MessageViewModel
import com.example.signalapp.ui.viewmodel.MessageViewModelFactory
import kotlinx.coroutines.launch
import com.example.signalapp.ui.viewmodel.ContactViewModel
import com.example.signalapp.ui.viewmodel.ContactViewModelFactory
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val identityDataStore = IdentityDataStore(applicationContext)
        val identityRepository = IdentityRepository(identityDataStore)

        val signalApplication = application as SignalApplication

        setContent {
            SIGNALAPPTheme {

                val messageViewModel: MessageViewModel = viewModel(
                    factory = MessageViewModelFactory(
                        signalApplication.messageRepository
                    )
                )
                val contactViewModel: ContactViewModel = viewModel(
                    factory = ContactViewModelFactory(
                        signalApplication.contactRepository
                    )
                )

                var currentScreen by remember {
                    mutableStateOf("loading")
                }

                var currentUsername by remember {
                    mutableStateOf("")
                }

                var currentContactName by remember {
                    mutableStateOf("Mi conversación")
                }

                var currentConversationId by remember {
                    mutableStateOf("local")
                }

                val coroutineScope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    val identity = identityRepository.getIdentity()

                    if (identity != null) {
                        currentUsername = identity.username
                        currentScreen = "home"
                    } else {
                        currentScreen = "welcome"
                    }
                }

                when (currentScreen) {

                    "loading" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SignalBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = SignalPink
                            )
                        }
                    }

                    "welcome" -> {
                        WelcomeScreen(
                            onStart = { username ->
                                coroutineScope.launch {
                                    val identity =
                                        identityRepository.saveUsername(username)

                                    currentUsername = identity.username
                                    currentScreen = "home"
                                }
                            }
                        )
                    }

                    "home" -> {
                        HomeScreen(
                            username = currentUsername,
                            onDevicesClick = {
                                currentScreen = "devices"
                            },
                            onChatsClick = {
                                currentScreen = "chats"
                            }
                        )
                    }

                    "devices" -> {
                        DevicesScreen(
                            onBack = {
                                currentScreen = "home"
                            }
                        )
                    }

                    "chats" -> {
                        ChatsScreen(
                            viewModel = messageViewModel,
                            contactViewModel = contactViewModel,
                            onBack = {
                                currentScreen = "home"
                            },
                            onNewMessage = {
                                currentScreen = "newChat"
                            },
                            onOpenChat = { conversationId, contactName ->
                                currentConversationId = conversationId
                                currentContactName = contactName
                                currentScreen = "chatDetail"
                            }
                        )
                    }

                    "newChat" -> {
                        NewChatScreen(
                            onBack = {
                                currentScreen = "chats"
                            },
                            onStartChat = { name ->

                                contactViewModel.saveContact(name)

                                currentContactName = name

                                val normalizedName = name
                                    .trim()
                                    .lowercase()
                                    .replace(Regex("\\s+"), "_")

                                currentConversationId = "contact_$normalizedName"

                                currentScreen = "chatDetail"
                            }
                        )
                    }

                    "newMessage" -> {
                        NewMessageScreen(
                            username = currentUsername,
                            viewModel = messageViewModel,
                            onBack = {
                                currentScreen = "chats"
                            }
                        )
                    }

                    "chatDetail" -> {
                        ChatDetailScreen(
                            username = currentUsername,
                            viewModel = messageViewModel,
                            contactName = currentContactName,
                            conversationId = currentConversationId,
                            onBack = {
                                currentScreen = "chats"
                            }
                        )
                    }
                }
            }
        }
    }
}
