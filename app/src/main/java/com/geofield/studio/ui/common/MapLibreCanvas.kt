package com.geofield.studio.ui.common

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.Gravity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.geofield.studio.data.local.entity.MapLayerEntity
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.OfflineRegionEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.data.map.BasemapSource
import com.geofield.studio.data.map.MapLibreStyleBuilder
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import com.geofield.studio.ui.tablet.DrawingToolMode
import kotlinx.serialization.json.Json
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.io.File

@Composable
fun MapLibreCanvas(
    basemapSource: BasemapSource,
    activeOfflineRegion: OfflineRegionEntity?,
    measurements: List<MeasurementEntity>,
    vectorFeatures: List<VectorFeatureEntity>,
    layers: List<MapLayerEntity>,
    measurePoints: List<LatLonAlt>,
    crossSectionStartPoint: LatLonAlt?,
    drawingMode: DrawingToolMode,
    palmRejectionEnabled: Boolean,
    userLocationLatLon: Pair<Double, Double>?,
    userHeadingDeg: Float,
    initialLat: Double,
    initialLon: Double,
    initialZoom: Double,
    initialBearing: Double,
    hudBottomOffsetPx: Int,
    pendingCameraTarget: CameraTarget?,
    onCameraMoved: (lat: Double, lon: Double, zoom: Double, metersPerDp: Double, bearing: Double) -> Unit,
    onCameraTargetConsumed: () -> Unit,
    onUserPanGesture: () -> Unit,
    onDrawingCompleted: (List<LatLonAlt>) -> Unit,
    onTapForMeasure: (LatLonAlt) -> Unit,
    onTapForBedding: (LatLonAlt) -> Unit,
    onTapForCrossSection: (LatLonAlt) -> Unit,
    onTapForMove: (LatLonAlt) -> Unit,
    onFeatureTapped: (Long) -> Unit,
    onMeasurementTapped: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = context.resources.displayMetrics.density
    val json = remember { Json { ignoreUnknownKeys = true } }

    val currentDrawingMode by rememberUpdatedState(drawingMode)
    val currentOnTapMeasure by rememberUpdatedState(onTapForMeasure)
    val currentOnTapBedding by rememberUpdatedState(onTapForBedding)
    val currentOnTapCrossSection by rememberUpdatedState(onTapForCrossSection)
    val currentOnTapMove by rememberUpdatedState(onTapForMove)
    val currentOnFeatureTapped by rememberUpdatedState(onFeatureTapped)
    val currentOnMeasurementTapped by rememberUpdatedState(onMeasurementTapped)
    val currentOnUserPanGesture by rememberUpdatedState(onUserPanGesture)

    remember {
        MapLibre.getInstance(context.applicationContext)
        true
    }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    val arrowBitmap = remember { createNavigationArrowBitmap() }
    val strikeDipBitmap = remember { createStrikeDipSymbolBitmap() }
    val activeStrokePoints = remember { mutableStateListOf<Offset>() }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val styleJson = remember(basemapSource, activeOfflineRegion) {
        if (activeOfflineRegion != null && File(activeOfflineRegion.mbTilesFilePath).exists()) {
            MapLibreStyleBuilder.buildOfflineMbTilesStyleJson(
                mbTilesFile = File(activeOfflineRegion.mbTilesFilePath),
                minZoom = activeOfflineRegion.minZoom,
                maxZoom = activeOfflineRegion.maxZoom
            )
        } else {
            MapLibreStyleBuilder.buildOnlineStyleJson(basemapSource)
        }
    }

    LaunchedEffect(mapLibreMap, styleJson, measurements, vectorFeatures, layers) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
            val visibleLayerIds = layers.filter { it.isVisible }.map { it.id }.toSet()

            // 1. Vektör Çizimler (Poligon, Fay & Kesit Çizgileri)
            val layerById = layers.associateBy { it.id }
            val polygonFeatures = mutableListOf<Feature>()
            val lineFeatures = mutableListOf<Feature>()
            val crossSectionFeatures = mutableListOf<Feature>()

            vectorFeatures.filter { visibleLayerIds.isEmpty() || it.layerId in visibleLayerIds }.forEach { vf ->
                val coords = runCatching {
                    json.decodeFromString<List<LatLonAlt>>(vf.coordinatesJson)
                }.getOrDefault(emptyList())
                if (coords.size >= 2) {
                    val pts = coords.map { Point.fromLngLat(it.lon, it.lat) }
                    val parentLayer = layerById[vf.layerId]
                    val isCrossSection = parentLayer?.layerType == "CROSS_SECTION" ||
                        vf.name.startsWith("Kesit") ||
                        vf.propertiesJson.contains("\"samples\"")
                    val feat = if (vf.geometryType == "POLYGON" && pts.size >= 4) {
                        Feature.fromGeometry(Polygon.fromLngLats(listOf(pts))).apply {
                            addNumberProperty("featureId", vf.id)
                        }
                    } else {
                        Feature.fromGeometry(LineString.fromLngLats(pts)).apply {
                            addNumberProperty("featureId", vf.id)
                            addStringProperty("label", vf.name)
                        }
                    }
                    when {
                        vf.geometryType == "POLYGON" && pts.size >= 4 -> polygonFeatures.add(feat)
                        isCrossSection -> crossSectionFeatures.add(feat)
                        else -> lineFeatures.add(feat)
                    }
                }
            }

            style.addSource(GeoJsonSource("polygons-source", FeatureCollection.fromFeatures(polygonFeatures)))
            style.addLayer(
                FillLayer("polygons-fill", "polygons-source").withProperties(
                    PropertyFactory.fillColor("#40FF9800"),
                    PropertyFactory.fillOutlineColor("#E65100")
                )
            )

            style.addSource(GeoJsonSource("lines-source", FeatureCollection.fromFeatures(lineFeatures)))
            style.addLayer(
                LineLayer("lines-stroke", "lines-source").withProperties(
                    PropertyFactory.lineColor("#D50000"),
                    PropertyFactory.lineWidth(3f)
                )
            )

            style.addSource(GeoJsonSource("cross-sections-source", FeatureCollection.fromFeatures(crossSectionFeatures)))
            style.addLayer(
                LineLayer("cross-sections-stroke", "cross-sections-source").withProperties(
                    PropertyFactory.lineColor("#1565C0"),
                    PropertyFactory.lineWidth(4f)
                )
            )
            style.addLayer(
                SymbolLayer("cross-sections-labels", "cross-sections-source").withProperties(
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textColor("#0D47A1"),
                    PropertyFactory.textHaloColor("#FFFFFF"),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textAllowOverlap(true)
                )
            )

            // Geçici A noktası işaretçisi (Kesit A-B seçilirken)
            val startPtFeatures = crossSectionStartPoint?.let {
                listOf(Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply { addStringProperty("label", "A") })
            } ?: emptyList()
            style.addSource(GeoJsonSource("cross-start-source", FeatureCollection.fromFeatures(startPtFeatures)))
            style.addLayer(
                CircleLayer("cross-start-circle", "cross-start-source").withProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor("#1565C0"),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor("#FFFFFF")
                )
            )

            // 2. Cetvel / Alan Ölçüm Geçici Katmanı
            style.addSource(GeoJsonSource("measure-poly-source", FeatureCollection.fromFeatures(emptyArray())))
            style.addLayer(
                FillLayer("measure-poly-fill", "measure-poly-source").withProperties(
                    PropertyFactory.fillColor("#3500897B"),
                    PropertyFactory.fillOutlineColor("#00897B")
                )
            )
            style.addSource(GeoJsonSource("measure-line-source", FeatureCollection.fromFeatures(emptyArray())))
            style.addLayer(
                LineLayer("measure-line-stroke", "measure-line-source").withProperties(
                    PropertyFactory.lineColor("#00897B"),
                    PropertyFactory.lineWidth(3f)
                )
            )
            style.addSource(GeoJsonSource("measure-pts-source", FeatureCollection.fromFeatures(emptyArray())))
            style.addLayer(
                CircleLayer("measure-pts-circles", "measure-pts-source").withProperties(
                    PropertyFactory.circleRadius(6f),
                    PropertyFactory.circleColor("#00897B"),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor("#FFFFFF")
                )
            )

            // 3. Doğrultu & Eğim Sembolleri (Doğrultuya göre dönen gerçek jeoloji ikonu)
            style.addImage("strike-dip-symbol", strikeDipBitmap)
            val features = measurements.map { m ->
                val attitude = TurkishAttitudeFormatter.format(m.strikeDeg, m.dipDeg)
                Feature.fromGeometry(Point.fromLngLat(m.longitudeWgs84, m.latitudeWgs84)).apply {
                    addNumberProperty("measurementId", m.id)
                    addStringProperty("label", "${m.stationCode} (${attitude.compactNotation})")
                    addNumberProperty("strike", m.strikeDeg.toFloat())
                }
            }
            val sourceId = "measurements-source"
            style.addSource(GeoJsonSource(sourceId, FeatureCollection.fromFeatures(features)))
            style.addLayer(
                SymbolLayer("measurements-symbols", sourceId).withProperties(
                    PropertyFactory.iconImage("strike-dip-symbol"),
                    PropertyFactory.iconSize(0.85f),
                    PropertyFactory.iconRotate(Expression.get("strike")),
                    PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.8f)),
                    PropertyFactory.textColor("#111111"),
                    PropertyFactory.textHaloColor("#FFFFFF"),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textAllowOverlap(true)
                )
            )

            // 4. Kullanıcı Konumu ve Yön Oku
            style.addImage("user-heading-arrow", arrowBitmap)
            val initialLoc = userLocationLatLon?.let {
                FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(it.second, it.first)))
            } ?: FeatureCollection.fromFeatures(emptyArray())
            style.addSource(GeoJsonSource("user-location-source", initialLoc))
            style.addLayer(
                CircleLayer("user-location-halo", "user-location-source").withProperties(
                    PropertyFactory.circleRadius(15f),
                    PropertyFactory.circleColor("#402196F3")
                )
            )
            style.addLayer(
                CircleLayer("user-location-dot", "user-location-source").withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor("#1976D2"),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor("#FFFFFF")
                )
            )
            style.addLayer(
                SymbolLayer("user-heading-layer", "user-location-source").withProperties(
                    PropertyFactory.iconImage("user-heading-arrow"),
                    PropertyFactory.iconSize(0.95f),
                    PropertyFactory.iconRotate(userHeadingDeg),
                    PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true)
                )
            )
        }
    }

    // Cetvel noktalarını stili yeniden yüklemeden anlık güncelle
    LaunchedEffect(mapLibreMap, measurePoints) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        val pts = measurePoints.map { Point.fromLngLat(it.lon, it.lat) }
        style.getSourceAs<GeoJsonSource>("measure-pts-source")?.setGeoJson(
            FeatureCollection.fromFeatures(pts.map { Feature.fromGeometry(it) })
        )
        style.getSourceAs<GeoJsonSource>("measure-line-source")?.setGeoJson(
            if (pts.size >= 2) {
                FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))
            } else {
                FeatureCollection.fromFeatures(emptyArray())
            }
        )
        style.getSourceAs<GeoJsonSource>("measure-poly-source")?.setGeoJson(
            if (pts.size >= 3) {
                FeatureCollection.fromFeature(Feature.fromGeometry(Polygon.fromLngLats(listOf(pts + pts.first()))))
            } else {
                FeatureCollection.fromFeatures(emptyArray())
            }
        )
    }

    LaunchedEffect(mapLibreMap, crossSectionStartPoint) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        val startPtFeatures = crossSectionStartPoint?.let {
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)))
        } ?: FeatureCollection.fromFeatures(emptyArray())
        style.getSourceAs<GeoJsonSource>("cross-start-source")?.setGeoJson(startPtFeatures)
    }

    LaunchedEffect(mapLibreMap, userLocationLatLon, userHeadingDeg) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>("user-location-source") ?: return@LaunchedEffect
        if (userLocationLatLon != null) {
            source.setGeoJson(
                Feature.fromGeometry(Point.fromLngLat(userLocationLatLon.second, userLocationLatLon.first))
            )
        }
        val headingLayer = style.getLayerAs<SymbolLayer>("user-heading-layer")
        headingLayer?.setProperties(PropertyFactory.iconRotate(userHeadingDeg))
    }

    LaunchedEffect(mapLibreMap, hudBottomOffsetPx) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.uiSettings.isCompassEnabled = true
        map.uiSettings.compassGravity = Gravity.TOP or Gravity.START
        map.uiSettings.setCompassMargins(
            (10 * density).toInt(),
            hudBottomOffsetPx + (8 * density).toInt(),
            0,
            0
        )
    }

    LaunchedEffect(mapLibreMap, pendingCameraTarget) {
        val target = pendingCameraTarget ?: return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val position = CameraPosition.Builder()
            .target(LatLng(target.lat, target.lon))
            .zoom(target.zoom)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(position), 800)
        onCameraTargetConsumed()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapLibreMap = map
                        map.uiSettings.isCompassEnabled = true
                        map.uiSettings.compassGravity = Gravity.TOP or Gravity.START
                        map.uiSettings.setCompassMargins(
                            (10 * density).toInt(),
                            hudBottomOffsetPx + (8 * density).toInt(),
                            0,
                            0
                        )
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(initialLat, initialLon))
                            .zoom(initialZoom)
                            .bearing(initialBearing)
                            .build()
                        val initTarget = map.cameraPosition.target
                        if (initTarget != null) {
                            val mpp = map.projection.getMetersPerPixelAtLatitude(initTarget.latitude)
                            onCameraMoved(
                                initTarget.latitude,
                                initTarget.longitude,
                                map.cameraPosition.zoom,
                                mpp * density,
                                map.cameraPosition.bearing
                            )
                        }
                        map.addOnCameraMoveStartedListener { reason ->
                            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                                currentOnUserPanGesture()
                            }
                        }
                        map.addOnCameraMoveListener {
                            val target = map.cameraPosition.target ?: return@addOnCameraMoveListener
                            val mpp = map.projection.getMetersPerPixelAtLatitude(target.latitude)
                            onCameraMoved(
                                target.latitude,
                                target.longitude,
                                map.cameraPosition.zoom,
                                mpp * density,
                                map.cameraPosition.bearing
                            )
                        }
                        map.addOnMapClickListener { latLng ->
                            when (currentDrawingMode) {
                                DrawingToolMode.MEASURE_DISTANCE -> {
                                    currentOnTapMeasure(LatLonAlt(latLng.latitude, latLng.longitude))
                                    true
                                }
                                DrawingToolMode.ADD_BEDDING_POINT -> {
                                    currentOnTapBedding(LatLonAlt(latLng.latitude, latLng.longitude))
                                    true
                                }
                                DrawingToolMode.DRAW_CROSS_SECTION -> {
                                    currentOnTapCrossSection(LatLonAlt(latLng.latitude, latLng.longitude))
                                    true
                                }
                                DrawingToolMode.MOVE_FEATURE -> {
                                    currentOnTapMove(LatLonAlt(latLng.latitude, latLng.longitude))
                                    true
                                }
                                DrawingToolMode.PAN_NAVIGATE -> {
                                    val screenPt = map.projection.toScreenLocation(latLng)
                                    val measHit = map.queryRenderedFeatures(screenPt, "measurements-symbols")
                                    val measId = measHit.firstOrNull()?.getNumberProperty("measurementId")?.toLong()
                                    if (measId != null) {
                                        currentOnMeasurementTapped(measId)
                                        return@addOnMapClickListener true
                                    }
                                    val featHit = map.queryRenderedFeatures(
                                        screenPt,
                                        "cross-sections-stroke",
                                        "lines-stroke",
                                        "polygons-fill"
                                    )
                                    val featId = featHit.firstOrNull()?.getNumberProperty("featureId")?.toLong()
                                    if (featId != null) {
                                        currentOnFeatureTapped(featId)
                                        return@addOnMapClickListener true
                                    }
                                    false
                                }
                                else -> false
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Serbest Çizim Katmanı (Formasyon / Fay)
        val isFreehandDrawing = drawingMode == DrawingToolMode.DRAW_FORMATION_POLYGON ||
            drawingMode == DrawingToolMode.DRAW_FAULT_LINE

        if (isFreehandDrawing) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(drawingMode, palmRejectionEnabled) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                val allowed = !palmRejectionEnabled || change.type == PointerType.Stylus
                                if (!allowed) continue

                                if (change.pressed) {
                                    change.consume()
                                    activeStrokePoints.add(change.position)
                                } else if (activeStrokePoints.isNotEmpty()) {
                                    change.consume()
                                    val map = mapLibreMap
                                    if (map != null && activeStrokePoints.size >= 2) {
                                        val sampled = activeStrokePoints.filterIndexed { i, _ ->
                                            i == 0 || i == activeStrokePoints.lastIndex || i % 4 == 0
                                        }
                                        val geoCoords = sampled.map { offset ->
                                            val ll = map.projection.fromScreenLocation(PointF(offset.x, offset.y))
                                            LatLonAlt(ll.latitude, ll.longitude)
                                        }
                                        onDrawingCompleted(geoCoords)
                                    }
                                    activeStrokePoints.clear()
                                }
                            }
                        }
                    }
            ) {
                if (activeStrokePoints.size >= 2) {
                    val p = ComposePath().apply {
                        moveTo(activeStrokePoints.first().x, activeStrokePoints.first().y)
                        activeStrokePoints.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    val strokeColor = when (drawingMode) {
                        DrawingToolMode.DRAW_FORMATION_POLYGON -> Color(0xFFE65100)
                        DrawingToolMode.DRAW_FAULT_LINE -> Color(0xFFD50000)
                        DrawingToolMode.DRAW_CROSS_SECTION -> Color(0xFF1565C0)
                        else -> Color.Transparent
                    }
                    drawPath(p, color = strokeColor, style = Stroke(width = 4.dp.toPx()))
                }
            }
        }

        CrosshairOverlay(
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

private fun createStrikeDipSymbolBitmap(): Bitmap {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        strokeWidth = 9f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#D32F2F")
        strokeWidth = 5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    // 0° (Kuzey-Güney) doğrultu çizgisi + Doğu'ya (sağa) eğim çentiği
    canvas.drawLine(cx, 6f, cx, size - 6f, haloPaint)
    canvas.drawLine(cx, cy, cx + 18f, cy, haloPaint)
    canvas.drawLine(cx, 6f, cx, size - 6f, paint)
    canvas.drawLine(cx, cy, cx + 18f, cy, paint)
    return bmp
}

private fun createNavigationArrowBitmap(): Bitmap {
    val size = 72
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val path = Path().apply {
        moveTo(cx, 2f)
        lineTo(cx + 15f, 26f)
        lineTo(cx + 5f, 22f)
        lineTo(cx - 5f, 22f)
        lineTo(cx - 15f, 26f)
        close()
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1976D2")
        style = Paint.Style.FILL
    }
    canvas.drawPath(path, strokePaint)
    canvas.drawPath(path, fillPaint)
    return bmp
}

@Composable
private fun CrosshairOverlay(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(32.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = 2.dp.toPx()
        drawLine(color, Offset(cx - 12.dp.toPx(), cy), Offset(cx + 12.dp.toPx(), cy), strokeWidth = stroke)
        drawLine(color, Offset(cx, cy - 12.dp.toPx()), Offset(cx, cy + 12.dp.toPx()), strokeWidth = stroke)
        drawCircle(color, radius = 4.dp.toPx(), center = Offset(cx, cy), style = Stroke(stroke))
    }
}
