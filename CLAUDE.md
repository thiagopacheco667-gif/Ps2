# Nexus2 — contexto para o Claude Code

App Android de emulação de PS2 ("Nexus2"), fork do ARMSX2 (derivado do PCSX2, GPL-3.0). Dono: thiagopacheco667-gif. Aparelho-alvo: Poco X7 Pro (MediaTek MT6899 / Dimensity 8400, Mali-G720 MC7, driver Arm r49p1, Android 16). Usuário fala português (pt-BR); responder em pt-BR, curto, sem jargão.

## Regras do dono
- Não mexer no núcleo C++ (pcsx2/) sem necessidade comprovada; preservar saves, memory cards, ISOs, configurações.
- Nunca inventar dados, métricas, links ou opções. Dado indisponível = "Não disponível".
- Paleta "PS2 clássico" (aprovada 02/12): fundo azul-noite #050B1C, superfície #0C1730, azul #7FB3FF/#8CC0FF, vidro azul com borda fina, texto #EAF2FF; violeta #8257FF só em detalhe. Títulos finos e espaçados; textos/valores em Inter.
- Nada de recomendações Turnip/Adreno para Mali; nunca trocar o driver sozinho.
- Desempenho da emulação vem antes de qualquer efeito visual.
- O dono autorizou executar as etapas sem pedir permissão; antes de cada etapa grande, mostrar arquivos/risco/estratégia.
- Todo pedido ou comentário visual do dono: fazer PRIMEIRO no editor (artifact XyVsJeS9Q2GgoRSsQJvzpV); só implementar no app depois que ele analisar e aprovar.

## Onde fica cada coisa (platforms/android/app/src/main/java/com/armsx2/)
- Navegação: navigation/AppRoute.kt, AppNavigation.kt, MainNavBar.kt (abas Início, Jogos, Memória, Conquistas, Sistema).
- Início: ui/home/NexusHome.kt (layout console; chamado por HomeDashboard.kt, que mantém efeitos e LastCrashDialog). Biblioteca: ui/home/HomeScreen.kt + HomeViewModel.kt.
- Fundo com arte do jogo: ui/nexus/NexusArtBackground.kt. Componentes: ui/nexus/NexusUi.kt.
- Página do jogo: ui/game/GameDetailScreen.kt. Saves: ui/saves/.
- Ajustes: ui/settingshub/ (SettingsHomeScreen, SettingsScreen por jogo com herança global/override via config/ConfigStore.kt).
- Menu no jogo: ui/emulation/EmulationMenuScreen.kt (abas Desempenho/Gráficos/Compatibilidade/Controles/Sistema + RetroAchievements; ações rápidas no cabeçalho).
- Medição: perf/NexusBenchmark.kt ("Otimizar este jogo", Comparar, Sustentado), perf/NexusDeviceDefaults.kt, ui/perf/NexusPerformanceScreen.kt.
- Tempo/sessões/conquistas: PlayTime.kt, AchievementsProgress.kt (ids >= 101000001 são avisos do rc_client, não conquistas), GameCompletion.kt (conclusão manual).
- Controle virtual: ui/touch/ (sprites res/drawable/pad_*.png gerados por tools/nexus_pad_sprites.py).
- Textos: i18n/I18n.kt (bloco "// --- Nexus2 ---" em inglês) + assets/i18n/pt-BR.json. Adicionar chave nos dois. Modais: usar ui/common/PadModal (AlertDialog é barrado pelo check checkNoWindowModals).
- Decisões e medições: NEXUS2.md.

## Medições reais já feitas no aparelho
- fbfetch=NO (regra MediaTek), dualSrc=yes, afinidade 0xf0 com núcleo prime 0x80.
- Yakuza: blending Médio dá quedas; Básico 100%. Jogo fixo em 30 FPS. Versão "Unsupported" no RetroAchievements.
- Tony Hawk's Downhill Jam: MTVU off ~54–57 FPS, MTVU on ~37–48. MTVU não entra em perfis.
- getVPS() = FPS interno do jogo; getFPS() = taxa de VSync.

