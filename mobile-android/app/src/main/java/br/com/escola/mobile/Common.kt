package br.com.escola.mobile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import retrofit2.HttpException
import java.util.Locale

val Indigo = Color(0xFF3F3D8F)
val Green = Color(0xFF2E7D32)
val Amber = Color(0xFFF9A825)
val Red = Color(0xFFC62828)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Error(val msg: String) : UiState<Nothing>
    data class Ok<T>(val data: T) : UiState<T>
}

fun Throwable.friendly(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Sessão expirada ou credenciais inválidas"
        403 -> "Você não tem permissão para esta ação"
        else -> "Erro do servidor (${code()})"
    }
    is java.io.IOException -> "Sem conexão com o servidor"
    else -> message ?: "Erro inesperado"
}

/** Carrega dados via [load], com recarregar e estados de loading/erro. */
@Composable
fun <T> Loader(key: Any? = Unit, load: suspend () -> T, content: @Composable (T, reload: () -> Unit) -> Unit) {
    var state by remember(key) { mutableStateOf<UiState<T>>(UiState.Loading) }
    var tick by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key, tick) {
        state = UiState.Loading
        state = runCatching { load() }.fold({ UiState.Ok(it) }, { UiState.Error(it.friendly()) })
    }
    when (val s = state) {
        UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            Arrangement.Center, Alignment.CenterHorizontally
        ) {
            Text(s.msg, color = Red)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { tick++ }) { Text("Tentar novamente") }
        }
        is UiState.Ok -> content(s.data) { tick++ }
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun StatusChip(status: String?) {
    val (label, color) = when (status?.uppercase()) {
        "APROVADO" -> "Aprovado" to Green
        "RECUPERACAO", "RECUPERAÇÃO" -> "Recuperação" to Amber
        "REPROVADO" -> "Reprovado" to Red
        null, "" -> return
        else -> status.lowercase().replaceFirstChar { it.uppercase() } to Indigo
    }
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

fun Double?.fmt(): String = if (this == null) "–" else String.format(Locale("pt", "BR"), "%.1f", this)

/** "2026-12-02T08:10:00" -> "02/12/2026 08:10" */
fun String?.dataBr(): String {
    if (this == null) return ""
    val d = take(10).split("-")
    if (d.size != 3) return this
    val hora = if (length >= 16 && this[10] == 'T') " ${substring(11, 16)}" else ""
    return "${d[2]}/${d[1]}/${d[0]}$hora"
}

@Composable
fun Title(text: String) =
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Indigo, modifier = Modifier.padding(bottom = 8.dp))

@Composable
fun AuditItem(a: AuditLog) {
    AppCard {
        Text((a.acao ?: "").replace('_', ' '), fontWeight = FontWeight.SemiBold)
        Text("${a.usuarioNome ?: "?"} (${a.usuarioRole ?: "-"}) • ${a.dataHora.dataBr()}", fontSize = 12.sp)
        a.dadosNovos?.let { Text(it, fontSize = 12.sp, maxLines = 3) }
    }
}

@Composable
fun CronogramaItem(c: Cronograma) {
    AppCard {
        Text(c.titulo, fontWeight = FontWeight.SemiBold)
        Text("${c.dataInicio.dataBr()}${if (c.dataFim != null && c.dataFim != c.dataInicio) " → " + c.dataFim.dataBr() else ""} • ${c.tipo ?: ""}", fontSize = 12.sp)
        c.descricao?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 13.sp) }
    }
}

