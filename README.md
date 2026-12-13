# ComunidadeAlerta

- **Grupo 6:**  - Guilherme Sousa (`55010`) e Henrique Marques (`55129`)
- **Versão:** `v1.0` (`versionCode = 1`, `versionName = "1.0"`)
 
---

## Requisitos, Dependências e Versões

- **Linguagem / Build:** Java `11` | Gradle `9.6.0` | Android Gradle Plugin `9.4.1`
- **Android SDK:** `minSdk = 29` (Android 10+) | `targetSdk = 35` | `compileSdk = 37`
- **Dependências ([`gradle/libs.versions.toml`](gradle/libs.versions.toml)):**
  - `androidx.appcompat:appcompat:1.8.0`
  - `com.google.android.material:material:1.14.0`
  - `androidx.activity:activity-ktx:1.13.0`
  - `androidx.constraintlayout:constraintlayout:2.2.2`
  - `androidx.room:room-runtime` / `room-compiler:2.6.1`
  - `org.osmdroid:osmdroid-android:6.1.18`
  - `com.google.android.gms:play-services-location:21.3.0`
  - `com.squareup.retrofit2:retrofit` / `converter-gson:2.11.0`
  - `com.squareup.okhttp3:logging-interceptor:4.12.0`
  - `com.github.bumptech.glide:glide` / `compiler:4.16.0`

---

## Configuração e Acesso aos Dados

Este repositório não contém credenciais. O `SUPABASE_URL` e a `SUPABASE_ANON_KEY` do ambiente de avaliação são facultados ao docente por canal reservado.

1. Na raiz do projeto, criar/editar `local.properties` (modelo em [`local.properties.example`](local.properties.example)):
   ```properties
   sdk.dir=/caminho/para/o/Android/Sdk
   SUPABASE_URL=https://SEU-PROJETO.supabase.co/
   SUPABASE_ANON_KEY=SUA_CHAVE_PUBLISHABLE_OU_ANON
   ```
2. *(Opcional — instância Supabase própria)* Executar [`supabase_schema.sql`](supabase_schema.sql) no **SQL Editor** do Supabase e, em **Authentication → Providers → Email**, manter Email ativo com **Confirm email** desativado.

---

## Instalação e Execução

- **Android Studio:** abrir o projeto, confirmar `local.properties`, executar **Sync Project with Gradle Files** e correr **Run (`app`)** num dispositivo físico (Android 10+) ou emulador com Google Play Services.
- **Linha de comandos:**
  ```bash
  # Windows
  .\gradlew.bat assembleDebug

  # macOS / Linux
  ./gradlew assembleDebug
  ```

---

## Avaliação e Testes

1. **Visitante e Autenticação:** navegar no Feed e Mapa sem sessão; criar conta (palavra-passe ≥ 8 caracteres), terminar sessão e voltar a iniciar sessão no separador *Perfil*.
2. **Criar, Editar e Apagar:** tocar em `+`, conceder GPS e Câmara, criar ocorrência com foto e localização (ajustável no mapa), e testar *Editar* e *Apagar* no detalhe.
3. **Feed e Mapa:** testar pesquisa, filtro por categoria, ordenação, distância real GPS e pré-visualização de pinos no mapa.
4. **Votos e Comentários:** votar (*Persiste* / *Resolvido*), trocar/cancelar voto (passa a *Resolvido* com ≥ 2 votos *Resolvido* predominantes) e publicar comentários.
5. **Modo Offline:** ativar modo avião, criar reporte/comentário, reativar rede e usar **Sincronizar agora** no *Perfil*.
