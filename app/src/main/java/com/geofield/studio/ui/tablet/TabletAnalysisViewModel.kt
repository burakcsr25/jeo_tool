package com.geofield.studio.ui.tablet

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geofield.studio.data.elevation.SrtmHgtReader
import com.geofield.studio.data.export.CsvExporter
import com.geofield.studio.data.export.GeoJsonSerializer
import com.geofield.studio.data.export.KmlKmzExporter
import com.geofield.studio.data.local.dao.LayerDao
import com.geofield.studio.data.local.dao.MeasurementDao
import com.geofield.studio.data.local.dao.VectorFeatureDao
import java.io.File
import com.geofield.studio.data.local.entity.MapLayerEntity
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.ProjectEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.domain.model.CrossSectionProfile
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.domain.model.StructureType
import com.geofield.studio.geology_engine.ApparentDipResult
import com.geofield.studio.geology_engine.DatumType
import com.geofield.studio.geology_engine.GeologyMathEngine
import com.geofield.studio.geology_engine.ThreePointPlaneResult
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import com.geofield.studio.geology_engine.UtmPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class DrawingToolMode {
    PAN_NAVIGATE,
    DRAW_FORMATION_POLYGON,
    DRAW_FAULT_LINE,
    DRAW_CROSS_SECTION,
    MEASURE_DISTANCE,
    ADD_BEDDING_POINT,
    MOVE_FEATURE
}

data class TabletAnalysisUiState(
    val drawingMode: DrawingToolMode = DrawingToolMode.PAN_NAVIGATE,
    val palmRejectionEnabled: Boolean = false,
    val isToolbarCompact: Boolean = false,
    val isLayerDrawerOpen: Boolean = true,
    val showAnalysisPanel: Boolean = false,
    val activeAnalysisTab: Int = 0, // 0: 3-Nokta & Görünür Eğim, 1: Topoğrafik Kesit
    val threePointResult: ThreePointPlaneResult? = null,
    val threePointError: String? = null,
    val apparentDipResult: ApparentDipResult? = null,
    val crossSectionProfile: CrossSectionProfile? = null,
    val verticalExaggeration: Float = 2.0f,
    val demDirectoryPath: String = "",
    val crossSectionStartPoint: LatLonAlt? = null,
    val crossSectionEndPoint: LatLonAlt? = null,
    val isCrossSectionLoading: Boolean = false,
    val isCurrentCrossSectionSaved: Boolean = false,
    val measurePoints: List<LatLonAlt> = emptyList(),
    val measuredDistanceMeters: Double? = null,
    val measuredAreaSqMeters: Double? = null,
    val pendingBeddingTapLatLon: LatLonAlt? = null,
    val editingFeature: VectorFeatureEntity? = null,
    val editingMeasurement: MeasurementEntity? = null,
    val movingFeature: VectorFeatureEntity? = null,
    val movingMeasurement: MeasurementEntity? = null
)

