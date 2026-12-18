package com.geofield.studio.ui.common

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.data.map.BasemapSource
import com.geofield.studio.ui.tablet.DrawingToolMode
import com.geofield.studio.ui.tablet.EditMeasurementDialog
import com.geofield.studio.ui.tablet.EditVectorFeatureDialog
import com.geofield.studio.ui.tablet.ElevationProfilePanel
import com.geofield.studio.ui.tablet.LayerManagerSidebar
import com.geofield.studio.ui.tablet.ManualBeddingDialog
import com.geofield.studio.ui.tablet.StylusDrawingToolbar
import com.geofield.studio.ui.tablet.TabletAnalysisViewModel
import com.geofield.studio.ui.tablet.ThreePointSolverPanel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MapWorkspaceScreen(
    isExpandedTablet: Boolean,
    viewModel: MapViewModel = hiltViewModel(),
    tabletViewModel: TabletAnalysisViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val offlineRegions by viewModel.offlineRegions.collectAsState()
    val measurements by viewModel.measurements.collectAsState()

    val tabletState by tabletViewModel.uiState.collectAsState()
    val layers by tabletViewModel.layers.collectAsState()
    val vectorFeatures by tabletViewModel.vectorFeatures.collectAsState()

    val savedCrossSections = remember(vectorFeatures, layers) {
        val crossLayerIds = layers.filter { it.layerType == "CROSS_SECTION" }.map { it.id }.toSet()
        vectorFeatures.filter {
            it.layerId in crossLayerIds || it.name.startsWith("Kesit") || it.propertiesJson.contains("\"samples\"")
        }
    }

    var showBasemapMenu by remember { mutableStateOf(false) }
    var showGoToDialog by remember { mutableStateOf(false) }
    var showOfflineDialog by remember { mutableStateOf(false) }
    var showImportExportDialog by remember { mutableStateOf(false) }
    var hudBottomOffsetPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    BackHandler(enabled = tabletState.showAnalysisPanel) {
        tabletViewModel.toggleAnalysisPanel(open = false)
    }

    val locationPermissions = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    LaunchedEffect(locationPermissions.allPermissionsGranted) {
        if (locationPermissions.allPermissionsGranted) {
            viewModel.startLocationTracking()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Tablet Sol Katman Yöneticisi
            if (isExpandedTablet) {
                AnimatedVisibility(visible = tabletState.isLayerDrawerOpen) {
                    LayerManagerSidebar(
                        selectedBasemap = state.selectedBasemap,
                        isOfflineActive = state.activeOfflineRegion != null,
                        layers = layers,
                        vectorFeatures = vectorFeatures,
                        measurements = measurements,
                        onSelectBasemap = viewModel::selectBasemap,
                        onToggleVisibility = tabletViewModel::toggleLayerVisibility,
                        onDeleteLayer = tabletViewModel::deleteLayer,
                        onEditFeature = { tabletViewModel.selectFeatureForEdit(it.id) },
                        onDeleteFeature = tabletViewModel::deleteVectorFeature,
                        onEditMeasurement = { tabletViewModel.selectMeasurementForEdit(it) },
                        onDeleteMeasurement = tabletViewModel::deleteMeasurement,
                        onFlyToCoordinate = { lat, lon -> viewModel.goToWgs84(lat, lon, zoom = 16.0) },
                        onAddLayer = tabletViewModel::addLayer
                    )
                }
            }

            // Orta Harita + Araçlar Alanı
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val isCompactHeight = maxHeight < 460.dp
                val hudBottomDp = with(density) { hudBottomOffsetPx.toDp() }

                MapLibreCanvas(
                    basemapSource = state.selectedBasemap,
                    activeOfflineRegion = state.activeOfflineRegion,
                    measurements = measurements,
                    vectorFeatures = vectorFeatures,
                    layers = layers,
                    measurePoints = tabletState.measurePoints,
                    crossSectionStartPoint = tabletState.crossSectionStartPoint,
                    drawingMode = tabletState.drawingMode,
                    palmRejectionEnabled = tabletState.palmRejectionEnabled,
                    userLocationLatLon = state.userLocationLatLon,
                    userHeadingDeg = state.userHeadingDeg,
                    initialLat = state.initialCameraLat,
                    initialLon = state.initialCameraLon,
                    initialZoom = state.initialCameraZoom,
                    initialBearing = state.initialCameraBearing,
                    hudBottomOffsetPx = hudBottomOffsetPx,
                    pendingCameraTarget = state.pendingCameraTarget,
                    onCameraMoved = viewModel::onCameraMoved,
                    onCameraTargetConsumed = viewModel::onCameraTargetConsumed,
                    onUserPanGesture = viewModel::onUserPanGesture,
                    onDrawingCompleted = tabletViewModel::onDrawnCoordinatesCompleted,
                    onTapForMeasure = tabletViewModel::addMeasurePoint,
                    onTapForBedding = tabletViewModel::onMapTappedForBedding,
                    onTapForCrossSection = tabletViewModel::onMapTappedForCrossSection,
                    onTapForMove = tabletViewModel::completeMoveTo,
                    onFeatureTapped = tabletViewModel::selectFeatureForEdit,
                    onMeasurementTapped = tabletViewModel::selectMeasurementByIdForEdit
                )

                // Üst Koordinat HUD Barı
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = if (isExpandedTablet) 12.dp else 8.dp, vertical = 6.dp)
                        .onSizeChanged { hudBottomOffsetPx = it.height + with(density) { 8.dp.roundToPx() } },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CoordinateHudBar(
                        coordinate = state.centerCoordinate,
                        zoom = state.currentZoom,
                        onToggleDatum = viewModel::toggleDatum
                    )

                    if (isExpandedTablet) {
                        StylusDrawingToolbar(
                            drawingMode = tabletState.drawingMode,
                            palmRejectionEnabled = tabletState.palmRejectionEnabled,
                            showAnalysisPanel = tabletState.showAnalysisPanel,
                            isCompactIconsOnly = tabletState.isToolbarCompact,
                            onToggleCompact = tabletViewModel::toggleToolbarCompact,
                            onSelectMode = { mode ->
                                if (mode == DrawingToolMode.DRAW_CROSS_SECTION) {
                                    tabletViewModel.startAddCrossSectionMode()
                                } else {
                                    tabletViewModel.setDrawingMode(mode)
                                }
                            },
                            onTogglePalmRejection = tabletViewModel::togglePalmRejection,
                            onToggleAnalysisPanel = { tabletViewModel.toggleAnalysisPanel() }
                        )
                    }

                    // Kesit A - B Nokta Seçim Rozeti
                    if (tabletState.drawingMode == DrawingToolMode.DRAW_CROSS_SECTION) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (tabletState.crossSectionStartPoint == null) {
                                        "Kesit Ekle: Haritada A noktasına dokunun"
                                    } else {
                                        "Kesit A seçildi • B noktasına dokunun"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = tabletViewModel::cancelCrossSectionPick,
                                    modifier = Modifier.height(28.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("İptal", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // Taşıma Modu Rozeti
                    if (tabletState.drawingMode == DrawingToolMode.MOVE_FEATURE) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Taşımak için haritada yeni konuma dokunun",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = tabletViewModel::cancelMove,
                                    modifier = Modifier.height(28.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("İptal", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // Cetvel: Kompakt 2 Satırlı Bilgi ve Aksiyon Barı
                    if (tabletState.measurePoints.isNotEmpty() || tabletState.drawingMode == DrawingToolMode.MEASURE_DISTANCE) {
                        val dist = tabletState.measuredDistanceMeters ?: 0.0
                        val distStr = if (dist >= 1000.0) {
                            String.format(Locale.US, "%.2f km", dist / 1000.0)
                        } else {
                            "${dist.roundToInt()} m"
                        }
                        val areaStr = tabletState.measuredAreaSqMeters?.let { area ->
                            when {
                                area >= 1_000_000.0 -> String.format(Locale.US, " • %.2f km²", area / 1_000_000.0)
                                area >= 10_000.0 -> String.format(Locale.US, " • %.2f ha", area / 10_000.0)
                                else -> " • ${area.roundToInt()} m²"
                            }
                        } ?: ""
                        val headerText = if (tabletState.measurePoints.isEmpty()) {
                            "Cetvel: Nokta koymak için haritaya dokunun"
                        } else {
                            "${tabletState.measurePoints.size} Nkt • $distStr$areaStr"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = headerText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (tabletState.measurePoints.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = tabletViewModel::undoMeasurePoint,
                                            modifier = Modifier.height(28.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("Geri Al", fontSize = 11.sp)
                                        }
                                        if (tabletState.measurePoints.size >= 2) {
                                            TextButton(
                                                onClick = tabletViewModel::saveMeasureAsLayerFeature,
                                                modifier = Modifier.height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                            ) {
                                                Text("Katmana Kaydet", fontSize = 11.sp)
                                            }
                                        }
                                        TextButton(
                                            onClick = tabletViewModel::clearMeasuredDistance,
                                            modifier = Modifier.height(28.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("Temizle", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tablet Katman Çekmecesi Aç/Kapa
                if (isExpandedTablet) {
                    FilledTonalIconButton(
                        onClick = tabletViewModel::toggleLayerDrawer,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.MenuOpen, contentDescription = "Katmanlar Paneli")
                    }
                }

                // Sağ Harita Araçları
                val btnSize = if (isCompactHeight) 36.dp else 40.dp
                val iconSize = if (isCompactHeight) 18.dp else 20.dp
                val btnSpacing = if (isCompactHeight) 4.dp else 6.dp
                val isMeasuring = tabletState.drawingMode == DrawingToolMode.MEASURE_DISTANCE
                val isCrossSection = tabletState.drawingMode == DrawingToolMode.DRAW_CROSS_SECTION

                val basemapButton: @Composable () -> Unit = {
                    Box {
                        FilledTonalIconButton(
                            onClick = { showBasemapMenu = true },
                            modifier = Modifier.size(btnSize)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Harita Altlığı", modifier = Modifier.size(iconSize))
                        }
                        DropdownMenu(
                            expanded = showBasemapMenu,
                            onDismissRequest = { showBasemapMenu = false },
                            modifier = Modifier.width(240.dp)
                        ) {
                            BasemapSource.entries.forEach { source ->
                                val isSelected = state.activeOfflineRegion == null && state.selectedBasemap == source
                                DropdownMenuItem(
                                    leadingIcon = {
                                        RadioButton(selected = isSelected, onClick = null)
                                    },
                                    text = { Text(source.displayName) },
                                    onClick = {
                                        viewModel.selectBasemap(source)
                                        showBasemapMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                val followLocationButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = {
                            if (locationPermissions.allPermissionsGranted) {
                                viewModel.startLocationTracking()
                                viewModel.enableFollowAndCenterLocation()
                            } else {
                                locationPermissions.launchMultiplePermissionRequest()
                            }
                        },
                        modifier = Modifier.size(btnSize),
                        colors = if (state.isFollowingUserLocation) {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            IconButtonDefaults.filledTonalIconButtonColors()
                        }
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Konumumu Takip Et", modifier = Modifier.size(iconSize))
                    }
                }

                val goToButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = { showGoToDialog = true },
                        modifier = Modifier.size(btnSize)
                    ) {
                        Icon(Icons.Default.EditLocationAlt, contentDescription = "Koordinata Git", modifier = Modifier.size(iconSize))
                    }
                }

                val rulerButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = {
                            tabletViewModel.setDrawingMode(
                                if (isMeasuring) DrawingToolMode.PAN_NAVIGATE else DrawingToolMode.MEASURE_DISTANCE
                            )
                        },
                        modifier = Modifier.size(btnSize),
                        colors = if (isMeasuring) {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        } else {
                            IconButtonDefaults.filledTonalIconButtonColors()
                        }
                    ) {
                        Icon(Icons.Default.Straighten, contentDescription = "Mesafe Ölç", modifier = Modifier.size(iconSize))
                    }
                }

                val crossSectionButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = {
                            if (isCrossSection) {
                                tabletViewModel.cancelCrossSectionPick()
                            } else {
                                tabletViewModel.startAddCrossSectionMode()
                            }
                        },
                        modifier = Modifier.size(btnSize),
                        colors = if (isCrossSection) {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        } else {
                            IconButtonDefaults.filledTonalIconButtonColors()
                        }
                    ) {
                        Icon(Icons.Default.Timeline, contentDescription = "Kesit Ekle", modifier = Modifier.size(iconSize))
                    }
                }

                val offlineButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = { showOfflineDialog = true },
                        modifier = Modifier.size(btnSize)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = "Çevrimdışı Harita", modifier = Modifier.size(iconSize))
                    }
                }

                val importExportButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = { showImportExportDialog = true },
                        modifier = Modifier.size(btnSize)
                    ) {
                        Icon(Icons.Default.ImportExport, contentDescription = "İçe / Dışa Aktar", modifier = Modifier.size(iconSize))
                    }
                }

                val analysisButton: @Composable () -> Unit = {
                    FilledTonalIconButton(
                        onClick = { tabletViewModel.toggleAnalysisPanel(open = true) },
                        modifier = Modifier.size(btnSize)
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = "3 Nokta & Kesit", modifier = Modifier.size(iconSize))
                    }
                }

                if (isCompactHeight) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = hudBottomDp + 6.dp, end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(btnSpacing)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(btnSpacing)) {
                            basemapButton()
                            followLocationButton()
                            goToButton()
                            rulerButton()
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(btnSpacing)) {
                            crossSectionButton()
                            offlineButton()
                            importExportButton()
                            if (!isExpandedTablet) {
                                analysisButton()
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(btnSpacing)
                    ) {
                        basemapButton()
                        followLocationButton()
                        goToButton()
                        rulerButton()
                        if (!isExpandedTablet) {
                            crossSectionButton()
                        }
                        offlineButton()
                        importExportButton()
                        if (!isExpandedTablet) {
                            analysisButton()
                        }
                    }
                }

                // Sağ Alt Dinamik Ölçek Çubuğu
                MapScaleBar(
                    metersPerDp = state.metersPerDp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 10.dp)
                )
            }

            // Tablet Sağ Analiz Paneli
            if (isExpandedTablet) {
                AnimatedVisibility(visible = tabletState.showAnalysisPanel) {
                    AnalysisPanelContent(
                        activeTab = tabletState.activeAnalysisTab,
                        defaultZone = state.centerCoordinate.utmZone,
                        defaultDatum = state.activeDatum,
                        tabletState = tabletState,
                        savedCrossSections = savedCrossSections,
                        onSelectTab = { tabletViewModel.toggleAnalysisPanel(open = true, tab = it) },
                        onClose = { tabletViewModel.toggleAnalysisPanel(open = false) },
                        onSolveThreePoint = tabletViewModel::solveThreePoint,
                        onCalculateApparentDip = tabletViewModel::calculateApparentDip,
                        onStartAddCrossSection = tabletViewModel::startAddCrossSectionMode,
                        onSaveCrossSection = tabletViewModel::saveCurrentCrossSection,
                        onOpenSavedCrossSection = tabletViewModel::openCrossSectionFeature,
                        onDeleteSavedCrossSection = tabletViewModel::deleteVectorFeature,
                        onChangeVerticalExaggeration = tabletViewModel::setVerticalExaggeration,
                        modifier = Modifier.width(380.dp).fillMaxHeight()
                    )
                }
            }
        }

        // Telefon Tam Ekran Analiz Paneli
        if (!isExpandedTablet && tabletState.showAnalysisPanel) {
            AnalysisPanelContent(
                activeTab = tabletState.activeAnalysisTab,
                defaultZone = state.centerCoordinate.utmZone,
                defaultDatum = state.activeDatum,
                tabletState = tabletState,
                savedCrossSections = savedCrossSections,
                onSelectTab = { tabletViewModel.toggleAnalysisPanel(open = true, tab = it) },
                onClose = { tabletViewModel.toggleAnalysisPanel(open = false) },
                onSolveThreePoint = tabletViewModel::solveThreePoint,
                onCalculateApparentDip = tabletViewModel::calculateApparentDip,
                onStartAddCrossSection = tabletViewModel::startAddCrossSectionMode,
                onSaveCrossSection = tabletViewModel::saveCurrentCrossSection,
                onOpenSavedCrossSection = tabletViewModel::openCrossSectionFeature,
                onDeleteSavedCrossSection = tabletViewModel::deleteVectorFeature,
                onChangeVerticalExaggeration = tabletViewModel::setVerticalExaggeration,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showGoToDialog) {
        GoToCoordinateDialog(
            defaultZone = state.centerCoordinate.utmZone,
            currentEasting = state.centerCoordinate.easting,
            currentNorthing = state.centerCoordinate.northing,
            onDismiss = { showGoToDialog = false },
            onGoToWgs84 = { lat, lon -> viewModel.goToWgs84(lat, lon) },
            onGoToUtm = { e, n, z, d -> viewModel.goToUtm(e, n, z, d) }
        )
    }

    if (showOfflineDialog) {
        OfflineDownloadDialog(
            centerLat = state.centerCoordinate.latitudeWgs84,
            centerLon = state.centerCoordinate.longitudeWgs84,
            savedRegions = offlineRegions,
            downloadProgress = state.downloadProgress,
            onStartDownload = viewModel::startOfflineDownload,
            onSelectRegion = viewModel::selectOfflineRegion,
            onDismiss = {
                viewModel.dismissDownloadProgress()
                showOfflineDialog = false
            }
        )
    }

    if (showImportExportDialog) {
        ImportExportDialog(
            tabletViewModel = tabletViewModel,
            onDismiss = { showImportExportDialog = false }
        )
    }

    tabletState.pendingBeddingTapLatLon?.let { tappedPt ->
        ManualBeddingDialog(
            tappedPoint = tappedPt,
            onDismiss = tabletViewModel::dismissBeddingDialog,
            onSave = tabletViewModel::saveManualBeddingMeasurement
        )
    }

    tabletState.editingFeature?.let { feature ->
        EditVectorFeatureDialog(
            feature = feature,
            onDismiss = tabletViewModel::dismissEditDialog,
            onSave = { newName, newAge -> tabletViewModel.updateFeatureDetails(feature, newName, newAge) },
            onMoveOnMap = { tabletViewModel.startMovingFeature(feature) },
            onDelete = {
                tabletViewModel.deleteVectorFeature(feature)
                tabletViewModel.dismissEditDialog()
            }
        )
    }

    tabletState.editingMeasurement?.let { meas ->
        EditMeasurementDialog(
            measurement = meas,
            onDismiss = tabletViewModel::dismissEditDialog,
            onSave = { code, form, lith -> tabletViewModel.updateMeasurementDetails(meas, code, form, lith) },
            onMoveOnMap = { tabletViewModel.startMovingMeasurement(meas) },
            onDelete = {
                tabletViewModel.deleteMeasurement(meas)
                tabletViewModel.dismissEditDialog()
            }
        )
    }
}

