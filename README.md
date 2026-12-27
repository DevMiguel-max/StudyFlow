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

- Android Studio com suporte às versões de Kotlin e Android Gradle Plugin declaradas no projeto.
- JDK 17 ou compatível com a configuração do Gradle/AGP.
- Android SDK configurado conforme o `compileSdk` de [app/build.gradle.kts](app/build.gradle.kts).
- Dispositivo ou emulador Android compatível com a versão mínima declarada no projeto.
- Um projeto Firebase de desenvolvimento para testar autenticação, Firestore e integrações de IA.

### Primeiros passos

1. Clone o repositório:

   ```bash
   git clone https://github.com/DevMiguel-max/StudyFlow.git
   cd StudyFlow
   ```

2. Abra a pasta no Android Studio e confira as configurações do SDK, JDK, Gradle e assinatura de debug.
3. Para testar os recursos conectados, cadastre o aplicativo Android `com.studyflow.app` no seu próprio projeto Firebase, configure serviços necessários e coloque o arquivo `google-services.json` na pasta `app/`. Não publique credenciais, chaves de serviço nem arquivos privados de assinatura.
4. Sincronize o projeto Gradle e execute a configuração `app` em um dispositivo ou emulador.

> A preparação de um build reproduzível do zero ainda está em andamento. O repositório não inclui o Gradle Wrapper completo nem uma configuração Firebase de produção pronta para terceiros; poderá ser necessário ajustar o ambiente e a assinatura local antes de compilar.

## 🧪 Testes e status do projeto

O StudyFlow está em desenvolvimento ativo. O código inclui testes de unidade e testes instrumentados para áreas como flashcards, pontuação, gamificação, processamento de documentos e migrações de banco de dados.

Os testes da aplicação completa e a compilação Android precisam ser validados em um ambiente configurado com o SDK e um dispositivo ou emulador. Não há APK estável publicado neste repositório neste momento.

### Próximas etapas

- Melhorar a documentação de instalação e tornar o build reproduzível.
- Ampliar a cobertura de testes automatizados e a validação em dispositivos.
- Refinar os fluxos de organização, foco e revisão.
- Reforçar a segurança, a proteção dos dados e a confiabilidade dos recursos de IA e sincronização.
- Facilitar contribuições da comunidade.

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
