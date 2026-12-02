# Educa+ Mobile (Android / Kotlin)

App nativo em **Kotlin + Jetpack Compose (Material 3)** que consome a API Spring Boot existente (`/api`), com JWT.

## Funcionalidades
- **Login** (JWT salvo em SharedPreferences, logout automático em 401) — rota por perfil.
- **Aluno**: início (frequência em arco, médias, última alteração auditada), boletim por bimestre, calendário escolar e histórico de auditoria, perfil.
- **Professor**: turmas, lançamento de notas (média prévia + validação 0–10; backend calcula a oficial) e chamada (P / F / FJ, "Todos presentes", aviso de reprovação por falta).
- **Coordenador**: visão geral (estatísticas, usuários, cronograma), validação de relatórios, auditoria global.

## Rodar
1. Suba o backend (`docker compose up`, API em `:8080`).
2. Abra a pasta `mobile-android` no **Android Studio** (Koala+, JDK 17); ele gera o Gradle wrapper e sincroniza.
3. Execute no emulador. A URL padrão é `http://10.0.2.2:8080/api/`.
   Em aparelho físico, altere `API_BASE_URL` em `app/build.gradle.kts` para o IP da máquina.

## Observações
- HTTP em texto claro está liberado (`network_security_config.xml`) apenas para desenvolvimento.
- Não implementado ainda: CRUD de usuários/turmas/disciplinas do coordenador, relatórios Python, VLibras/daltonismo.
- Código escrito sem compilar neste ambiente (sem JDK/SDK); pode haver pequenos ajustes no primeiro build.

