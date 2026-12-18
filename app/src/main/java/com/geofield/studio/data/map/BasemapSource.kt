package com.geofield.studio.data.map

enum class BasemapSource(
    val displayName: String,
    val tileUrlTemplate: String,
    val attribution: String,
    val maxZoom: Int = 19
) {
    GOOGLE_SATELLITE(
        displayName = "Google Uydu (HD)",
        tileUrlTemplate = "https://mt1.google.com/vt/lyrs=s&x={x}&y={y}&z={z}",
        attribution = "© Google Satellite",
        maxZoom = 20
    ),
    ESRI_SATELLITE(
        displayName = "Esri Uydu (World Imagery)",
        tileUrlTemplate = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
        attribution = "© Esri World Imagery",
        maxZoom = 18
    ),
    GOOGLE_HYBRID(
        displayName = "Uydu + Yollar/Yerler",
        tileUrlTemplate = "https://mt1.google.com/vt/lyrs=y&x={x}&y={y}&z={z}",
        attribution = "© Google Hybrid",
        maxZoom = 20
    ),
    OPENTOPOMAP(
        displayName = "Topoğrafik (Eşyükselti)",
        tileUrlTemplate = "https://tile.opentopomap.org/{z}/{x}/{y}.png",
        attribution = "© OpenTopoMap (CC-BY-SA)",
        maxZoom = 17
    ),
    HILLSHADE(
        displayName = "Arazi Kabartma (Hillshade)",
        tileUrlTemplate = "https://server.arcgisonline.com/ArcGIS/rest/services/Elevation/World_Hillshade/MapServer/tile/{z}/{y}/{x}",
        attribution = "© Esri World Hillshade",
        maxZoom = 16
    ),
    OSM_STANDARD(
        displayName = "Sokak / Genel Harita",
        tileUrlTemplate = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
        attribution = "© OpenStreetMap contributors",
        maxZoom = 19
    )
}
