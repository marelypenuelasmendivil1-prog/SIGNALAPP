
package com.example.signalapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.signalapp.ui.theme.SignalBackground
import com.example.signalapp.ui.theme.SignalGreen
import com.example.signalapp.ui.theme.SignalMagenta
import com.example.signalapp.ui.theme.SignalPink
import com.example.signalapp.ui.theme.SignalSurface
import com.example.signalapp.ui.theme.SignalSurfaceVariant
import com.example.signalapp.ui.theme.SignalTextSecondary
import com.example.signalapp.ui.theme.SignalWhite

@Composable
fun HomeScreen(
    username: String,
    onDevicesClick: () -> Unit = {},
    onChatsClick: () -> Unit = {},
    onEmergencyClick: () -> Unit = {},
    onProfileClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SignalBackground)
            .padding(22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SIGNAL",
                    color = SignalPink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )

                Text(
                    text = "Hola, $username",
                    color = SignalWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(SignalSurfaceVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = username.firstOrNull()?.uppercase() ?: "S",
                    color = SignalPink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = SignalSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(SignalGreen, CircleShape)
                    )

                    Spacer(modifier = Modifier.size(10.dp))

                    Text(
                        text = "IDENTIDAD GUARDADA",
                        color = SignalGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Conéctate sin Internet",
                    color = SignalWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Tu identidad está lista. Próximamente podrás comunicarte con otros dispositivos cercanos.",
                    color = SignalTextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onDevicesClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalPink
                    )
                ) {
                    Text(
                        text = "BUSCAR DISPOSITIVOS",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "ACCESOS RÁPIDOS",
            color = SignalTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        HomeOption(
            title = "Dispositivos cercanos",
            description = "Encuentra otros dispositivos",
            symbol = "⌁",
            onClick = onDevicesClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        HomeOption(
            title = "Mensajes",
            description = "Accede a tus conversaciones",
            symbol = "✉",
            onClick = onChatsClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        HomeOption(
            title = "Modo de emergencia",
            description = "Acceso a funciones de emergencia",
            symbol = "!",
            onClick = onEmergencyClick,
            accent = SignalMagenta
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    SignalSurface,
                    RoundedCornerShape(22.dp)
                )
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HomeNavigationItem("Inicio", true) {}
            HomeNavigationItem("Red", false, onDevicesClick)
            HomeNavigationItem("Chats", false, onChatsClick)
            HomeNavigationItem("Perfil", false, onProfileClick)
        }
    }
}

@Composable
fun HomeOption(
    title: String,
    description: String,
    symbol: String,
    onClick: () -> Unit,
    accent: Color = SignalPink
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = SignalSurface
        )
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(accent, SignalMagenta)
                        ),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = symbol,
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.size(16.dp))

            Column {
                Text(
                    text = title,
                    color = SignalWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = description,
                    color = SignalTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun HomeNavigationItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = if (selected) SignalPink else SignalTextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
