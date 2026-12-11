package br.com.tocomfome.entregador

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.tocomfome.core.net.PanelApiClient
import br.com.tocomfome.core.ota.OtaUpdateHost
import br.com.tocomfome.core.theme.BrandRed
import br.com.tocomfome.core.theme.ToComFomeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ToComFomeTheme(darkTheme = true) {
                OtaUpdateHost(appKey = "entregador", currentVersionCode = 2)
                CourierAppRoot(
                    onToggleService = { online ->
                        val intent = Intent(this, LocationForegroundService::class.java)
                        try {
                            if (online) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    startForegroundService(intent)
                                } else {
                                    startService(intent)
                                }
                            } else {
                                stopService(intent)
                            }
                        } catch (_: Exception) {
                            // Evita crash caso o sistema bloqueie o serviço em segundo plano
                        }
                    }
                )
            }
        }
    }
}

private data class DispatchOfferUi(
    val offerId: String,
    val orderId: String,
    val restaurantName: String,
    val restaurantAddress: String,
    val customerAddress: String,
    val distanceKm: Double,
    val payoutBrl: Double
)

private enum class RideStep { GOING_TO_RESTAURANT, AT_RESTAURANT, PICKED_UP }

private fun formatBrl(v: Double): String = "R$ " + String.format(Locale("pt", "BR"), "%.2f", v)