## Build e entrega
- Não há SDK local: compilar só via GitHub Actions (.github/workflows/android-apk.yml, ~35 min). Fluxo: branch → PR → esperar o check → merge (squash) → release-apk.yml publica o APK já compilado no PR (o merge não compila de novo, para economizar minutos). Cota grátis de Actions esgotada = run falha em ~50 s sem jobs; volta no dia 1º.
- Link fixo para o usuário: https://github.com/thiagopacheco667-gif/Ps2/releases/latest/download/Nexus2.apk
- Assinatura fixa (platforms/android/app/nexus2-debug.keystore) + versionCode crescente: instala como atualização.
- Erros de compilação: procurar linhas " e: " no log do job.
- Economia de tokens (pedido do dono): não acompanhar PR (sem subscribe) nem agendar verificações. Abrir o PR e parar; quando o dono perguntar "terminou?", conferir o check, fazer o merge e mandar o link.
- Se o app fechar: o relatório vai para Downloads/Nexus2-erro-*.txt e aparece na próxima abertura.

## Pendências
- Abas "Atividade" e "Conquistas" na barra inferior; monitor de desempenho com driver/resolução; título da biblioteca cortado ("Bi…"); ordenar por tempo jogado; patches de 60 FPS por jogo; teste de ligar framebuffer fetch na G720.

## Validação (não há Android SDK local)
- Compilar de verdade só no CI. Antes de push, checar localmente o escopo alterado (barato, sem SDK):
  - i18n: `python3 -c "import json;json.load(open('platforms/android/app/src/main/assets/i18n/pt-BR.json'))" && echo ok` e conferir a chave nova nos dois arquivos com `grep -c`.
  - Modais proibidos: `git diff origin/main -U0 | grep -nE "AlertDialog|DropdownMenu|ModalBottomSheet" || echo ok`.
  - Imports/símbolos novos: `grep -n` do símbolo usado contra os `import` do arquivo (erro mais comum no CI: "Unresolved reference").
  - Revisar o diff inteiro (`git diff --stat` + trechos) antes do commit. Push nunca é teste de compilação "para ver se passa".
- Falha no CI: só as linhas de erro — `gh api repos/thiagopacheco667-gif/Ps2/actions/jobs/<id>/logs | grep -E " e: |What went wrong" -A2 | head -30`. `gh run view` não funciona aqui (só `gh api` REST). Erro de download (foojay) = `rerun-failed-jobs`, não é código.

## Só com certeza (regra do dono, 17/12)
Mudança visual só vai para o GitHub com prova de que o app vai ficar igual ao editor:
1. Medir antes de mexer: comparar foto/vídeo do app com o editor e medir a diferença; não chutar a causa.
2. Reproduzir o defeito numa prévia com as medidas exatas do código do app (dp, sp, alturas de linha do tema); a prévia tem que bater com a foto.
3. Mostrar a correção na mesma prévia, com números (ex.: "botão 48 de 48"); merge só com aprovação do dono e check verde.
4. Peças essenciais (botões) com tamanho garantido no código: medidas antes dos textos, nunca espremidas.
- Lição do botão Continuar: o LocalTextStyle do tema tem lineHeight 24 sp; texto pequeno sem lineHeight próprio herda isso (usar DesignText / lineHeight Unspecified).

## Skills de design
- genjutsu 4.4.4 (MIT) em .claude/skills/ (cast, paint, bunshin, _jutsu). Módulos Compose em _jutsu/compose-*. Aplicar sempre a regra "Só com certeza" e o fluxo editor-primeiro.

## Execução econômica
- Localizar com Grep/Glob, ler só os trechos necessários, não reler arquivo inalterado.
- Tarefa com 3+ arquivos ou lógica crítica: plano curto (3–6 itens) antes de editar.
- Investigação ampla ou saída longa → subagente, trazer só o diagnóstico.
- Respostas diretas, sem repetir código visível; manter riscos e trade-offs. Não dizer "pronto" sem o check do CI verde.
- Checklist detalhado: skill `lean-execution`.
