# 📚 StudyFlow

**Organize seus estudos. Aprenda com estratégia. Evolua no seu ritmo.**

[![License](https://img.shields.io/badge/licen%C3%A7a-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=android&logoColor=white)](https://developer.android.com/compose)
[![Status](https://img.shields.io/badge/status-em%20desenvolvimento-orange)](#-testes-e-status-do-projeto)

StudyFlow é um aplicativo Android de código aberto criado por [Miguel (CreeperDev)](https://github.com/DevMiguel-max) para ajudar estudantes a organizar suas rotinas de aprendizado e se preparar para o ENEM, vestibulares e concursos públicos.

O objetivo é reunir ferramentas de planejamento, foco, revisão e acompanhamento em um único aplicativo, tornando mais fácil estudar de forma consistente e identificar pontos que precisam de atenção.

> **English:** StudyFlow is an open-source Android study companion designed for students preparing for exams. It brings together study planning, focus sessions, spaced repetition, practice activities and AI-assisted learning. The project is under active development and community contributions are welcome.

## ✨ Recursos

| Área | O que existe no projeto |
| --- | --- |
| Planejamento | Disciplinas, tarefas, metas e organização da rotina de estudos. |
| Foco | Cronômetro de estudos e modo Pomodoro. |
| Revisão | Flashcards com repetição espaçada pelo sistema Leitner. |
| Simulados | Registro de resultados e acompanhamento do desempenho, com pontuação estimada (não é a TRI oficial do ENEM). |
| Redação | Editor, temas e avaliação orientativa por IA baseada nas cinco competências do ENEM. |
| Tutor e mentor | Assistentes de estudo com IA para dúvidas, orientações e sugestões personalizadas. |
| Materiais | Geração de resumos, flashcards e questões com apoio de IA. |
| Documentos | Importação e análise de PDFs e materiais de estudo com texto selecionável. |
| Progresso | Estatísticas, níveis, experiência, desafios e conquistas. |
| Conta e armazenamento | Persistência local, autenticação e funcionalidades de sincronização de perfil. |

Os módulos em fase de desenvolvimento podem conter limitações. Resultados gerados por IA são orientativos e devem ser revisados; não substituem avaliação profissional ou correção oficial de provas.

## 🛠️ Tecnologias

- **Kotlin** para desenvolvimento Android nativo.
- **Jetpack Compose e Material 3** para interface.
- **MVVM, Coroutines e StateFlow** para estado e organização da aplicação.
- **Koin** para injeção de dependências.
- **Room (SQLite)** para armazenamento local.
- **Firebase Authentication e Firestore** para autenticação e recursos de nuvem.
- **Firebase AI Logic / Gemini** para ferramentas de inteligência artificial.
- **PdfBox-Android** para extração de texto de documentos.
- **Gradle e Android Studio** para desenvolvimento e compilação.

## 🧩 Arquitetura

O aplicativo separa responsabilidades em camadas de apresentação, domínio, dados e injeção de dependências.

```text
app/src/main/java/com/studyflow/app/
├── data/          # Entidades e DAOs do Room, repositórios
├── domain/        # Serviços de IA, regras de negócio e interfaces
├── presentation/  # Telas Compose, navegação e ViewModels
└── di/             # Configuração de dependências com Koin
```

A documentação técnica detalhada está em [ARCHITECTURE.md](ARCHITECTURE.md).

## 🚀 Desenvolvendo localmente

### Pré-requisitos

Use JDK 21, Android SDK Platform 36.1, Build Tools 36.0.0, Platform Tools e o Gradle Wrapper 9.3.1 versionado. O app requer Android 7.0 ou superior (API 24) e tem target 36. Confira a [compatibilidade do AGP 9.1.1](https://developer.android.com/build/releases/agp-9-1-0-release-notes). Configure JAVA_HOME e ANDROID_HOME, ou sdk.dir no local.properties da máquina. Aceite as licenças dos pacotes do SDK no ambiente de desenvolvimento. A primeira resolução de dependências e imagens Robolectric exige conexão.

Use uma cópia de trabalho desta branch, na pasta que contém gradlew. A assinatura debug é gerenciada pelo Android. A tarefa release gera um artefato minificado sem assinatura se não houver configuração externa. Não inclua material de assinatura no Git.

### Linux

```sh
sdkmanager "platforms;android-36.1" "build-tools;36.0.0" "platform-tools"
python3 -m pip install Pillow
python3 tools/check_resources.py
./gradlew --no-configuration-cache :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew --no-configuration-cache :app:assembleRelease
# Com um emulador de teste descartável iniciado
./gradlew --no-configuration-cache :app:connectedDebugAndroidTest
```

### Windows PowerShell

```powershell
sdkmanager.bat "platforms;android-36.1" "build-tools;36.0.0" "platform-tools"
py -3.12 -m pip install Pillow
py -3.12 tools/check_resources.py
.\gradlew.bat --no-configuration-cache :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat --no-configuration-cache :app:assembleRelease
.\gradlew.bat --no-configuration-cache :app:connectedDebugAndroidTest
```

A verificação de recursos requer Python 3.11 ou superior. A saída de depuração fica em `app/build/outputs/apk/debug/app-debug.apk`. Só instale em ambiente isolado para testes com dados fictícios. Teste a migração Room 14→15 apenas em bancos sintéticos. Não substituir uma instalação com dados pessoais.

### Conta e nuvem

Esta versão de teste permite entrar como convidado após a seleção de idade e o aceite local. Para testar login, sincronização e IA, registre o pacote `com.studyflow.app` em um projeto Firebase de homologação. Ative os provedores de autenticação usados, Firestore, Firebase AI Logic com o backend Google AI e App Check. Configure o arquivo local `app/google-services.json` e o ID do banco de teste. Mantenha credenciais e tokens de depuração fora do Git. Consulte o [guia de configuração do Firebase](https://firebase.google.com/docs/android/setup) e o [guia do Firebase AI Logic](https://firebase.google.com/docs/ai-logic/get-started).

A sincronização cobre o perfil. A exportação JSON v2 é para portabilidade, sem restauração integrada, anexos externos ou associação automática do legado. A interface de mapas usa texto. O extrator não tem OCR. Os textos legais ainda dependem de revisão do responsável.

## 🧪 Testes e status do projeto

O workflow em .github/workflows/android.yml é para validação, sem publicação. Os testes de interface esperam uma instalação de teste limpa, sem configuração de nuvem.

## 🤝 Como contribuir

Contribuições são bem-vindas, desde correções de documentação até melhorias no aplicativo.

1. Consulte as [issues abertas](https://github.com/DevMiguel-max/StudyFlow/issues) ou abra uma issue explicando a ideia ou problema.
2. Faça um fork e crie uma branch para a alteração.
3. Implemente uma mudança focada, com testes quando possível.
4. Abra um [pull request](https://github.com/DevMiguel-max/StudyFlow/pulls) explicando o que mudou e como foi verificado.

Ao relatar um bug, inclua passos para reprodução, versão do Android, comportamento esperado e observado. Não inclua senhas, tokens, dados de estudantes ou informações pessoais nos relatos.

## 📄 Licença e autoria

O StudyFlow é disponibilizado sob a [Apache License 2.0](LICENSE).

Autor e mantenedor principal: [Miguel — CreeperDev](https://github.com/DevMiguel-max).

Se você tem interesse em educação, Android ou código aberto, fique à vontade para conhecer o projeto e contribuir.
