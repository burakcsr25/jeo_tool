package com.geofield.studio.ui.common

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geofield.studio.data.local.dao.MeasurementDao
import com.geofield.studio.data.local.dao.OfflineRegionDao
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.OfflineRegionEntity
import com.geofield.studio.data.map.BasemapSource
import com.geofield.studio.data.map.MbTilesDownloader
import com.geofield.studio.data.map.OfflineDownloadProgress
import com.geofield.studio.domain.model.GeoCoordinate
import com.geofield.studio.geology_engine.CoordinateFormatters
import com.geofield.studio.geology_engine.DatumType
import com.geofield.studio.geology_engine.Ed50TurkeyProfile
import com.geofield.studio.geology_engine.GeologyMathEngine
import com.geofield.studio.geology_engine.UtmPoint
import com.geofield.studio.sensors.CompassClinometerManager
import com.geofield.studio.sensors.LocationTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CameraTarget(
    val lat: Double,
    val lon: Double,
    val zoom: Double = 14.0,
    val animate: Boolean = true,
    val requestId: Long = System.nanoTime()
)

data class MapUiState(
    val selectedBasemap: BasemapSource = BasemapSource.GOOGLE_SATELLITE,
    val activeOfflineRegion: OfflineRegionEntity? = null,
    val activeDatum: DatumType = DatumType.ED50,
    val ed50Profile: Ed50TurkeyProfile = Ed50TurkeyProfile.TURKEY_STANDARD,
    val centerCoordinate: GeoCoordinate = buildDefaultCenter(39.92077, 32.85411),
    val initialCameraLat: Double = 39.92077,
    val initialCameraLon: Double = 32.85411,
    val initialCameraZoom: Double = 6.0,
    val initialCameraBearing: Double = 0.0,
    val userLocationLatLon: Pair<Double, Double>? = null,
    val isFollowingUserLocation: Boolean = false,
    val userHeadingDeg: Float = 0f,
    val metersPerDp: Double = 0.0,
    val currentZoom: Double = 6.0,
    val currentBearing: Double = 0.0,
    val pendingCameraTarget: CameraTarget? = null,
    val downloadProgress: OfflineDownloadProgress? = null
)

private fun buildDefaultCenter(lat: Double, lon: Double): GeoCoordinate {
    val utm = GeologyMathEngine.wgs84ToUtm(lat, lon, DatumType.ED50)
    val (shortE, shortN) = CoordinateFormatters.formatShortGrid(utm.easting, utm.northing)
    return GeoCoordinate(
        latitudeWgs84 = lat,
        longitudeWgs84 = lon,
        utmZone = utm.zone,
        easting = utm.easting,
        northing = utm.northing,
        datum = DatumType.ED50,
        shortGridEasting = shortE,
        shortGridNorthing = shortN
    )
}

