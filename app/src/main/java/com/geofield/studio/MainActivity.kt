package com.geofield.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.geofield.studio.ui.common.MapViewModel
import com.geofield.studio.ui.common.MapWorkspaceScreen
import com.geofield.studio.ui.phone.CompassClinometerScreen
import com.geofield.studio.ui.theme.GeoFieldTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val isExpandedTablet = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

            var selectedTab by rememberSaveable { mutableIntStateOf(0) }
            var sunlightHighContrast by rememberSaveable { mutableStateOf(false) }

            GeoFieldTheme(sunlightHighContrast = sunlightHighContrast) {
                val mapViewModel: MapViewModel = hiltViewModel()
                val mapState by mapViewModel.uiState.collectAsState()

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.app_logo),
                                        contentDescription = "GeoField Studio Logo",
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Text("GeoField Studio")
                                }
                            },
                            actions = {
                                FilterChip(
                                    selected = sunlightHighContrast,
                                    onClick = { sunlightHighContrast = !sunlightHighContrast },
                                    label = { Text(if (sunlightHighContrast) "Güneş Modu" else "Arazi Teması") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.WbSunny,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        )
                    },
                    bottomBar = {
                        if (!isExpandedTablet) {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Default.Map, contentDescription = null) },
                                    label = { Text("Harita") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                                    label = { Text("Pusula & Klinometre") }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        val activeTab = if (isExpandedTablet) 0 else selectedTab
                        when (activeTab) {
                            0 -> MapWorkspaceScreen(
                                isExpandedTablet = isExpandedTablet,
                                viewModel = mapViewModel
                            )
                            1 -> CompassClinometerScreen(
                                fallbackMapLat = mapState.centerCoordinate.latitudeWgs84,
                                fallbackMapLon = mapState.centerCoordinate.longitudeWgs84
                            )
                        }
                    }
                }
            }
        }
    }
}
