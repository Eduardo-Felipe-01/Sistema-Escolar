package br.com.escola.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ProfessorTurmas() {
    val api = LocalApi.current
    var selecionada by remember { mutableStateOf<TurmaResumo?>(null) }
    val t = selecionada
    if (t != null) {
        BackHandler { selecionada = null }
        TurmaDetalhe(t) { selecionada = null }
        return
    }
    Loader(load = { api.minhasTurmas() }) { turmas, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Title("Minhas turmas") }
            if (turmas.isEmpty()) item { Text("Nenhuma turma atribuída.") }
            items(turmas) { tr ->
                Card(onClick = { selecionada = tr }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${tr.nome} • ${tr.disciplinaNome}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${tr.turno ?: ""} • Sala ${tr.sala ?: "-"} • ${tr.totalAlunos ?: 0} alunos", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun TurmaDetalhe(t: TurmaResumo, onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            Text("${t.nome} • ${t.disciplinaNome}", fontWeight = FontWeight.Bold, maxLines = 1)
        }
        TabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Notas") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Chamada") })
        }
        if (tab == 0) NotasTab(t) else ChamadaTab(t)
    }
}

@Composable
fun NotasTab(t: TurmaResumo) {
    val api = LocalApi.current
    var bimestre by remember { mutableIntStateOf(1) }
    var editando by remember { mutableStateOf<NotaResponse?>(null) }
    var versao by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..4).forEach { b -> FilterChip(bimestre == b, { bimestre = b }, label = { Text("${b}º bim") }) }
        }
        Loader(key = listOf(bimestre, versao), load = { api.notasTurma(t.id, t.disciplinaId, bimestre) }) { notas, _ ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(notas) { n ->
                    Card(onClick = { editando = n }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("${n.numeroChamada ?: ""} ${n.alunoNome ?: ""}", fontWeight = FontWeight.SemiBold)
                                StatusChip(n.status)
                            }
                            Text("N1 ${n.nota1.fmt()} • N2 ${n.nota2.fmt()} • Trab ${n.trabalho.fmt()} • Rec ${n.recuperacao.fmt()} → Média ${n.mediaBimestre.fmt()}", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
    editando?.let { n ->
        NotaDialog(n, onDismiss = { editando = null }, onSaved = { editando = null; versao++ })
    }
}

private fun String.toNota(): Double? = replace(',', '.').toDoubleOrNull()

@Composable
fun NotaDialog(n: NotaResponse, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val api = LocalApi.current
    val scope = rememberCoroutineScope()
    fun s(d: Double?) = d?.toString() ?: ""
    var n1 by remember { mutableStateOf(s(n.nota1)) }
    var n2 by remember { mutableStateOf(s(n.nota2)) }
    var tr by remember { mutableStateOf(s(n.trabalho)) }
    var rec by remember { mutableStateOf(s(n.recuperacao)) }
    var erro by remember { mutableStateOf<String?>(null) }
    var salvando by remember { mutableStateOf(false) }

    val campos = listOf(n1, n2, tr, rec)
    val invalido = campos.any { it.isNotBlank() && (it.toNota() == null || it.toNota()!! !in 0.0..10.0) }
    // Pré-visualização da média ponderada (N1×0.4 + N2×0.4 + Trab×0.2); o backend é a fonte da verdade.
    val previa = if (n1.toNota() != null && n2.toNota() != null && tr.toNota() != null)
        n1.toNota()!! * 0.4 + n2.toNota()!! * 0.4 + tr.toNota()!! * 0.2 else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(n.alunoNome ?: "Aluno") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple("N1 (peso 4)", n1) { v: String -> n1 = v }, Triple("N2 (peso 4)", n2) { v: String -> n2 = v },
                    Triple("Trabalho (peso 2)", tr) { v: String -> tr = v }, Triple("Recuperação", rec) { v: String -> rec = v }
                ).forEach { (label, value, set) ->
                    OutlinedTextField(value, set, label = { Text(label) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                previa?.let { Text("Média prévia: ${it.fmt()}", fontWeight = FontWeight.Bold) }
                if (invalido) Text("Notas devem estar entre 0 e 10", color = Red, fontSize = 12.sp)
                erro?.let { Text(it, color = Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(enabled = !invalido && !salvando, onClick = {
                salvando = true; erro = null
                scope.launch {
                    runCatching {
                        api.salvarNota(NotaRequest(n.matriculaId, n.disciplinaId, n.bimestre, n1.toNota(), n2.toNota(), tr.toNota(), rec.toNota()))
                    }.onSuccess { onSaved() }.onFailure { erro = it.friendly() }
                    salvando = false
                }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun ChamadaTab(t: TurmaResumo) {
    val api = LocalApi.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var versao by remember { mutableIntStateOf(0) }

    Loader(key = versao, load = { api.resumoFrequencia(t.id, t.disciplinaId) }) { alunos, _ ->
        // P / F / FJ por matrícula
        val marcas = remember(alunos) { mutableStateMapOf<Long, String>().apply { alunos.forEach { put(it.matriculaId, "P") } } }
        var aulas by remember { mutableIntStateOf(1) }
        var salvando by remember { mutableStateOf(false) }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hoje: ${LocalDate.now().toString().dataBr()}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { if (aulas > 1) aulas-- }) { Text("−") }
                    Text("$aulas aula(s)")
                    OutlinedButton(onClick = { if (aulas < 10) aulas++ }) { Text("+") }
                }
                TextButton(onClick = { alunos.forEach { marcas[it.matriculaId] = "P" } }, Modifier.padding(horizontal = 8.dp)) { Text("Todos presentes") }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(alunos) { a ->
                        AppCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${a.numeroChamada ?: ""} ${a.alunoNome}", fontWeight = FontWeight.SemiBold)
                                    Text("Presença ${a.taxaPresenca.fmt()}%" + if (a.reprovadoPorFalta == true) " ⚠️ REPROVADO POR FALTA" else "",
                                        fontSize = 12.sp, color = if (a.reprovadoPorFalta == true) Red else androidx.compose.ui.graphics.Color.Gray)
                                }
                                listOf("P", "F", "FJ").forEach { m ->
                                    FilterChip(marcas[a.matriculaId] == m, { marcas[a.matriculaId] = m }, label = { Text(m) }, modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }
                    }
                }
                Button(
                    enabled = !salvando && alunos.isNotEmpty(),
                    onClick = {
                        salvando = true
                        scope.launch {
                            val itens = alunos.map {
                                val m = marcas[it.matriculaId] ?: "P"
                                FrequenciaItem(it.matriculaId, if (m == "P") aulas else 0, if (m == "P") 0 else aulas, m == "FJ")
                            }
                            runCatching { api.salvarFrequencias(FrequenciaBatch(t.id, t.disciplinaId, LocalDate.now().toString(), aulas, itens)) }
                                .onSuccess { snackbar.showSnackbar("Chamada salva"); versao++ }
                                .onFailure { snackbar.showSnackbar(it.friendly()) }
                            salvando = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(50.dp)
                ) { Text(if (salvando) "Salvando…" else "Salvar chamada") }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

