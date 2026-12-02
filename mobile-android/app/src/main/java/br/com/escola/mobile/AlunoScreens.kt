package br.com.escola.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FrequenciaArco(percent: Double, modifier: Modifier = Modifier) {
    val color = if (percent < 75) Red else Indigo
    Box(modifier.size(220.dp, 130.dp), Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val size = Size(this.size.width - stroke, (this.size.height - stroke / 2) * 2)
            val tl = Offset(stroke / 2, stroke / 2)
            drawArc(Color(0xFFE3E5F0), 180f, 180f, false, tl, size, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, 180f, (180f * (percent / 100.0)).toFloat().coerceIn(0f, 180f), false, tl, size, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${percent.toInt()}%", fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text("Frequência", fontSize = 13.sp)
        }
    }
}

@Composable
fun AlunoInicio(user: AuthResponse) {
    val api = LocalApi.current
    Loader(load = {
        Triple(api.meuBoletim(), runCatching { api.meuHistorico() }.getOrDefault(emptyList()), 0)
    }) { (boletim, historico, _), _ ->
        val mat = boletim.firstOrNull()
        val notas = mat?.notas.orEmpty()
        // Frequência geral: soma de presenças / aulas por disciplina (um registro por disciplina)
        val porDisc = notas.groupBy { it.disciplinaId }.map { it.value.first() }
        val aulas = porDisc.sumOf { it.totalAulas ?: 0 }
        val pres = porDisc.sumOf { it.totalPresencas ?: 0 }
        val freq = if (aulas > 0) pres * 100.0 / aulas else 100.0

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Educa+", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Indigo, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(user.nome, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Matrícula: ${user.matricula ?: "-"} | ${mat?.turmaNome ?: "sem turma"}", fontSize = 13.sp)
            }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    FrequenciaArco(freq)
                    Spacer(Modifier.height(6.dp))
                    StatusChip(if (freq < 75) "REPROVADO" else "Regular")
                }
            }
            items(porDisc.size) { i ->
                val d = porDisc[i]
                val bimestres = notas.filter { it.disciplinaId == d.disciplinaId }
                val ultimo = bimestres.maxByOrNull { it.bimestre }!!
                AppCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(d.disciplina, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ultimo.media.fmt(), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            StatusChip(ultimo.status)
                        }
                    }
                }
            }
            historico.firstOrNull()?.let { h ->
                item {
                    AppCard {
                        Text("Última alteração:", fontWeight = FontWeight.Bold)
                        Text("${(h.acao ?: "").replace('_', ' ')} por ${h.usuarioNome ?: "?"} (Auditado) • ${h.dataHora.dataBr()}")
                    }
                }
            }
        }
    }
}

@Composable
fun AlunoBoletim() {
    val api = LocalApi.current
    Loader(load = { api.meuBoletim() }) { boletim, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Title("Boletim") }
            if (boletim.isEmpty()) item { Text("Nenhuma matrícula encontrada.") }
            boletim.forEach { m ->
                item { Text("${m.turmaNome} • ${m.anoLetivo ?: ""} • ${m.turno ?: ""}", color = Color.Gray) }
                m.notas.groupBy { it.disciplina }.forEach { (disc, lista) ->
                    item {
                        AppCard {
                            Text(disc, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            lista.sortedBy { it.bimestre }.forEach { n ->
                                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text("${n.bimestre}º bimestre", fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Média ${n.media.fmt()}", fontWeight = FontWeight.Bold)
                                        StatusChip(n.status)
                                    }
                                }
                                Text("N1 ${n.nota1.fmt()} • N2 ${n.nota2.fmt()} • Trab ${n.trabalho.fmt()} • Rec ${n.recuperacao.fmt()}", fontSize = 12.sp)
                                Text(
                                    "Presença ${n.taxaPresenca.fmt()}% (${n.totalFaltas ?: 0} faltas em ${n.totalAulas ?: 0} aulas)" +
                                        if (n.reprovadoPorFalta == true) " ⚠️ REPROVADO POR FALTA" else "",
                                    fontSize = 12.sp, color = if (n.reprovadoPorFalta == true) Red else Color.Unspecified
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlunoCalendario() {
    val api = LocalApi.current
    Loader(load = { Pair(api.cronogramaAluno(), runCatching { api.meuHistorico() }.getOrDefault(emptyList())) }) { (eventos, historico), _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Title("Calendário escolar") }
            items(eventos) { CronogramaItem(it) }
            item { Spacer(Modifier.height(8.dp)); Title("Histórico de alterações") }
            if (historico.isEmpty()) item { Text("Nenhuma alteração registrada.") }
            items(historico) { AuditItem(it) }
        }
    }
}