@Composable
fun CourierAppRoot(onToggleService: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isOnline by remember { mutableStateOf(false) }
    var permissionHint by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val hasLocation = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        isOnline = true
        if (hasLocation) {
            permissionHint = null
            onToggleService(true)
        } else {
            permissionHint = "Online sem GPS em 2º plano (ative a permissão de localização nas configurações)."
        }
    }
    var todayEarnings by remember { mutableStateOf(36.00) }
    var completedToday by remember { mutableStateOf(6) }
    var pendingOffer by remember { mutableStateOf<DispatchOfferUi?>(null) }
    var secondsLeft by remember { mutableStateOf(30) }
    var activeRide by remember { mutableStateOf<DispatchOfferUi?>(null) }
    var rideStep by remember { mutableStateOf(RideStep.GOING_TO_RESTAURANT) }

    // Busca ofertas reais do painel Render enquanto estiver Online e livre
    LaunchedEffect(isOnline, activeRide, pendingOffer) {
        while (isOnline && activeRide == null && pendingOffer == null) {
            val remote = PanelApiClient.fetchPendingOffer()
            if (remote != null) {
                pendingOffer = DispatchOfferUi(
                    offerId = remote.id,
                    orderId = remote.orderId,
                    restaurantName = remote.restaurantName,
                    restaurantAddress = remote.restaurantAddress,
                    customerAddress = remote.customerAddress,
                    distanceKm = remote.distanceKm,
                    payoutBrl = remote.payoutBrl
                )
            }
            delay(4000L)
        }
    }

    // Contagem regressiva de 30s da oferta
    LaunchedEffect(pendingOffer?.offerId) {
        if (pendingOffer != null) {
            secondsLeft = 30
            while (secondsLeft > 0 && pendingOffer != null) {
                delay(1000L)
                secondsLeft--
            }
            if (secondsLeft == 0) {
                pendingOffer = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Topo: marca e ganhos do dia
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("TôComFome", color = BrandRed, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Entregador • Reserva - PR", color = Color.Gray, fontSize = 13.sp)
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
                    Text("Ganhos hoje", fontSize = 11.sp, color = Color.Gray)
                    Text(formatBrl(todayEarnings), fontWeight = FontWeight.ExtraBold, color = Color(0xFF4CAF50), fontSize = 18.sp)
                    Text("$completedToday entregas", fontSize = 11.sp, color = Color.Gray)
                }
            }
        }

        // Botão Online / Offline (solicita permissão de localização no Android 14/15/16)
        Button(
            onClick = {
                if (isOnline) {
                    isOnline = false
                    permissionHint = null
                    onToggleService(false)
                } else {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        isOnline = true
                        permissionHint = null
                        onToggleService(true)
                    } else {
                        val perms = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        permissionLauncher.launch(perms)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isOnline) Color(0xFF1B873F) else BrandRed
            )
        ) {
            Text(
                text = if (isOnline) "ONLINE • RECEBENDO CORRIDAS (TOCAR P/ PARAR)" else "FICAR ONLINE",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
        }

        permissionHint?.let {
            Text(it, color = Color(0xFFFFB300), fontSize = 12.sp)
        }

        // Corrida ativa
        activeRide?.let { ride ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Corrida ${ride.orderId}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text(formatBrl(ride.payoutBrl), color = Color(0xFF4CAF50), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                    Text("Coleta: ${ride.restaurantName}\n${ride.restaurantAddress}", fontSize = 13.sp, color = Color.LightGray)
                    Text("Entrega: ${ride.customerAddress}", fontSize = 13.sp, color = Color.LightGray)

                    OutlinedButton(
                        onClick = {
                            val destino = if (rideStep == RideStep.PICKED_UP) ride.customerAddress else ride.restaurantAddress
                            val uri = Uri.parse("geo:0,0?q=" + Uri.encode(destino))
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Abrir rota no Google Maps / Waze", color = Color.White)
                    }

                    val nextLabel = when (rideStep) {
                        RideStep.GOING_TO_RESTAURANT -> "Cheguei no restaurante"
                        RideStep.AT_RESTAURANT -> "Retirei o pedido"
                        RideStep.PICKED_UP -> "Entreguei o pedido"
                    }

                    Button(
                        onClick = {
                            when (rideStep) {
                                RideStep.GOING_TO_RESTAURANT -> {
                                    rideStep = RideStep.AT_RESTAURANT
                                    scope.launch { PanelApiClient.updateDeliveryStatus(ride.orderId, "arrived_at_restaurant") }
                                }
                                RideStep.AT_RESTAURANT -> {
                                    rideStep = RideStep.PICKED_UP
                                    scope.launch { PanelApiClient.updateDeliveryStatus(ride.orderId, "picked_up") }
                                }
                                RideStep.PICKED_UP -> {
                                    scope.launch { PanelApiClient.updateDeliveryStatus(ride.orderId, "delivered") }
                                    todayEarnings += ride.payoutBrl
                                    completedToday += 1
                                    activeRide = null
                                    rideStep = RideStep.GOING_TO_RESTAURANT
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed)
                    ) {
                        Text(nextLabel, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                }
            }
        }

        // Oferta de 30 segundos (despacho automático)
        pendingOffer?.let { offer ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF261416)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("NOVA CORRIDA!", color = BrandRed, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text("${secondsLeft}s", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                    }
                    LinearProgressIndicator(
                        progress = { secondsLeft / 30f },
                        color = BrandRed,
                        trackColor = Color.DarkGray,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Text(formatBrl(offer.payoutBrl), color = Color(0xFF4CAF50), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${offer.restaurantName} • ${offer.distanceKm} km", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Entregar em: ${offer.customerAddress}", color = Color.LightGray, fontSize = 13.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val id = offer.offerId
                                pendingOffer = null
                                scope.launch { PanelApiClient.respondOffer(id, "decline") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("RECUSAR", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val id = offer.offerId
                                activeRide = offer
                                rideStep = RideStep.GOING_TO_RESTAURANT
                                pendingOffer = null
                                scope.launch { PanelApiClient.respondOffer(id, "accept") }
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(54.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B873F))
                        ) {
                            Text("ACEITAR", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Botão de teste local da Fase 2/3
        if (isOnline && activeRide == null && pendingOffer == null) {
            OutlinedButton(
                onClick = {
                    pendingOffer = DispatchOfferUi(
                        offerId = "off-${(100..999).random()}",
                        orderId = "TCF-${(1000..9999).random()}",
                        restaurantName = "Reserva Burger & Grill",
                        restaurantAddress = "Av. Coronel Rogério Borba, 412 - Centro, Reserva - PR",
                        customerAddress = "Rua Marcílio Dias, 180 - Centro, Reserva - PR",
                        distanceKm = 1.8,
                        payoutBrl = 6.00
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Simular oferta de corrida (mín. R$ 6,00)", color = BrandRed)
            }
        }
    }
}
