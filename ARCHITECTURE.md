# Arquitetura do StudyFlow

Aplicativo nativo de Miguel (CreeperDev), licença [Apache 2.0](LICENSE), pacote `com.studyflow.app`. A plataforma de compilação é 36.1, com target 36 e mínimo 24. Compose e Material 3 apresentam o estado de ViewModels Kotlin. Koin fornece serviços e o repositório agregado StudyFlowRepositoryImpl. Os DAOs consultam Room 15. O catálogo fixa versões declaradas de Kotlin 2.2.10, KSP 2.3.5, Compose BoM 2024.09.00, Room 2.7.0, Koin 4.0.0 e Firebase BoM 34.15.0.

## Escopos locais e sessão

StudyFlowApplication observa FirebaseAuth quando inicializado e publica um grafo Koin por escopo. A identidade vem do usuário corrente do SDK. AccountScope usa o digest SHA-256 do UID como parte do nome do banco e das chaves. O digest serve para separar espaços locais, sem autenticar o titular ou criptografar dados. Sem usuário a branch ainda cria o espaço guest. A troca desativa o escopo anterior, cancela os jobs de aplicação e os trabalhos periódicos, limpa a telemetria em memória, substitui o grafo e fecha a base anterior. MainActivity usa um ViewModelStore por sessão e AppNavigation separa a pilha de cada estado de aceite. É preciso validar corridas com o SDK real.

Os arquivos existentes studyflow.db e preferências sem prefixo ficam preservados sem importação automática. Não há interface para recuperar esse legado. A revalidação da sessão e a revogação de acesso ainda precisam de testes de integração.

## Dados e consistência

* A migração aditiva cria reward_events e inclui selectedAnswer anulável em generated_questions. Há 36 tabelas de entidades no schema 15. Não há fallback destrutivo. Identificadores de evento evitam XP duplicado em operações protegidas por transação.
* As tarefas de origem study_goal usam goalId para objetivos explicitamente vinculados. Planos usam a origem plan com o ID do plano, evitando atribuir sessões a metas de mesmo número. Schedule distribui tópicos sem repetição, desconta o tempo ocupado, adia revisões a dias permitidos e informa sobras. A prévia considera o estado lido naquele momento.
* O Pomodoro guarda início, base monotônica, tempo, disciplina, fase e boot por escopo. Ao restaurar em outro boot ele retoma pausado a partir da última gravação. Sem tempo de foco suficiente não há sessão ou prêmio. WorkManager revalida escopo e preferências de lembrete e sincronização.
* A sincronização é só de perfil. SyncRepositoryImpl lê o servidor primeiro, trata versões por updatedAt e rejeita divergência de mesmo instante. O relógio dos clientes ainda é um limite. As regras de teste restringem campos e separam perfil de subcoleções, conforme a [semântica do Firestore](https://firebase.google.com/docs/firestore/security/rules-structure). A remoção requer reautenticação e pagina subcoleções conhecidas. Não existe transação distribuída entre Room, Firestore e Auth.
* UserDataExporter exporta as 35 tabelas de domínio e chaves de privacidade do escopo, no formato JSON v2. O SHA-256 cobre os bytes UTF-8 anteriores ao separador final `,"sha256":`. É uma verificação de integridade acidental. O arquivo é legível e pode conter texto pessoal. Não compartilhar em locais públicos. Ficam de fora ai_cache, arquivos externos, segredos, telemetria, temporizador em curso e bases legadas. O JSON não é uma cópia restaurável.

## Serviços de IA

Todo transporte do modelo passa por GeminiClient e GenerationGate. A configuração usa o backend Google AI do Firebase AI Logic. O padrão de texto é gemini-3.8-flash. Confira a disponibilidade do modelo no projeto de teste antes de habilitar a integração. App Check usa o provedor de debug apenas nessa variante e Play Integrity no release. Não há simulador de respostas no produto. A dica local é identificada separadamente.

PDFBox-Android extrai texto selecionável de PDFs. Para DOCX há um limite de bytes descompactados e análise XML sem DTD. TXT e Markdown usam leitura UTF-8 progressiva. O extrator limita a 25 MiB, 40 páginas e 150 mil caracteres. Resumo e análise geral usam síntese em blocos. Cartões, questões e chat têm limites menores. O mapa é textual. A exportação de materiais é em texto e Markdown.

## Evidências e limites

A compilação e os testes com substitutos locais não comprovam que a integração com o Firebase funciona. Valide autenticação, sincronização e geração de conteúdo em um projeto de homologação com dados fictícios.
