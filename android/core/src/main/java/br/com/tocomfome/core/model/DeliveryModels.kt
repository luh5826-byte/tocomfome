package br.com.tocomfome.core.model

enum class OrderStatus { AWAITING_PAYMENT, PAID, ACTIVE, COMPLETED, CANCELLED }
enum class KitchenStatus { PENDING, ACCEPTED, PREPARING, READY, REJECTED }
enum class DeliveryStatus { UNASSIGNED, SEARCHING, COURIER_ASSIGNED, ARRIVED_AT_RESTAURANT, PICKED_UP, DELIVERED, FAILED_DISPATCH, OWN_COURIER }

data class Restaurant(
    val id: String,
    val name: String,
    val category: String,
    val rating: Double,
    val prepMinutes: Int,
    val deliveryFee: Double,
    val isOpen: Boolean = true,
    val address: String
)

data class MenuItem(
    val id: String,
    val restaurantId: String,
    val category: String,
    val name: String,
    val description: String,
    val price: Double,
    val isAvailable: Boolean = true,
    val options: List<ItemOption> = emptyList()
)

data class ItemOption(
    val id: String,
    val name: String,
    val priceDelta: Double
)

data class CartItem(
    val menuItem: MenuItem,
    val quantity: Int,
    val selectedOptions: List<ItemOption> = emptyList(),
    val notes: String = ""
) {
    val unitTotal: Double get() = menuItem.price + selectedOptions.sumOf { it.priceDelta }
    val lineTotal: Double get() = unitTotal * quantity
}

data class Order(
    val id: String,
    val restaurantName: String,
    val items: List<CartItem>,
    val subtotal: Double,
    val deliveryFee: Double,
    val total: Double,
    val paymentMethod: String,
    val deliveryAddress: String,
    val status: OrderStatus = OrderStatus.PAID,
    val kitchenStatus: KitchenStatus = KitchenStatus.PENDING,
    val deliveryStatus: DeliveryStatus = DeliveryStatus.UNASSIGNED,
    val prepMinutesEstimated: Int? = null
)