@Composable
private fun AnalysisPanelContent(
    activeTab: Int,
    defaultZone: Int,
    defaultDatum: com.geofield.studio.geology_engine.DatumType,
    tabletState: com.geofield.studio.ui.tablet.TabletAnalysisUiState,
    savedCrossSections: List<VectorFeatureEntity>,
    onSelectTab: (Int) -> Unit,
    onClose: () -> Unit,
    onSolveThreePoint: (com.geofield.studio.geology_engine.UtmPoint, com.geofield.studio.geology_engine.UtmPoint, com.geofield.studio.geology_engine.UtmPoint) -> Unit,
    onCalculateApparentDip: (Double, Double, Double) -> Unit,
    onStartAddCrossSection: () -> Unit,
    onSaveCrossSection: () -> Unit,
    onOpenSavedCrossSection: (VectorFeatureEntity) -> Unit,
    onDeleteSavedCrossSection: (VectorFeatureEntity) -> Unit,
    onChangeVerticalExaggeration: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabRow(
                    selectedTabIndex = activeTab,
                    modifier = Modifier.weight(1f)
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { onSelectTab(0) },
                        text = { Text("3 Nokta / Eğim") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { onSelectTab(1) },
                        text = { Text("Kesit Profili") }
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat")
                }
            }

            when (activeTab) {
                0 -> ThreePointSolverPanel(
                    defaultZone = defaultZone,
                    defaultDatum = defaultDatum,
                    threePointResult = tabletState.threePointResult,
                    threePointError = tabletState.threePointError,
                    apparentDipResult = tabletState.apparentDipResult,
                    onSolveThreePoint = onSolveThreePoint,
                    onCalculateApparentDip = onCalculateApparentDip
                )
                1 -> ElevationProfilePanel(
                    profile = tabletState.crossSectionProfile,
                    verticalExaggeration = tabletState.verticalExaggeration,
                    isLoading = tabletState.isCrossSectionLoading,
                    isSaved = tabletState.isCurrentCrossSectionSaved,
                    savedCrossSections = savedCrossSections,
                    onStartAddCrossSection = onStartAddCrossSection,
                    onSaveCrossSection = onSaveCrossSection,
                    onOpenSavedCrossSection = onOpenSavedCrossSection,
                    onDeleteSavedCrossSection = onDeleteSavedCrossSection,
                    onChangeVerticalExaggeration = onChangeVerticalExaggeration
                )
            }
        }
    }
}