@HiltViewModel
class MapViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mbTilesDownloader: MbTilesDownloader,
    private val locationTracker: LocationTracker,
    private val compassManager: CompassClinometerManager,
    offlineRegionDao: OfflineRegionDao,
    measurementDao: MeasurementDao
) : ViewModel() {

    private val prefs = context.getSharedPreferences("geofield_map_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(loadSavedMapState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var locationJob: Job? = null

    private fun loadSavedMapState(): MapUiState {
        val lat = prefs.getString("last_lat", null)?.toDoubleOrNull() ?: 39.92077
        val lon = prefs.getString("last_lon", null)?.toDoubleOrNull() ?: 32.85411
        val zoom = prefs.getString("last_zoom", null)?.toDoubleOrNull() ?: 6.0
        val bearing = prefs.getString("last_bearing", null)?.toDoubleOrNull() ?: 0.0
        val basemapName = prefs.getString("last_basemap", null)
        val basemap = BasemapSource.entries.firstOrNull { it.name == basemapName } ?: BasemapSource.GOOGLE_SATELLITE
        return MapUiState(
            selectedBasemap = basemap,
            centerCoordinate = buildDefaultCenter(lat, lon),
            initialCameraLat = lat,
            initialCameraLon = lon,
            initialCameraZoom = zoom,
            initialCameraBearing = bearing,
            currentZoom = zoom,
            currentBearing = bearing
        )
    }

    init {
        viewModelScope.launch {
            compassManager.observeAzimuthDegrees {
                val loc = _uiState.value.userLocationLatLon
                if (loc != null) {
                    compassManager.calculateMagneticDeclination(loc.first, loc.second)
                } else 5.5
            }.collect { heading ->
                _uiState.update { it.copy(userHeadingDeg = heading) }
            }
        }
    }

    fun startLocationTracking() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            locationTracker.observeLocationUpdates()
                .catch { /* İzin yoksa bekle */ }
                .collect { loc ->
                    val shouldFollow = _uiState.value.isFollowingUserLocation
                    val targetZoom = _uiState.value.currentZoom.coerceAtLeast(15.5)
                    _uiState.update { state ->
                        state.copy(
                            userLocationLatLon = loc.latitude to loc.longitude,
                            pendingCameraTarget = if (shouldFollow) {
                                CameraTarget(loc.latitude, loc.longitude, zoom = targetZoom)
                            } else {
                                state.pendingCameraTarget
                            }
                        )
                    }
                }
        }
    }

    fun enableFollowAndCenterLocation() {
        _uiState.update { state ->
            val loc = state.userLocationLatLon
            val targetZoom = state.currentZoom.coerceAtLeast(15.5)
            state.copy(
                isFollowingUserLocation = true,
                pendingCameraTarget = loc?.let { CameraTarget(it.first, it.second, zoom = targetZoom) }
                    ?: state.pendingCameraTarget
            )
        }
    }

    fun onUserPanGesture() {
        if (_uiState.value.isFollowingUserLocation) {
            _uiState.update { it.copy(isFollowingUserLocation = false) }
        }
    }

    val offlineRegions: StateFlow<List<OfflineRegionEntity>> = offlineRegionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val measurements: StateFlow<List<MeasurementEntity>> = measurementDao.observeByProject(1L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onCameraMoved(
        lat: Double,
        lon: Double,
        zoom: Double,
        metersPerDp: Double,
        bearing: Double = _uiState.value.currentBearing
    ) {
        prefs.edit()
            .putString("last_lat", lat.toString())
            .putString("last_lon", lon.toString())
            .putString("last_zoom", zoom.toString())
            .putString("last_bearing", bearing.toString())
            .apply()

        val state = _uiState.value
        val utm = GeologyMathEngine.wgs84ToUtm(
            latDeg = lat,
            lonDeg = lon,
            targetDatum = state.activeDatum,
            ed50Profile = state.ed50Profile
        )
        val (shortE, shortN) = CoordinateFormatters.formatShortGrid(utm.easting, utm.northing)
        _uiState.update {
            it.copy(
                currentZoom = zoom,
                currentBearing = bearing,
                initialCameraLat = lat,
                initialCameraLon = lon,
                initialCameraZoom = zoom,
                initialCameraBearing = bearing,
                metersPerDp = metersPerDp,
                centerCoordinate = GeoCoordinate(
                    latitudeWgs84 = lat,
                    longitudeWgs84 = lon,
                    utmZone = utm.zone,
                    easting = utm.easting,
                    northing = utm.northing,
                    datum = state.activeDatum,
                    shortGridEasting = shortE,
                    shortGridNorthing = shortN
                )
            )
        }
    }

    fun selectBasemap(source: BasemapSource) {
        prefs.edit().putString("last_basemap", source.name).apply()
        _uiState.update { it.copy(selectedBasemap = source, activeOfflineRegion = null) }
    }

    fun selectOfflineRegion(region: OfflineRegionEntity) {
        _uiState.update {
            it.copy(
                activeOfflineRegion = region,
                pendingCameraTarget = CameraTarget(
                    lat = (region.minLat + region.maxLat) / 2.0,
                    lon = (region.minLon + region.maxLon) / 2.0,
                    zoom = region.minZoom.toDouble().coerceAtLeast(11.0)
                )
            )
        }
    }

    fun toggleDatum() {
        val next = if (_uiState.value.activeDatum == DatumType.ED50) DatumType.WGS84 else DatumType.ED50
        _uiState.update { it.copy(activeDatum = next) }
        val c = _uiState.value.centerCoordinate
        onCameraMoved(c.latitudeWgs84, c.longitudeWgs84, _uiState.value.currentZoom, _uiState.value.metersPerDp)
    }

    fun goToWgs84(lat: Double, lon: Double, zoom: Double = 15.0) {
        _uiState.update {
            it.copy(pendingCameraTarget = CameraTarget(lat, lon, zoom))
        }
    }

    fun goToUtm(easting: Double, northing: Double, zone: Int, datum: DatumType, zoom: Double = 15.0) {
        val (lat, lon) = GeologyMathEngine.utmToWgs84(
            UtmPoint(easting = easting, northing = northing, zone = zone, datum = datum),
            ed50Profile = _uiState.value.ed50Profile
        )
        goToWgs84(lat, lon, zoom)
    }

    fun onCameraTargetConsumed() {
        _uiState.update { it.copy(pendingCameraTarget = null) }
    }

    fun startOfflineDownload(
        regionName: String,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        minZoom: Int,
        maxZoom: Int
    ) {
        val source = _uiState.value.selectedBasemap
        viewModelScope.launch {
            mbTilesDownloader.downloadRegion(
                regionName = regionName,
                source = source,
                minLat = minLat,
                maxLat = maxLat,
                minLon = minLon,
                maxLon = maxLon,
                minZoom = minZoom,
                maxZoom = maxZoom
            ).collect { progress ->
                _uiState.update { it.copy(downloadProgress = progress) }
            }
        }
    }

    fun dismissDownloadProgress() {
        _uiState.update { it.copy(downloadProgress = null) }
    }
}
