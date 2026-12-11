package br.com.tocomfome.core.map

/**
 * Configuração padrão de mapas OSM + Mapbox para Reserva - PR.
 * Mesma stack utilizada no RodoCam.
 */
object MapConfig {
    const val DEFAULT_LAT = -24.6503
    const val DEFAULT_LNG = -50.8506
    const val DEFAULT_ZOOM = 14.5

    // Tile server OpenStreetMap padrão (fallback gratuito) e estilo Mapbox Streets
    const val OSM_TILE_URL = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
    const val MAPBOX_STYLE_URL = "mapbox://styles/mapbox/streets-v12"

    /**
     * Calcula distância aproximada em km (Haversine) para exibição rápida na UI.
     * No servidor, o cálculo oficial usa PostGIS (ST_Distance).
     */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * c
    }
}
