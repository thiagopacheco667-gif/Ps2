# Nexus2 — contexto para o Claude Code

App Android de emulação de PS2 ("Nexus2"), fork do ARMSX2 (derivado do PCSX2, GPL-3.0). Dono: thiagopacheco667-gif. Aparelho-alvo: Poco X7 Pro (MediaTek MT6899 / Dimensity 8400, Mali-G720 MC7, driver Arm r49p1, Android 16). Usuário fala português (pt-BR); responder em pt-BR, curto, sem jargão.

## Regras do dono
- Não mexer no núcleo C++ (pcsx2/) sem necessidade comprovada; preservar saves, memory cards, ISOs, configurações.
- Nunca inventar dados, métricas, links ou opções. Dado indisponível = "Não disponível".
- Paleta "PS2 clássico" (aprovada 02/12): fundo azul-noite #050B1C, superfície #0C1730, azul #7FB3FF/#8CC0FF, vidro azul com borda fina, texto #EAF2FF; violeta #8257FF só em detalhe. Títulos finos e espaçados; textos/valores em Inter.
- Nada de recomendações Turnip/Adreno para Mali; nunca trocar o driver sozinho.
- Desempenho da emulação vem antes de qualquer efeito visual.
- O dono autorizou executar as etapas sem pedir permissão; antes de cada etapa grande, mostrar arquivos/risco/estratégia.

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