@HiltViewModel
class TabletAnalysisViewModel @Inject constructor(
    private val layerDao: LayerDao,
    private val measurementDao: MeasurementDao,
    private val vectorFeatureDao: VectorFeatureDao,
    private val srtmHgtReader: SrtmHgtReader,
    private val kmlKmzExporter: KmlKmzExporter,
    private val geoJsonSerializer: GeoJsonSerializer,
    private val csvExporter: CsvExporter
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(
        TabletAnalysisUiState(demDirectoryPath = srtmHgtReader.getDemDirectoryPath())
    )
    val uiState: StateFlow<TabletAnalysisUiState> = _uiState.asStateFlow()

    val layers: StateFlow<List<MapLayerEntity>> = layerDao.observeLayers(1L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vectorFeatures: StateFlow<List<VectorFeatureEntity>> = vectorFeatureDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        ensureDefaultProjectAndLayers()
    }

    private fun ensureDefaultProjectAndLayers() {
        viewModelScope.launch {
            val projects = layerDao.observeProjects().firstOrNull().orEmpty()
            val projectId = if (projects.isEmpty()) {
                layerDao.upsertProject(
                    ProjectEntity(
                        name = "Varsayılan Saha Projesi",
                        regionName = "Türkiye",
                        createdAtEpochMs = System.currentTimeMillis(),
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            } else {
                projects.first().id
            }

            val existingLayers = layerDao.observeLayers(projectId).firstOrNull().orEmpty()
            if (existingLayers.isEmpty()) {
                layerDao.upsertLayer(
                    MapLayerEntity(
                        projectId = projectId,
                        name = "Formasyon Sınırları",
                        layerType = "FORMATION_POLYGON",
                        strokeColorHex = "#E65100",
                        fillColorHex = "#40FF9800",
                        zOrder = 1
                    )
                )
                layerDao.upsertLayer(
                    MapLayerEntity(
                        projectId = projectId,
                        name = "Fay Hatları",
                        layerType = "FAULT_LINE",
                        strokeColorHex = "#D50000",
                        fillColorHex = "#00000000",
                        zOrder = 2
                    )
                )
                layerDao.upsertLayer(
                    MapLayerEntity(
                        projectId = projectId,
                        name = "Kesit Hatları (A-B)",
                        layerType = "CROSS_SECTION",
                        strokeColorHex = "#1565C0",
                        fillColorHex = "#00000000",
                        zOrder = 3
                    )
                )
            }
        }
    }

    fun setDrawingMode(mode: DrawingToolMode) {
        _uiState.update { it.copy(drawingMode = mode) }
    }

    fun togglePalmRejection() {
        _uiState.update { it.copy(palmRejectionEnabled = !it.palmRejectionEnabled) }
    }

    fun toggleToolbarCompact() {
        _uiState.update { it.copy(isToolbarCompact = !it.isToolbarCompact) }
    }

    fun toggleLayerDrawer() {
        _uiState.update { it.copy(isLayerDrawerOpen = !it.isLayerDrawerOpen) }
    }

    fun toggleAnalysisPanel(open: Boolean? = null, tab: Int? = null) {
        _uiState.update {
            it.copy(
                showAnalysisPanel = open ?: !it.showAnalysisPanel,
                activeAnalysisTab = tab ?: it.activeAnalysisTab
            )
        }
    }

    fun toggleLayerVisibility(layer: MapLayerEntity) {
        viewModelScope.launch {
            layerDao.setLayerVisibility(layer.id, !layer.isVisible)
        }
    }

    fun deleteLayer(layer: MapLayerEntity) {
        viewModelScope.launch {
            layerDao.deleteLayer(layer)
        }
    }

    fun deleteVectorFeature(feature: VectorFeatureEntity) {
        viewModelScope.launch {
            vectorFeatureDao.delete(feature)
        }
    }

    fun deleteMeasurement(measurement: com.geofield.studio.data.local.entity.MeasurementEntity) {
        viewModelScope.launch {
            measurementDao.delete(measurement)
        }
    }

    fun clearMeasuredDistance() {
        _uiState.update {
            it.copy(measurePoints = emptyList(), measuredDistanceMeters = null, measuredAreaSqMeters = null)
        }
    }

    fun addMeasurePoint(pt: LatLonAlt) {
        val updated = _uiState.value.measurePoints + pt
        var totalMeters = 0.0
        for (i in 0 until updated.lastIndex) {
            totalMeters += haversineMeters(
                updated[i].lat, updated[i].lon,
                updated[i + 1].lat, updated[i + 1].lon
            )
        }
        val areaSqM = if (updated.size >= 3) calculatePolygonAreaSqMeters(updated) else null
        _uiState.update {
            it.copy(
                measurePoints = updated,
                measuredDistanceMeters = if (updated.size >= 2) totalMeters else 0.0,
                measuredAreaSqMeters = areaSqM
            )
        }
    }

    fun undoMeasurePoint() {
        val current = _uiState.value.measurePoints
        if (current.isEmpty()) return
        val updated = current.dropLast(1)
        if (updated.isEmpty()) {
            clearMeasuredDistance()
            return
        }
        var totalMeters = 0.0
        for (i in 0 until updated.lastIndex) {
            totalMeters += haversineMeters(
                updated[i].lat, updated[i].lon,
                updated[i + 1].lat, updated[i + 1].lon
            )
        }
        val areaSqM = if (updated.size >= 3) calculatePolygonAreaSqMeters(updated) else null
        _uiState.update {
            it.copy(
                measurePoints = updated,
                measuredDistanceMeters = if (updated.size >= 2) totalMeters else 0.0,
                measuredAreaSqMeters = areaSqM
            )
        }
    }

    fun saveMeasureAsLayerFeature() {
        val pts = _uiState.value.measurePoints
        if (pts.size < 2) return
        viewModelScope.launch {
            val currentLayers = layers.value
            val isPolygon = pts.size >= 3
            val targetLayer = currentLayers.firstOrNull {
                it.layerType == if (isPolygon) "FORMATION_POLYGON" else "FAULT_LINE"
            } ?: currentLayers.firstOrNull() ?: return@launch

            val finalCoords = if (isPolygon && pts.first() != pts.last()) pts + pts.first() else pts
            val label = if (isPolygon) "Ölçülen_Alan_${System.currentTimeMillis() % 1000}" else "Ölçülen_Hat_${System.currentTimeMillis() % 1000}"

            vectorFeatureDao.upsert(
                VectorFeatureEntity(
                    layerId = targetLayer.id,
                    name = label,
                    geometryType = if (isPolygon) "POLYGON" else "POLYLINE",
                    coordinatesJson = json.encodeToString(finalCoords),
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
            clearMeasuredDistance()
        }
    }

    fun onMapTappedForBedding(pt: LatLonAlt) {
        _uiState.update { it.copy(pendingBeddingTapLatLon = pt) }
    }

    fun dismissBeddingDialog() {
        _uiState.update { it.copy(pendingBeddingTapLatLon = null) }
    }

    fun saveManualBeddingMeasurement(
        stationCode: String,
        strikeRhrDeg: Double,
        dipDeg: Double,
        structureType: StructureType,
        formationName: String,
        lithology: String,
        notes: String
    ) {
        val tap = _uiState.value.pendingBeddingTapLatLon ?: return
        viewModelScope.launch {
            val projectId = layerDao.observeProjects().firstOrNull()?.firstOrNull()?.id ?: 1L
            val ed50 = GeologyMathEngine.wgs84ToUtm(tap.lat, tap.lon, DatumType.ED50, elevation = tap.alt)
            val att = TurkishAttitudeFormatter.format(strikeRhrDeg, dipDeg)

            measurementDao.upsert(
                MeasurementEntity(
                    projectId = projectId,
                    layerId = null,
                    stationCode = stationCode.ifBlank { "TBK-${System.currentTimeMillis() % 1000}" },
                    latitudeWgs84 = tap.lat,
                    longitudeWgs84 = tap.lon,
                    elevationMeters = tap.alt,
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
            _uiState.update { it.copy(pendingBeddingTapLatLon = null) }
        }
    }

    private fun calculatePolygonAreaSqMeters(pts: List<LatLonAlt>): Double {
        if (pts.size < 3) return 0.0
        val utmPts = pts.map { GeologyMathEngine.wgs84ToUtm(it.lat, it.lon, DatumType.WGS84) }
        var sum = 0.0
        for (i in utmPts.indices) {
            val p1 = utmPts[i]
            val p2 = utmPts[(i + 1) % utmPts.size]
            sum += (p1.easting * p2.northing) - (p2.easting * p1.northing)
        }
        return kotlin.math.abs(sum) / 2.0
    }

    fun addLayer(name: String, layerType: String, strokeColorHex: String) {
        viewModelScope.launch {
            val projectId = layerDao.observeProjects().firstOrNull()?.firstOrNull()?.id ?: 1L
            layerDao.upsertLayer(
                MapLayerEntity(
                    projectId = projectId,
                    name = name,
                    layerType = layerType,
                    strokeColorHex = strokeColorHex
                )
            )
        }
    }

    fun onDrawnCoordinatesCompleted(coords: List<LatLonAlt>) {
        if (coords.size < 2) return
        val mode = _uiState.value.drawingMode
        viewModelScope.launch {
            val currentLayers = layers.value
            when (mode) {
                DrawingToolMode.DRAW_FORMATION_POLYGON -> {
                    val targetLayer = currentLayers.firstOrNull { it.layerType == "FORMATION_POLYGON" }
                        ?: currentLayers.firstOrNull() ?: return@launch
                    val closed = if (coords.first() != coords.last()) coords + coords.first() else coords
                    vectorFeatureDao.upsert(
                        VectorFeatureEntity(
                            layerId = targetLayer.id,
                            name = "Formasyon_${System.currentTimeMillis() % 1000}",
                            geometryType = "POLYGON",
                            coordinatesJson = json.encodeToString(closed),
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
                DrawingToolMode.DRAW_FAULT_LINE -> {
                    val targetLayer = currentLayers.firstOrNull { it.layerType == "FAULT_LINE" }
                        ?: currentLayers.firstOrNull() ?: return@launch
                    vectorFeatureDao.upsert(
                        VectorFeatureEntity(
                            layerId = targetLayer.id,
                            name = "Fay_${System.currentTimeMillis() % 1000}",
                            geometryType = "POLYLINE",
                            coordinatesJson = json.encodeToString(coords),
                            faultType = "NORMAL",
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
                DrawingToolMode.DRAW_CROSS_SECTION -> {
                    val targetLayer = currentLayers.firstOrNull { it.layerType == "CROSS_SECTION" }
                        ?: currentLayers.firstOrNull()
                    if (targetLayer != null) {
                        vectorFeatureDao.upsert(
                            VectorFeatureEntity(
                                layerId = targetLayer.id,
                                name = "Kesit A-B",
                                geometryType = "POLYLINE",
                                coordinatesJson = json.encodeToString(listOf(coords.first(), coords.last())),
                                createdAtEpochMs = System.currentTimeMillis()
                            )
                        )
                    }
                    val profile = withContext(Dispatchers.IO) {
                        srtmHgtReader.buildCrossSection(coords.first(), coords.last())
                    }
                    _uiState.update {
                        it.copy(
                            crossSectionProfile = profile,
                            showAnalysisPanel = true,
                            activeAnalysisTab = 1
                        )
                    }
                }
                DrawingToolMode.MEASURE_DISTANCE -> {
                    var totalMeters = 0.0
                    for (i in 0 until coords.lastIndex) {
                        totalMeters += haversineMeters(
                            coords[i].lat, coords[i].lon,
                            coords[i + 1].lat, coords[i + 1].lon
                        )
                    }
                    _uiState.update { it.copy(measuredDistanceMeters = totalMeters) }
                }
                DrawingToolMode.PAN_NAVIGATE,
                DrawingToolMode.ADD_BEDDING_POINT,
                DrawingToolMode.MOVE_FEATURE -> Unit
            }
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        return 2 * r * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
    }

    fun solveThreePoint(
        p1: UtmPoint,
        p2: UtmPoint,
        p3: UtmPoint
    ) {
        try {
            val result = GeologyMathEngine.solveThreePointProblem(p1, p2, p3)
            _uiState.update { it.copy(threePointResult = result, threePointError = null) }
        } catch (e: Exception) {
            _uiState.update { it.copy(threePointResult = null, threePointError = e.message) }
        }
    }

    fun calculateApparentDip(
        trueDipDeg: Double,
        strikeRhrDeg: Double,
        sectionTrendDeg: Double
    ) {
        val result = GeologyMathEngine.calculateApparentDip(trueDipDeg, strikeRhrDeg, sectionTrendDeg)
        _uiState.update { it.copy(apparentDipResult = result) }
    }

    fun setVerticalExaggeration(ve: Float) {
        _uiState.update { it.copy(verticalExaggeration = ve) }
    }

    fun startAddCrossSectionMode() {
        _uiState.update {
            it.copy(
                drawingMode = DrawingToolMode.DRAW_CROSS_SECTION,
                crossSectionStartPoint = null,
                crossSectionEndPoint = null,
                showAnalysisPanel = false
            )
        }
    }

    fun cancelCrossSectionPick() {
        _uiState.update {
            it.copy(
                drawingMode = DrawingToolMode.PAN_NAVIGATE,
                crossSectionStartPoint = null,
                crossSectionEndPoint = null
            )
        }
    }

    fun onMapTappedForCrossSection(pt: LatLonAlt) {
        val currentStart = _uiState.value.crossSectionStartPoint
        if (currentStart == null) {
            _uiState.update { it.copy(crossSectionStartPoint = pt) }
        } else {
            _uiState.update {
                it.copy(
                    crossSectionEndPoint = pt,
                    drawingMode = DrawingToolMode.PAN_NAVIGATE,
                    isCrossSectionLoading = true,
                    isCurrentCrossSectionSaved = false,
                    showAnalysisPanel = true,
                    activeAnalysisTab = 1
                )
            }
            viewModelScope.launch {
                val profile = withContext(Dispatchers.IO) {
                    srtmHgtReader.buildCrossSection(currentStart, pt)
                }
                _uiState.update {
                    it.copy(
                        crossSectionProfile = profile,
                        isCrossSectionLoading = false,
                        isCurrentCrossSectionSaved = false
                    )
                }
            }
        }
    }

    fun saveCurrentCrossSection() {
        val profile = _uiState.value.crossSectionProfile ?: return
        val start = _uiState.value.crossSectionStartPoint
            ?: profile.samples.firstOrNull()?.let { LatLonAlt(it.lat, it.lon, it.elevationMeters) }
            ?: return
        val end = _uiState.value.crossSectionEndPoint
            ?: profile.samples.lastOrNull()?.let { LatLonAlt(it.lat, it.lon, it.elevationMeters) }
            ?: return

        viewModelScope.launch {
            val currentLayers = layers.value
            val targetLayer = currentLayers.firstOrNull { it.layerType == "CROSS_SECTION" }
                ?: run {
                    val projectId = layerDao.observeProjects().firstOrNull()?.firstOrNull()?.id ?: 1L
                    val newId = layerDao.upsertLayer(
                        MapLayerEntity(
                            projectId = projectId,
                            name = "Kesit Hatları (A-B)",
                            layerType = "CROSS_SECTION",
                            strokeColorHex = "#1565C0",
                            fillColorHex = "#00000000",
                            zOrder = 3
                        )
                    )
                    MapLayerEntity(
                        id = newId,
                        projectId = projectId,
                        name = "Kesit Hatları (A-B)",
                        layerType = "CROSS_SECTION"
                    )
                }

            val profileJson = json.encodeToString(profile)
            val distLabel = if (profile.totalLengthMeters >= 1000.0) {
                String.format(java.util.Locale.US, "%.2f km", profile.totalLengthMeters / 1000.0)
            } else {
                "${profile.totalLengthMeters.toInt()} m"
            }

            vectorFeatureDao.upsert(
                VectorFeatureEntity(
                    layerId = targetLayer.id,
                    name = "Kesit A-B ($distLabel)",
                    geometryType = "POLYLINE",
                    coordinatesJson = json.encodeToString(listOf(start, end)),
                    propertiesJson = profileJson,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(isCurrentCrossSectionSaved = true) }
        }
    }

    fun openCrossSectionFeature(feature: VectorFeatureEntity) {
        val savedProfile = runCatching {
            if (feature.propertiesJson.startsWith("{") && feature.propertiesJson.contains("samples")) {
                json.decodeFromString<CrossSectionProfile>(feature.propertiesJson)
            } else null
        }.getOrNull()

        if (savedProfile != null) {
            _uiState.update {
                it.copy(
                    crossSectionProfile = savedProfile,
                    crossSectionStartPoint = savedProfile.samples.firstOrNull()?.let { s -> LatLonAlt(s.lat, s.lon) },
                    crossSectionEndPoint = savedProfile.samples.lastOrNull()?.let { s -> LatLonAlt(s.lat, s.lon) },
                    isCurrentCrossSectionSaved = true,
                    isCrossSectionLoading = false,
                    showAnalysisPanel = true,
                    activeAnalysisTab = 1,
                    editingFeature = null
                )
            }
            return
        }

        val pts = runCatching {
            json.decodeFromString<List<LatLonAlt>>(feature.coordinatesJson)
        }.getOrDefault(emptyList())
        if (pts.size >= 2) {
            _uiState.update {
                it.copy(
                    crossSectionStartPoint = pts.first(),
                    crossSectionEndPoint = pts.last(),
                    isCrossSectionLoading = true,
                    isCurrentCrossSectionSaved = true,
                    showAnalysisPanel = true,
                    activeAnalysisTab = 1,
                    editingFeature = null
                )
            }
            viewModelScope.launch {
                val profile = withContext(Dispatchers.IO) {
                    srtmHgtReader.buildCrossSection(pts.first(), pts.last())
                }
                _uiState.update { it.copy(crossSectionProfile = profile, isCrossSectionLoading = false) }
            }
        }
    }

    suspend fun exportKmz(): File = withContext(Dispatchers.IO) {
        val measurements = measurementDao.observeByProject(1L).firstOrNull().orEmpty()
        val features = vectorFeatureDao.observeAll().firstOrNull().orEmpty()
        kmlKmzExporter.exportToKmz("GeoField Studio Projesi", measurements, features)
    }

    suspend fun exportGeoJson(): File = withContext(Dispatchers.IO) {
        val measurements = measurementDao.observeByProject(1L).firstOrNull().orEmpty()
        val features = vectorFeatureDao.observeAll().firstOrNull().orEmpty()
        geoJsonSerializer.exportToGeoJson(measurements, features)
    }

    suspend fun exportCsv(): File = withContext(Dispatchers.IO) {
        val measurements = measurementDao.observeByProject(1L).firstOrNull().orEmpty()
        csvExporter.exportMeasurementsToCsv(measurements)
    }

    suspend fun importLayerFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val drafts = geoJsonSerializer.importFromUri(uri)
        if (drafts.isEmpty()) return@withContext 0
        val projectId = layerDao.observeProjects().firstOrNull()?.firstOrNull()?.id ?: 1L
        val newLayerId = layerDao.upsertLayer(
            MapLayerEntity(
                projectId = projectId,
                name = "İçe Aktarılan (${drafts.size})",
                layerType = "IMPORTED",
                strokeColorHex = "#6A1B9A",
                fillColorHex = "#406A1B9A"
            )
        )
        drafts.forEach { d ->
            vectorFeatureDao.upsert(
                VectorFeatureEntity(
                    layerId = newLayerId,
                    name = d.name,
                    geometryType = d.geometryType,
                    coordinatesJson = json.encodeToString(d.coordinates),
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        drafts.size
    }

    fun selectFeatureForEdit(featureId: Long) {
        val found = vectorFeatures.value.firstOrNull { it.id == featureId } ?: return
        val parentLayer = layers.value.firstOrNull { it.id == found.layerId }
        val isCrossSection = parentLayer?.layerType == "CROSS_SECTION" ||
            found.name.startsWith("Kesit") ||
            found.propertiesJson.contains("\"samples\"")
        if (isCrossSection) {
            openCrossSectionFeature(found)
        } else {
            _uiState.update { it.copy(editingFeature = found, editingMeasurement = null) }
        }
    }

    fun selectMeasurementForEdit(measurement: MeasurementEntity) {
        _uiState.update { it.copy(editingMeasurement = measurement, editingFeature = null) }
    }

    fun selectMeasurementByIdForEdit(measurementId: Long) {
        viewModelScope.launch {
            val found = measurementDao.observeByProject(1L).firstOrNull()?.firstOrNull { it.id == measurementId }
            if (found != null) {
                _uiState.update { it.copy(editingMeasurement = found, editingFeature = null) }
            }
        }
    }

    fun dismissEditDialog() {
        _uiState.update { it.copy(editingFeature = null, editingMeasurement = null) }
    }

    fun updateFeatureDetails(feature: VectorFeatureEntity, newName: String, newAge: String?) {
        viewModelScope.launch {
            vectorFeatureDao.upsert(
                feature.copy(
                    name = newName.ifBlank { feature.name },
                    formationAge = newAge?.takeIf { it.isNotBlank() }
                )
            )
            _uiState.update { it.copy(editingFeature = null) }
        }
    }

    fun updateMeasurementDetails(
        m: MeasurementEntity,
        newStationCode: String,
        newFormation: String,
        newLithology: String
    ) {
        viewModelScope.launch {
            measurementDao.upsert(
                m.copy(
                    stationCode = newStationCode.ifBlank { m.stationCode },
                    formationName = newFormation,
                    lithology = newLithology
                )
            )
            _uiState.update { it.copy(editingMeasurement = null) }
        }
    }

    fun startMovingFeature(feature: VectorFeatureEntity) {
        _uiState.update {
            it.copy(
                editingFeature = null,
                movingFeature = feature,
                movingMeasurement = null,
                drawingMode = DrawingToolMode.MOVE_FEATURE
            )
        }
    }

    fun startMovingMeasurement(measurement: MeasurementEntity) {
        _uiState.update {
            it.copy(
                editingMeasurement = null,
                movingMeasurement = measurement,
                movingFeature = null,
                drawingMode = DrawingToolMode.MOVE_FEATURE
            )
        }
    }

    fun completeMoveTo(target: LatLonAlt) {
        val state = _uiState.value
        viewModelScope.launch {
            state.movingFeature?.let { feature ->
                val pts = runCatching {
                    json.decodeFromString<List<LatLonAlt>>(feature.coordinatesJson)
                }.getOrDefault(emptyList())
                if (pts.isNotEmpty()) {
                    val centerLat = pts.map { it.lat }.average()
                    val centerLon = pts.map { it.lon }.average()
                    val dLat = target.lat - centerLat
                    val dLon = target.lon - centerLon
                    val shifted = pts.map { it.copy(lat = it.lat + dLat, lon = it.lon + dLon) }
                    vectorFeatureDao.upsert(feature.copy(coordinatesJson = json.encodeToString(shifted)))
                }
            }
            state.movingMeasurement?.let { m ->
                val ed50 = GeologyMathEngine.wgs84ToUtm(target.lat, target.lon, DatumType.ED50, elevation = m.elevationMeters)
                measurementDao.upsert(
                    m.copy(
                        latitudeWgs84 = target.lat,
                        longitudeWgs84 = target.lon,
                        utmZone = ed50.zone,
                        ed50Easting = ed50.easting,
                        ed50Northing = ed50.northing
                    )
                )
            }
            _uiState.update {
                it.copy(
                    movingFeature = null,
                    movingMeasurement = null,
                    drawingMode = DrawingToolMode.PAN_NAVIGATE
                )
            }
        }
    }

    fun cancelMove() {
        _uiState.update {
            it.copy(
                movingFeature = null,
                movingMeasurement = null,
                drawingMode = DrawingToolMode.PAN_NAVIGATE
            )
        }
    }
}
