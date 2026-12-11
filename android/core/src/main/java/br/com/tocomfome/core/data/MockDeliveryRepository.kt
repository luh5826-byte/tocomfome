package br.com.tocomfome.core.data

import br.com.tocomfome.core.model.*

/**
 * Repositório local da Fase 1 (dados reais de exemplo para Reserva - PR).
 * Na etapa de integração final, será substituído pela implementação Supabase sem alterar as telas.
 */
object MockDeliveryRepository {
    val categories = listOf("Todos", "Lanches", "Pizza", "Açaí", "Marmita", "Bebidas")

    val restaurants = listOf(
        Restaurant(
            id = "rest-1",
            name = "Reserva Burger & Grill",
            category = "Lanches",
            rating = 4.9,
            prepMinutes = 25,
            deliveryFee = 6.00,
            address = "Av. Coronel Rogério Borba, 412 - Centro, Reserva - PR"
        ),
        Restaurant(
            id = "rest-2",
            name = "Pizzaria Bella Reserva",
            category = "Pizza",
            rating = 4.8,
            prepMinutes = 35,
            deliveryFee = 6.00,
            address = "Rua Marcílio Dias, 180 - Centro, Reserva - PR"
        ),
        Restaurant(
            id = "rest-3",
            name = "Açaí da Praça",
            category = "Açaí",
            rating = 4.9,
            prepMinutes = 15,
            deliveryFee = 6.00,
            address = "Praça da Matriz, 55 - Centro, Reserva - PR"
        ),
        Restaurant(
            id = "rest-4",
            name = "Sabor Caseiro Marmitaria",
            category = "Marmita",
            rating = 4.7,
            prepMinutes = 20,
            deliveryFee = 6.00,
            address = "Av. Brasil, 720 - Reserva - PR"
        )
    )

    val menuItems = listOf(
        MenuItem(
            id = "item-1",
            restaurantId = "rest-1",
            category = "Hambúrgueres",
            name = "X-Reserva Artesanal",
            description = "Pão brioche, blend 180g, cheddar cremoso, bacon crocante e maionese da casa.",
            price = 28.90,
            options = listOf(
                ItemOption("opt-1", "Bacon extra", 5.00),
                ItemOption("opt-2", "Hambúrguer extra 180g", 9.00),
                ItemOption("opt-3", "Batata frita P", 8.00)
            )
        ),
        MenuItem(
            id = "item-2",
            restaurantId = "rest-1",
            category = "Hambúrgueres",
            name = "Smash Duplo Cheddar",
            description = "Dois smash burgers 90g, queijo cheddar duplo e cebola caramelizada.",
            price = 24.90,
            options = listOf(
                ItemOption("opt-1", "Bacon extra", 5.00),
                ItemOption("opt-4", "Molho barbecue", 2.50)
            )
        ),
        MenuItem(
            id = "item-3",
            restaurantId = "rest-1",
            category = "Bebidas",
            name = "Coca-Cola Lata 350ml",
            description = "Bem gelada.",
            price = 6.00
        ),
        MenuItem(
            id = "item-4",
            restaurantId = "rest-2",
            category = "Pizzas Grandes",
            name = "Calabresa Especial (8 fatias)",
            description = "Molho artesanal, mussarela, calabresa fatiada, cebola e orégano.",
            price = 52.00,
            options = listOf(
                ItemOption("opt-5", "Borda de Catupiry", 10.00),
                ItemOption("opt-6", "Borda de Cheddar", 10.00)
            )
        ),
        MenuItem(
            id = "item-5",
            restaurantId = "rest-3",
            category = "Copos",
            name = "Açaí Turbinado 500ml",
            description = "Açaí cremoso com leite condensado, leite em pó e morango.",
            price = 22.00,
            options = listOf(
                ItemOption("opt-7", "Nutella", 6.00),
                ItemOption("opt-8", "Paçoca", 2.00)
            )
        ),
        MenuItem(
            id = "item-6",
            restaurantId = "rest-4",
            category = "Marmitas",
            name = "Marmita Executiva G",
            description = "Arroz, feijão, bife acebolado, batata frita e salada.",
            price = 25.00
        )
    )

    fun menuFor(restaurantId: String): List<MenuItem> =
        menuItems.filter { it.restaurantId == restaurantId && it.isAvailable }
}
