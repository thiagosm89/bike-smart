package com.appbike.painel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.data.PerformanceMetric
import com.appbike.painel.data.PerformanceSpan
import com.appbike.painel.data.performanceBars
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun PerformanceScreen(state: DashState, viewModel: BikeViewModel) {
    var spanName by rememberSaveable { mutableStateOf(PerformanceSpan.DIA.name) }
    var metricName by rememberSaveable { mutableStateOf(PerformanceMetric.CALORIAS.name) }
    val span = PerformanceSpan.valueOf(spanName)
    val metric = PerformanceMetric.valueOf(metricName)
    val rider = state.riders.firstOrNull { it.id == state.riderId }
    val rides = state.history.filter { it.riderId == rider?.id }
    val bars = performanceBars(rides, span)
    val peak = bars.maxOf { it.value(metric) }.coerceAtLeast(0.01)
    val total = bars.sumOf { it.value(metric) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle("Desempenho", "Calorias, distância e tempo da pessoa selecionada.") {
                viewModel.goPainel()
            }
        }
        if (rider == null) {
            CardBlock {
                Text("Escolha uma pessoa para ver o desempenho.", color = BikeColors.text)
                PrimaryButton(Modifier, "Abrir pessoas") { viewModel.openPeople() }
            }
            return@Column
        }
        Text(rider.name, color = BikeColors.lime, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerformanceSpan.entries.forEach { option ->
                if (option == span) {
                    PrimaryButton(Modifier.weight(1f), option.label) { spanName = option.name }
                } else {
                    TonalButton(option.label) { spanName = option.name }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerformanceMetric.entries.forEach { option ->
                if (option == metric) {
                    PrimaryButton(Modifier.weight(1f), option.label) { metricName = option.name }
                } else {
                    TonalButton(option.label) { metricName = option.name }
                }
            }
        }
        CardBlock {
            Text(metric.label.uppercase(), color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                "${formatPerformance(total, metric)} ${metric.unit}",
                color = BikeColors.text,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
            )
            Text(spanCaption(span), color = BikeColors.muted, fontSize = 13.sp)
            if (rides.isEmpty()) {
                Text("Ainda não há pedal salvo para desenhar o gráfico.", color = BikeColors.text)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEach { bar ->
                    val amount = bar.value(metric)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (amount <= 0.0) "" else formatPerformance(amount, metric),
                            color = BikeColors.lime,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight((amount / peak).toFloat().coerceIn(0.04f, 1f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (amount <= 0.0) BikeColors.card2 else BikeColors.lime),
                            )
                        }
                        Text(
                            bar.label,
                            color = BikeColors.muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private fun spanCaption(span: PerformanceSpan): String = when (span) {
    PerformanceSpan.DIA -> "Últimos 14 dias. O dia sem pedal fica vazio."
    PerformanceSpan.SEMANA -> "Últimas 8 semanas, começando na segunda-feira."
    PerformanceSpan.MES -> "Últimos 6 meses."
}

private fun formatPerformance(value: Double, metric: PerformanceMetric): String = when (metric) {
    PerformanceMetric.CALORIAS -> formatNumber(value, 1)
    PerformanceMetric.DISTANCIA -> formatNumber(value, 1)
    PerformanceMetric.TEMPO -> formatNumber(value, 0)
}
