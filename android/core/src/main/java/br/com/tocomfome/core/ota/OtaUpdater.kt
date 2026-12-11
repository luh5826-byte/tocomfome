package br.com.tocomfome.core.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.tocomfome.core.net.PanelApiClient
import br.com.tocomfome.core.theme.BrandRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OtaRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

object OtaChecker {
    suspend fun check(appKey: String, currentVersionCode: Int): OtaRelease? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("${PanelApiClient.BASE_URL}/api/ota").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            val body = try {
                if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
            } finally {
                conn.disconnect()
            } ?: return@withContext null

            val obj = JSONObject(body).optJSONObject(appKey) ?: return@withContext null
            val remoteCode = obj.optInt("versionCode", 0)
            if (remoteCode > currentVersionCode) {
                OtaRelease(
                    versionCode = remoteCode,
                    versionName = obj.optString("versionName", "nova"),
                    apkUrl = obj.optString("apkUrl", ""),
                    notes = obj.optString("notes", "Nova atualização disponível.")
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Diálogo OTA seguindo a identidade visual oficial do TôComFome (#EA1D2C).
 */
@Composable
fun OtaUpdateHost(appKey: String, currentVersionCode: Int = 1) {
    val context: Context = LocalContext.current
    var availableRelease by remember { mutableStateOf<OtaRelease?>(null) }

    LaunchedEffect(appKey) {
        availableRelease = OtaChecker.check(appKey, currentVersionCode)
    }

    availableRelease?.let { rel ->
        AlertDialog(
            onDismissRequest = { availableRelease = null },
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    "Nova versão do TôComFome (${rel.versionName})",
                    color = BrandRed,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(rel.notes)
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rel.apkUrl.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rel.apkUrl))
                            context.startActivity(intent)
                        }
                        availableRelease = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Atualizar agora", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { availableRelease = null }) {
                    Text("Depois")
                }
            }
        )
    }
}
