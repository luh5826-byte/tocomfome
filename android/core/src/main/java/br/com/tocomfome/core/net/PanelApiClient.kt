package br.com.tocomfome.core.net

import br.com.tocomfome.core.model.CartItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RemoteOffer(
    val id: String,
    val orderId: String,
    val restaurantName: String,
    val restaurantAddress: String,
    val customerAddress: String,
    val distanceKm: Double,
    val payoutBrl: Double
)

/**
 * Cliente HTTP nativo conectando os 2 APKs ao painel hospedado no Render.
 */
object PanelApiClient {
    const val BASE_URL = "https://tocomfome-web.onrender.com"

    suspend fun createOrder(
        restaurantName: String,
        address: String,
        payment: String,
        items: List<CartItem>,
        subtotal: Double,
        deliveryFee: Double
    ): String? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("restaurantName", restaurantName)
                put("customerName", "Cliente App")
                put("address", address)
                put("payment", payment)
                put("subtotal", subtotal)
                put("deliveryFee", deliveryFee)
                val arr = JSONArray()
                items.forEach { ci ->
                    arr.put(JSONObject().apply {
                        put("name", ci.menuItem.name)
                        put("qty", ci.quantity)
                        put("price", ci.unitTotal)
                        if (ci.notes.isNotBlank()) put("notes", ci.notes)
                    })
                }
                put("items", arr)
            }
            val resp = request("POST", "$BASE_URL/api/orders", payload.toString()) ?: return@withContext null
            JSONObject(resp).optJSONObject("order")?.optString("id")
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchOrderKitchenStatus(orderId: String): String? = withContext(Dispatchers.IO) {
        try {
            val resp = request("GET", "$BASE_URL/api/orders", null) ?: return@withContext null
            val arr = JSONObject(resp).optJSONArray("orders") ?: return@withContext null
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optString("id") == orderId) {
                    return@withContext obj.optString("kitchenStatus")
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchPendingOffer(): RemoteOffer? = withContext(Dispatchers.IO) {
        try {
            val resp = request("GET", "$BASE_URL/api/dispatch", null) ?: return@withContext null
            val o = JSONObject(resp).optJSONObject("offer") ?: return@withContext null
            RemoteOffer(
                id = o.getString("id"),
                orderId = o.getString("orderId"),
                restaurantName = o.getString("restaurantName"),
                restaurantAddress = o.getString("restaurantAddress"),
                customerAddress = o.getString("customerAddress"),
                distanceKm = o.optDouble("distanceKm", 1.8),
                payoutBrl = o.optDouble("payoutBrl", 6.0)
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun respondOffer(offerId: String, action: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("offerId", offerId)
                put("action", action)
                put("courierName", "Entregador App")
            }
            request("POST", "$BASE_URL/api/dispatch", body.toString()) != null
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateDeliveryStatus(orderId: String, deliveryStatus: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("id", orderId)
                put("deliveryStatus", deliveryStatus)
            }
            request("PATCH", "$BASE_URL/api/orders", body.toString()) != null
        } catch (_: Exception) {
            false
        }
    }

    private fun request(method: String, urlStr: String, jsonBody: String?): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
