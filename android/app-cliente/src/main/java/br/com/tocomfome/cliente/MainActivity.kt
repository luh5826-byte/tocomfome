package br.com.tocomfome.cliente

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.tocomfome.core.data.MockDeliveryRepository
import br.com.tocomfome.core.model.*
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
            ToComFomeTheme(darkTheme = false) {
                OtaUpdateHost(appKey = "cliente", currentVersionCode = 1)
                CustomerAppRoot()
            }
        }
    }
}

private enum class CustomerScreen { HOME, RESTAURANT, CART, TRACKING }

private fun formatBrl(value: Double): String =
    "R$ " + String.format(Locale("pt", "BR"), "%.2f", value)

@Composable
fun CustomerAppRoot() {
    val scope = rememberCoroutineScope()
    var currentScreen by remember { mutableStateOf(CustomerScreen.HOME) }
    var selectedRestaurant by remember { mutableStateOf<Restaurant?>(null) }
    var cart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var activeOrder by remember { mutableStateOf<Order?>(null) }
    var deliveryAddress by remember { mutableStateOf("Av. Coronel Rogério Borba, 210 - Centro, Reserva - PR") }

    // Sincroniza status da cozinha ao vivo com o painel Render enquanto houver pedido ativo
    LaunchedEffect(activeOrder?.id) {
        val id = activeOrder?.id ?: return@LaunchedEffect
        while (true) {
            val remoteStatus = PanelApiClient.fetchOrderKitchenStatus(id)
            if (remoteStatus != null) {
                val mapped = when (remoteStatus) {
                    "accepted" -> KitchenStatus.ACCEPTED
                    "preparing" -> KitchenStatus.PREPARING
                    "ready" -> KitchenStatus.READY
                    "rejected" -> KitchenStatus.REJECTED
                    else -> KitchenStatus.PENDING
                }
                activeOrder = activeOrder?.copy(kitchenStatus = mapped)
            }
            delay(4000L)
        }
    }

    when (currentScreen) {
        CustomerScreen.HOME -> CustomerHomeScreen(
            address = deliveryAddress,
            activeOrder = activeOrder,
            onOpenActiveOrder = { currentScreen = CustomerScreen.TRACKING },
            onSelectRestaurant = { rest ->
                selectedRestaurant = rest
                currentScreen = CustomerScreen.RESTAURANT
            }
        )

        CustomerScreen.RESTAURANT -> {
            val rest = selectedRestaurant ?: return
            RestaurantMenuScreen(
                restaurant = rest,
                cart = cart,
                onBack = { currentScreen = CustomerScreen.HOME },
                onAddToCart = { item -> cart = cart + item },
                onOpenCart = { currentScreen = CustomerScreen.CART }
            )
        }

        CustomerScreen.CART -> {
            val rest = selectedRestaurant ?: return
            CartCheckoutScreen(
                restaurant = rest,
                cart = cart,
                address = deliveryAddress,
                onAddressChange = { deliveryAddress = it },
                onBack = { currentScreen = CustomerScreen.RESTAURANT },
                onRemoveItem = { idx -> cart = cart.filterIndexed { i, _ -> i != idx } },
                onConfirmOrder = { paymentMethod ->
                    val subtotal = cart.sumOf { it.lineTotal }
                    val itemsSnapshot = cart
                    cart = emptyList()
                    scope.launch {
                        val remoteId = PanelApiClient.createOrder(
                            restaurantName = rest.name,
                            address = deliveryAddress,
                            payment = paymentMethod,
                            items = itemsSnapshot,
                            subtotal = subtotal,
                            deliveryFee = rest.deliveryFee
                        )
                        val order = Order(
                            id = remoteId ?: "TCF-${(1000..9999).random()}",
                            restaurantName = rest.name,
                            items = itemsSnapshot,
                            subtotal = subtotal,
                            deliveryFee = rest.deliveryFee,
                            total = subtotal + rest.deliveryFee,
                            paymentMethod = paymentMethod,
                            deliveryAddress = deliveryAddress,
                            status = OrderStatus.PAID,
                            kitchenStatus = KitchenStatus.PENDING
                        )
                        activeOrder = order
                        currentScreen = CustomerScreen.TRACKING
                    }
                }
            )
        }

        CustomerScreen.TRACKING -> {
            val order = activeOrder ?: return
            OrderTrackingScreen(
                order = order,
                onSimulateNextStep = {
                    val nextKitchen = when (order.kitchenStatus) {
                        KitchenStatus.PENDING -> KitchenStatus.ACCEPTED
                        KitchenStatus.ACCEPTED -> KitchenStatus.PREPARING
                        KitchenStatus.PREPARING -> KitchenStatus.READY
                        else -> KitchenStatus.READY
                    }
                    activeOrder = order.copy(
                        kitchenStatus = nextKitchen,
                        prepMinutesEstimated = if (nextKitchen == KitchenStatus.ACCEPTED) 25 else order.prepMinutesEstimated
                    )
                },
                onBackHome = { currentScreen = CustomerScreen.HOME }
            )
        }
    }
}

