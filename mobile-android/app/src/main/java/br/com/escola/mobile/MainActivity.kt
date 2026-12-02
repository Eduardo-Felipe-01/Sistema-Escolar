package br.com.escola.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

val LocalApi = staticCompositionLocalOf<EscolaApi> { error("API não fornecida") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionStore(this)
        setContent {
            var user by remember { mutableStateOf(session.load()) }
            val api = remember { ApiProvider.create(session) { session.clear(); user = null } }
            MaterialTheme(colorScheme = lightColorScheme(primary = Indigo, background = Color(0xFFF2F4FA))) {
                CompositionLocalProvider(LocalApi provides api) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        val u = user
                        if (u == null) LoginScreen { session.save(it); user = it }
                        else HomeScaffold(u) { session.clear(); user = null }
                    }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(onLogged: (AuthResponse) -> Unit) {
    val api = LocalApi.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        Arrangement.Center, Alignment.CenterHorizontally
    ) {
        Text("Educa+", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Indigo)
        Text("Gestão Escolar", color = Color.Gray)
        Spacer(Modifier.height(32.dp))
        OutlinedTextField(
            email, { email = it }, label = { Text("E-mail") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            senha, { senha = it }, label = { Text("Senha") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = Red, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                loading = true; error = null
                scope.launch {
                    runCatching { api.login(LoginRequest(email.trim(), senha)) }
                        .onSuccess(onLogged)
                        .onFailure { error = if (it is retrofit2.HttpException && it.code() in listOf(401, 403)) "E-mail ou senha inválidos" else it.friendly() }
                    loading = false
                }
            },
            enabled = !loading && email.isNotBlank() && senha.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp) else Text("Entrar") }
    }
}

data class NavTab(val label: String, val icon: ImageVector, val content: @Composable () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScaffold(user: AuthResponse, onLogout: () -> Unit) {
    val perfil: @Composable () -> Unit = { PerfilScreen(user, onLogout) }
    val tabs: List<NavTab> = when (user.role.uppercase().removePrefix("ROLE_")) {
        "ALUNO" -> listOf(
            NavTab("Início", Icons.Default.Home) { AlunoInicio(user) },
            NavTab("Boletim", Icons.Default.Description) { AlunoBoletim() },
            NavTab("Calendário", Icons.Default.CalendarMonth) { AlunoCalendario() },
            NavTab("Perfil", Icons.Default.Person, perfil)
        )
        "PROFESSOR" -> listOf(
            NavTab("Turmas", Icons.Default.Groups) { ProfessorTurmas() },
            NavTab("Perfil", Icons.Default.Person, perfil)
        )
        else -> listOf(
            NavTab("Geral", Icons.Default.Dashboard) { CoordVisaoGeral() },
            NavTab("Relatórios", Icons.Default.Assignment) { CoordRelatorios() },
            NavTab("Auditoria", Icons.Default.History) { CoordAuditoria() },
            NavTab("Perfil", Icons.Default.Person, perfil)
        )
    }
    var selected by remember { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(selected = selected == i, onClick = { selected = i },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label, fontSize = 11.sp) })
                }
            }
        }
    ) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { tabs[selected].content() } }
}

@Composable
fun PerfilScreen(user: AuthResponse, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(96.dp).background(Indigo, androidx.compose.foundation.shape.CircleShape), Alignment.Center) {
            Text(user.nome.take(1).uppercase(), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text(user.nome, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(user.email, color = Color.Gray)
        Text(user.role.removePrefix("ROLE_").lowercase().replaceFirstChar { it.uppercase() }, color = Indigo)
        user.matricula?.let { Text("Matrícula: $it") }
        Spacer(Modifier.height(32.dp))
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Sair") }
    }
}
