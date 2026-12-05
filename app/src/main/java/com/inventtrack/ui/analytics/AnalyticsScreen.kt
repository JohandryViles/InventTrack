package com.inventtrack.ui.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inventtrack.di.AppViewModelProvider
import com.inventtrack.ui.components.AppCard
import com.inventtrack.ui.components.ScreenContent
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.core.entry.entryModelOf

@Composable
fun AnalyticsRoute(viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnalyticsScreen(uiState, viewModel::onPeriodChange)
}

@Composable
fun AnalyticsScreen(uiState: AnalyticsUiState, onPeriodChange: (AnalyticsPeriod) -> Unit) {
    ScreenContent("Análisis y estadísticas") {
        TabRow(selectedTabIndex = uiState.period.ordinal) {
            AnalyticsPeriod.entries.forEach { period ->
                Tab(selected = uiState.period == period, onClick = { onPeriodChange(period) }, text = { Text(period.title) })
            }
        }
        if (uiState.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        uiState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!uiState.isLoading && uiState.error == null) {
            Text(uiState.dateRange, style = MaterialTheme.typography.bodyMedium)
            Text("${uiState.totalIncoming} entradas · ${uiState.totalOutgoing} salidas", style = MaterialTheme.typography.titleMedium)
            
            MovementVicoChart(uiState.incoming, uiState.outgoing)
            CategoryVicoChart(uiState.categories.map { it.percentage.toFloat() })

            Text("Rotación de inventario", style = MaterialTheme.typography.titleLarge)
            Text("Salidas del período / promedio del stock inicial estimado y actual.", style = MaterialTheme.typography.bodySmall)
            uiState.categories.forEach { RotationCard(it.name, it.rotation, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
fun MovementVicoChart(incoming: List<Int>, outgoing: List<Int>) {
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Entradas y salidas · unidades (Vico)", style = MaterialTheme.typography.titleLarge)
            val chartModel = entryModelOf(*incoming.map { it.toFloat() }.toTypedArray())
            if (incoming.isNotEmpty()) {
                Chart(
                    chart = columnChart(),
                    model = chartModel,
                    startAxis = rememberStartAxis(),
                    bottomAxis = rememberBottomAxis(),
                    modifier = Modifier.fillMaxWidth().height(200.dp)
                )
            } else {
                Text("Sin movimientos en este período.")
            }
        }
    }
}

@Composable
fun CategoryVicoChart(shares: List<Float>) {
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Distribución por categoría (Vico)", style = MaterialTheme.typography.titleLarge)
            val chartModel = entryModelOf(*shares.toTypedArray())
            if (shares.isNotEmpty()) {
                Chart(
                    chart = columnChart(),
                    model = chartModel,
                    startAxis = rememberStartAxis(),
                    bottomAxis = rememberBottomAxis(),
                    modifier = Modifier.fillMaxWidth().height(200.dp)
                )
            } else {
                Text("Sin salidas en este período.")
            }
        }
    }
}

@Composable
fun RotationCard(name: String, value: String, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}
