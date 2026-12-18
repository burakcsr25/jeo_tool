package com.geofield.studio.ui.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geofield.studio.data.local.dao.LayerDao
import com.geofield.studio.data.local.dao.MeasurementDao
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.ProjectEntity
import com.geofield.studio.domain.model.GeoCoordinate
import com.geofield.studio.domain.model.StructureType
import com.geofield.studio.geology_engine.CoordinateFormatters
import com.geofield.studio.geology_engine.DatumType
import com.geofield.studio.geology_engine.GeologyMathEngine
import com.geofield.studio.geology_engine.TurkishAttitudeDisplay
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import com.geofield.studio.sensors.CompassClinometerManager
import com.geofield.studio.sensors.CompassClinometerReading
import com.geofield.studio.sensors.LocationTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CompassUiState(
    val reading: CompassClinometerReading = CompassClinometerReading(),
    val attitude: TurkishAttitudeDisplay = TurkishAttitudeFormatter.format(340.0, 40.0),
    val isHeld: Boolean = false,
    val gpsCoordinate: GeoCoordinate? = null,
    val gpsAccuracyMeters: Float? = null,
    val activeDatum: DatumType = DatumType.ED50,
    val manualDeclinationDeg: Double? = null,
    val saveSuccessMessage: String? = null
)

@HiltViewModel
class CompassViewModel @Inject constructor(
    private val compassManager: CompassClinometerManager,
    private val locationTracker: LocationTracker,
    private val measurementDao: MeasurementDao,
    private val layerDao: LayerDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(CompassUiState())
    val uiState: StateFlow<CompassUiState> = _uiState.asStateFlow()

    private var locationJob: Job? = null

    init {
        startSensors()
    }

    private fun startSensors() {
        viewModelScope.launch {
            compassManager.observeReadings {
                val state = _uiState.value
                state.manualDeclinationDeg ?: state.gpsCoordinate?.let {
                    compassManager.calculateMagneticDeclination(
                        it.latitudeWgs84,
                        it.longitudeWgs84,
                        it.elevationMeters.toFloat()
                    )
                } ?: 5.5
            }.collect { reading ->
                if (!_uiState.value.isHeld) {
                    val attitude = TurkishAttitudeFormatter.format(reading.strikeRhrDeg, reading.dipDeg)
                    _uiState.update { it.copy(reading = reading, attitude = attitude) }
                }
            }
        }
    }

    fun startLocationTracking() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            locationTracker.observeLocationUpdates()
                .catch { /* İzin yoksa sessizce bekle */ }
                .collect { loc ->
                    val datum = _uiState.value.activeDatum
                    val utm = GeologyMathEngine.wgs84ToUtm(
                        latDeg = loc.latitude,
                        lonDeg = loc.longitude,
                        targetDatum = datum,
                        elevation = loc.altitude
                    )
                    val (shortE, shortN) = CoordinateFormatters.formatShortGrid(utm.easting, utm.northing)
                    _uiState.update {
                        it.copy(
                            gpsAccuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                            gpsCoordinate = GeoCoordinate(
                                latitudeWgs84 = loc.latitude,
                                longitudeWgs84 = loc.longitude,
                                elevationMeters = loc.altitude,
                                utmZone = utm.zone,
                                easting = utm.easting,
                                northing = utm.northing,
                                datum = datum,
                                shortGridEasting = shortE,
                                shortGridNorthing = shortN
                            )
                        )
                    }
                }
        }
    }

    fun toggleHold() {
        _uiState.update { it.copy(isHeld = !it.isHeld) }
    }

    fun toggleDatum() {
        val next = if (_uiState.value.activeDatum == DatumType.ED50) DatumType.WGS84 else DatumType.ED50
        _uiState.update { state ->
            val updatedCoord = state.gpsCoordinate?.let { c ->
                val utm = GeologyMathEngine.wgs84ToUtm(c.latitudeWgs84, c.longitudeWgs84, next, elevation = c.elevationMeters)
                val (sE, sN) = CoordinateFormatters.formatShortGrid(utm.easting, utm.northing)
                c.copy(
                    utmZone = utm.zone,
                    easting = utm.easting,
                    northing = utm.northing,
                    datum = next,
                    shortGridEasting = sE,
                    shortGridNorthing = sN
                )
            }
            state.copy(activeDatum = next, gpsCoordinate = updatedCoord)
        }
    }

    fun saveMeasurement(
        stationCode: String,
        structureType: StructureType,
        formationName: String,
        lithology: String,
        notes: String,
        fallbackLat: Double,
        fallbackLon: Double
    ) {
        viewModelScope.launch {
            val existingProject = layerDao.observeProjects().firstOrNull()?.firstOrNull()
            val projectId = existingProject?.id ?: layerDao.upsertProject(
                ProjectEntity(
                    name = "Varsayılan Saha Projesi",
                    regionName = "Türkiye",
                    createdAtEpochMs = System.currentTimeMillis(),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )

            val coord = _uiState.value.gpsCoordinate
            val lat = coord?.latitudeWgs84 ?: fallbackLat
            val lon = coord?.longitudeWgs84 ?: fallbackLon
            val elev = coord?.elevationMeters ?: 0.0
            val ed50 = GeologyMathEngine.wgs84ToUtm(lat, lon, DatumType.ED50, elevation = elev)
            val att = _uiState.value.attitude

            measurementDao.upsert(
                MeasurementEntity(
                    projectId = projectId,
                    layerId = null,
                    stationCode = stationCode.ifBlank { "IST-${System.currentTimeMillis() % 1000}" },
                    latitudeWgs84 = lat,
                    longitudeWgs84 = lon,
                    elevationMeters = elev,
                    utmZone = ed50.zone,
                    ed50Easting = ed50.easting,
                    ed50Northing = ed50.northing,
                    strikeDeg = att.strikeRhrDeg,
                    dipDeg = att.dipDeg,
                    dipDirectionDeg = att.dipDirectionDeg,
                    structureType = structureType.name,
                    formationName = formationName,
                    lithology = lithology,
                    notes = notes,
                    measuredAtEpochMs = System.currentTimeMillis()
                )
            )
            _uiState.update {
                it.copy(
                    isHeld = false,
                    saveSuccessMessage = "Kaydedildi: ${att.compactNotation} (${stationCode.ifBlank { "Otomatik" }})"
                )
            }
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveSuccessMessage = null) }
    }
}