@Composable
private fun CustomerHomeScreen(
    address: String,
    activeOrder: Order?,
    onOpenActiveOrder: () -> Unit,
    onSelectRestaurant: (Restaurant) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }

    val filtered = MockDeliveryRepository.restaurants.filter { r ->
        (selectedCategory == "Todos" || r.category == selectedCategory) &&
            (search.isBlank() || r.name.contains(search, ignoreCase = true) || r.category.contains(search, ignoreCase = true))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (activeOrder != null) {
                Surface(
                    color = BrandRed,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenActiveOrder() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Pedido ${activeOrder.id} em andamento", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Toque para acompanhar • ${activeOrder.restaurantName}", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                        }
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cabeçalho de endereço estilo iFood
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = BrandRed, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Entregar em", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(address, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Barra de busca
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Buscar lanches, pizza, açaí...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = BrandRed) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Carrossel de categorias
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MockDeliveryRepository.categories) { cat ->
                        val selected = cat == selectedCategory
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandRed,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Banner destaque TôComFome
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("TôComFome • Reserva - PR", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Entrega rápida com despacho automático", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Peça nos melhores restaurantes da cidade.", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                    }
                }
            }

            item {
                Text("Lojas abertas", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            items(filtered) { rest ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRestaurant(rest) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(BrandRed.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rest.name.take(2).uppercase(),
                                color = BrandRed,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(rest.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(15.dp))
                                Text(" ${rest.rating} • ${rest.category}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${rest.prepMinutes}-${rest.prepMinutes + 10} min • Entrega ${formatBrl(rest.deliveryFee)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RestaurantMenuScreen(
    restaurant: Restaurant,
    cart: List<CartItem>,
    onBack: () -> Unit,
    onAddToCart: (CartItem) -> Unit,
    onOpenCart: () -> Unit
) {
    val items = remember(restaurant.id) { MockDeliveryRepository.menuFor(restaurant.id) }
    var customizingItem by remember { mutableStateOf<MenuItem?>(null) }
    val cartTotal = cart.sumOf { it.lineTotal }
    val cartCount = cart.sumOf { it.quantity }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(restaurant.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        bottomBar = {
            if (cartCount > 0) {
                Surface(
                    color = BrandRed,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCart() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$cartCount item(ns)", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Ver sacola", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(formatBrl(cartTotal), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(restaurant.address, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("★ ${restaurant.rating} • ${restaurant.prepMinutes} min • Entrega ${formatBrl(restaurant.deliveryFee)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            items(items) { menuItem ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { customizingItem = menuItem }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(menuItem.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(menuItem.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            Spacer(Modifier.height(8.dp))
                            Text(formatBrl(menuItem.price), fontWeight = FontWeight.ExtraBold, color = BrandRed, fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        FilledIconButton(
                            onClick = { customizingItem = menuItem },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BrandRed)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    customizingItem?.let { item ->
        var selectedOpts by remember(item.id) { mutableStateOf<Set<ItemOption>>(emptySet()) }
        var notes by remember(item.id) { mutableStateOf("") }
        var qty by remember(item.id) { mutableStateOf(1) }

        AlertDialog(
            onDismissRequest = { customizingItem = null },
            title = { Text(item.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.description, fontSize = 13.sp)
                    if (item.options.isNotEmpty()) {
                        Text("Adicionais:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        item.options.forEach { opt ->
                            val checked = opt in selectedOpts
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedOpts = if (checked) selectedOpts - opt else selectedOpts + opt
                                    }
                            ) {
                                Checkbox(checked = checked, onCheckedChange = {
                                    selectedOpts = if (it) selectedOpts + opt else selectedOpts - opt
                                })
                                Text("${opt.name} (+${formatBrl(opt.priceDelta)})", fontSize = 13.sp)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Observações (ex: sem cebola)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Quantidade:", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(onClick = { if (qty > 1) qty-- }) { Text("-") }
                        Text("$qty", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { qty++ }) { Text("+") }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddToCart(CartItem(item, qty, selectedOpts.toList(), notes))
                        customizingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRed)
                ) {
                    val unit = item.price + selectedOpts.sumOf { it.priceDelta }
                    Text("Adicionar • ${formatBrl(unit * qty)}")
                }
            },
            dismissButton = {
                TextButton(onClick = { customizingItem = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartCheckoutScreen(
    restaurant: Restaurant,
    cart: List<CartItem>,
    address: String,
    onAddressChange: (String) -> Unit,
    onBack: () -> Unit,
    onRemoveItem: (Int) -> Unit,
    onConfirmOrder: (String) -> Unit
) {
    var paymentMethod by remember { mutableStateOf("Pix (Mercado Pago - Simulado)") }
    val subtotal = cart.sumOf { it.lineTotal }
    val total = subtotal + restaurant.deliveryFee

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sacola", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(restaurant.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)

            OutlinedTextField(
                value = address,
                onValueChange = onAddressChange,
                label = { Text("Endereço de entrega") },
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cart.indices.toList()) { idx ->
                    val ci = cart[idx]
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${ci.quantity}x ${ci.menuItem.name}", fontWeight = FontWeight.Bold)
                                if (ci.selectedOptions.isNotEmpty()) {
                                    Text(ci.selectedOptions.joinToString { it.name }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (ci.notes.isNotBlank()) {
                                    Text("Obs: ${ci.notes}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatBrl(ci.lineTotal), fontWeight = FontWeight.Bold)
                                IconButton(onClick = { onRemoveItem(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remover", tint = BrandRed)
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Pix (Mercado Pago - Simulado)", "Cartão (Simulado)").forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(if (method.startsWith("Pix")) "Pix" else "Cartão") }
                    )
                }
            }

            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal")
                Text(formatBrl(subtotal))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Taxa de entrega")
                Text(formatBrl(restaurant.deliveryFee))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(formatBrl(total), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandRed)
            }

            Button(
                onClick = { onConfirmOrder(paymentMethod) },
                enabled = cart.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandRed)
            ) {
                Text("Fazer pedido • ${formatBrl(total)}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderTrackingScreen(
    order: Order,
    onSimulateNextStep: () -> Unit,
    onBackHome: () -> Unit
) {
    val steps = listOf(
        KitchenStatus.PENDING to "Aguardando restaurante aceitar",
        KitchenStatus.ACCEPTED to "Restaurante aceitou (despacho automático acionado)",
        KitchenStatus.PREPARING to "Pedido em preparo na cozinha",
        KitchenStatus.READY to "Pedido pronto para retirada"
    )
    val currentIdx = steps.indexOfFirst { it.first == order.kitchenStatus }.coerceAtLeast(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pedido ${order.id}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(order.restaurantName, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("Pagamento: ${order.paymentMethod}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Total: ${formatBrl(order.total)}", fontWeight = FontWeight.Bold, color = BrandRed)
                    order.prepMinutesEstimated?.let {
                        Text("Previsão de preparo: $it min", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Text("Status da cozinha", fontWeight = FontWeight.Bold, fontSize = 16.sp)

            steps.forEachIndexed { idx, (_, label) ->
                val done = idx <= currentIdx
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (done) BrandRed else Color.LightGray)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        label,
                        fontWeight = if (idx == currentIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (done) Color(0xFF3E3E3E) else Color.Gray
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            OutlinedButton(
                onClick = onSimulateNextStep,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Simular próximo status da cozinha (teste Fase 1)", color = BrandRed)
            }
        }
    }
}
