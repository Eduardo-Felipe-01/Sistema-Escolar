package br.com.escola.mobile

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

// ---------- Modelos (espelham os DTOs do backend Spring) ----------

data class LoginRequest(val email: String, val senha: String)

data class AuthResponse(
    val token: String,
    val tipo: String?,
    val id: Long,
    val nome: String,
    val email: String,
    val role: String,
    val matricula: String?
)

data class NotaBoletim(
    val disciplinaId: Long,
    val disciplina: String,
    val bimestre: Int,
    val nota1: Double?,
    val nota2: Double?,
    val trabalho: Double?,
    val recuperacao: Double?,
    val media: Double?,
    val status: String?,
    val taxaPresenca: Double?,
    val totalPresencas: Int?,
    val totalFaltas: Int?,
    val totalAulas: Int?,
    val reprovadoPorFalta: Boolean?
)

data class MatriculaBoletim(
    val turmaId: Long,
    val turmaNome: String,
    val anoLetivo: Int?,
    val turno: String?,
    val sala: String?,
    val status: String?,
    val numeroChamada: Int?,
    val notas: List<NotaBoletim> = emptyList()
)

data class AuditLog(
    val id: String?,
    val usuarioNome: String?,
    val usuarioRole: String?,
    val acao: String?,
    val entidade: String?,
    val dadosAnteriores: String?,
    val dadosNovos: String?,
    val dataHora: String?
)

data class Cronograma(
    val id: Long?,
    val titulo: String,
    val dataInicio: String?,
    val dataFim: String?,
    val tipo: String?,
    val descricao: String?
)

data class TurmaResumo(
    val id: Long,
    val nome: String,
    val anoLetivo: Int?,
    val turno: String?,
    val sala: String?,
    val disciplinaId: Long,
    val disciplinaNome: String,
    val totalAlunos: Int?
)

data class NotaResponse(
    val id: Long?,
    val matriculaId: Long,
    val alunoNome: String?,
    val numeroChamada: Int?,
    val disciplinaId: Long,
    val bimestre: Int,
    val nota1: Double?,
    val nota2: Double?,
    val trabalho: Double?,
    val recuperacao: Double?,
    val mediaBimestre: Double?,
    val status: String?
)

data class NotaRequest(
    val matriculaId: Long,
    val disciplinaId: Long,
    val bimestre: Int,
    val nota1: Double?,
    val nota2: Double?,
    val trabalho: Double?,
    val recuperacao: Double?,
    val observacoes: String? = null
)

data class FrequenciaResumo(
    val matriculaId: Long,
    val alunoId: Long,
    val alunoNome: String,
    val numeroChamada: Int?,
    val totalPresencas: Int?,
    val totalFaltas: Int?,
    val totalAulas: Int?,
    val taxaPresenca: Double?,
    val reprovadoPorFalta: Boolean?
)

data class FrequenciaItem(
    val matriculaId: Long,
    val presencas: Int,
    val faltas: Int,
    val justificada: Boolean,
    val observacao: String? = null
)

data class FrequenciaBatch(
    val turmaId: Long,
    val disciplinaId: Long,
    val data: String, // yyyy-MM-dd
    val aulasNoDia: Int,
    val itens: List<FrequenciaItem>
)

data class Relatorio(
    val id: String,
    val usuarioNome: String?,
    val tipoRelatorio: String?,
    val turmaNome: String?,
    val disciplinaNome: String?,
    val statusValidacao: String?,
    val dataEmissao: String?
)

data class Usuario(
    val id: Long,
    val nome: String,
    val email: String?,
    val role: String?
)

// ---------- Retrofit ----------

interface EscolaApi {
    @POST("auth/login") suspend fun login(@Body req: LoginRequest): AuthResponse

    // Aluno
    @GET("aluno/meu-boletim") suspend fun meuBoletim(): List<MatriculaBoletim>
    @GET("aluno/meu-historico") suspend fun meuHistorico(): List<AuditLog>
    @GET("aluno/cronograma") suspend fun cronogramaAluno(): List<Cronograma>

    // Professor
    @GET("professor/turmas") suspend fun minhasTurmas(): List<TurmaResumo>

    @GET("professor/turmas/{t}/disciplinas/{d}/bimestres/{b}/notas")
    suspend fun notasTurma(@Path("t") t: Long, @Path("d") d: Long, @Path("b") b: Int): List<NotaResponse>

    @POST("professor/notas") suspend fun salvarNota(@Body req: NotaRequest): NotaResponse

    @GET("professor/turmas/{t}/disciplinas/{d}/frequencia-resumo")
    suspend fun resumoFrequencia(@Path("t") t: Long, @Path("d") d: Long): List<FrequenciaResumo>

    @POST("professor/frequencias") suspend fun salvarFrequencias(@Body req: FrequenciaBatch): Map<String, String>

    // Coordenador
    @GET("coordenador/estatisticas-gerais") suspend fun estatisticas(): Map<String, Any?>
    @GET("coordenador/usuarios") suspend fun usuarios(): List<Usuario>
    @GET("coordenador/cronograma") suspend fun cronograma(): List<Cronograma>
    @GET("coordenador/relatorios") suspend fun relatorios(): List<Relatorio>
    @POST("coordenador/validar-relatorio/{id}") suspend fun validarRelatorio(@Path("id") id: String): Relatorio
    @GET("coordenador/auditoria") suspend fun auditoria(): List<AuditLog>
}

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("educa_session", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit().putString("token", v).apply()

    fun save(a: AuthResponse) {
        prefs.edit()
            .putString("token", a.token).putLong("id", a.id).putString("nome", a.nome)
            .putString("email", a.email).putString("role", a.role).putString("matricula", a.matricula)
            .apply()
    }

    fun load(): AuthResponse? {
        val t = prefs.getString("token", null) ?: return null
        return AuthResponse(
            t, "Bearer", prefs.getLong("id", 0), prefs.getString("nome", "") ?: "",
            prefs.getString("email", "") ?: "", prefs.getString("role", "") ?: "",
            prefs.getString("matricula", null)
        )
    }

    fun clear() = prefs.edit().clear().apply()
}

object ApiProvider {
    fun create(session: SessionStore, onUnauthorized: () -> Unit): EscolaApi {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val b = chain.request().newBuilder()
                session.token?.let { b.header("Authorization", "Bearer $it") }
                val resp = chain.proceed(b.build())
                if (resp.code == 401 && !chain.request().url.encodedPath.endsWith("auth/login")) onUnauthorized()
                resp
            }
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EscolaApi::class.java)
    }
}

