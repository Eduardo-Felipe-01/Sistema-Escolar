package br.com.escola.mobile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private fun String.label() = replace(Regex("([A-Z])"), " $1").replaceFirstChar { it.uppercase() }

@Composable
fun CoordVisaoGeral() {
    val api = LocalApi.current
    Loader(load = { Triple(api.estatisticas(), api.cronograma(), api.usuarios()) }) { (stats, cron, usuarios), _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Title("Visão geral") }
            item {
                AppCard {
                    stats.entries.forEach { (k, v) ->
                        val txt = (v as? Number)?.let { if (it.toDouble() % 1 == 0.0) it.toLong().toString() else it.toDouble().fmt() } ?: v.toString()
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.SpaceBetween) {
                            Text(k.label()); Text(txt, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                AppCard {
                    Text("Usuários", fontWeight = FontWeight.Bold)
                    val por = usuarios.groupingBy { it.role ?: "?" }.eachCount()
                    por.forEach { (r, c) -> Text("$r: $c", fontSize = 13.sp) }
                }
            }
            item { Title("Cronograma") }
            items(cron) { CronogramaItem(it) }
        }
    }
}

@Composable
fun CoordRelatorios() {
    val api = LocalApi.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    Box(Modifier.fillMaxSize()) {
        Loader(load = { api.relatorios() }) { lista, reload ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Title("Relatórios emitidos") }
                if (lista.isEmpty()) item { Text("Nenhum relatório.") }
                items(lista) { r ->
                    AppCard {
                        Text((r.tipoRelatorio ?: "").replace('_', ' '), fontWeight = FontWeight.Bold)
                        Text("${r.turmaNome ?: ""} ${r.disciplinaNome ?: ""} • ${r.usuarioNome ?: ""} • ${r.dataEmissao.dataBr()}", fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) {
                            StatusChip(if (r.statusValidacao == "PENDENTE") "RECUPERACAO" else "APROVADO")
                            if (r.statusValidacao == "PENDENTE") {
                                Button(onClick = {
                                    scope.launch {
                                        runCatching { api.validarRelatorio(r.id) }
                                            .onSuccess { snackbar.showSnackbar("Relatório validado"); reload() }
                                            .onFailure { snackbar.showSnackbar(it.friendly()) }
                                    }
                                }) { Text("Validar") }
                            } else Text("Validado", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
    }
}

@Composable
fun CoordAuditoria() {
    val api = LocalApi.current
    Loader(load = { api.auditoria() }) { logs, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Title("Auditoria global") }
            items(logs.sortedByDescending { it.dataHora }) { AuditItem(it) }
        }
    }
}

