# Nexus2 — notas do projeto

Fork Android do [ARMSX2](https://github.com/ARMSX2/ARMSX2) (GPL-3.0), que por sua vez é
baseado no [PCSX2](https://pcsx2.net). Importado sem modificações do commit `46f1575`
(2026-11-25).

## Decisões técnicas

| # | Decisão | Motivo |
|---|---------|--------|
| 1 | O app Android do ARMSX2 (`platforms/android`) é a base; não reescrever a interface. | Ele já tem biblioteca, BIOS, saves, controles, OSD etc. Reescrever apagaria código funcional. |
| 2 | Núcleo (`pcsx2/`, `common/`, `3rdparty/`) fica intocado. | Requisito do projeto; preserva correção e JIT ARM64. |
| 3 | Nome exibido: **Nexus2** (provisório). | "PS2"/"PlayStation" são marcas da Sony. |
| 4 | Recursos de rede ficarão **desligados por padrão**. | Seção 9 da especificação (privacidade). |
| 5 | Mali-G720 usa o driver Vulkan de fábrica; MaliSX2 não suporta a 5ª geração de Mali. | Ver `CustomDriver.kt`. Turnip não se aplica a Mali. |
| 6 | Build pelo GitHub Actions (`.github/workflows/android-apk.yml`). | O ambiente de desenvolvimento não alcança os servidores do Android SDK/Gradle. |
| 8 | `applicationId` = `com.nexus2`; o namespace Kotlin `com.armsx2` fica. | Instala ao lado do ARMSX2 sem renomear centenas de arquivos. O manifest já usa `${applicationId}`. |
| 9 | Intro em vídeo do ARMSX2 desligada por padrão (pode ser ligada nas configurações). | É marca do ARMSX2. |
| 10 | Textos sobre o driver MaliSX2/Turnip e o envio de bug reports continuam dizendo "ARMSX2". | São serviços do ARMSX2; dizer "Nexus2" seria falso. |
| 11 | Remoção de motion blur via patches que já vêm no `patches.zip` (≈190 jogos), ligados por jogo depois do boot (`BlurRemoval.kt`). | Antes do boot, `setEnabledPatches` cairia na camada base e ligaria o patch por nome em todos os jogos. Patches de "uma vez no carregamento" valem a partir do 2º boot. |
| 12 | Perfis rápidos só preenchem opções que já existem (`QuickProfiles.kt`). | Nada novo no núcleo; tudo continua ajustável à mão. |
| 13 | Barra inferior (retrato) / trilho lateral (paisagem) sobreposta ao conteúdo, só nas 4 seções (`MainNavBar.kt`). | O `AnimatedContent` não muda de lugar na árvore, então as telas não perdem estado quando a barra some numa sub-tela. |
| 14 | Sub-telas abertas pelo hub Ferramentas voltam ao hub (`UiNavigator.openFrom/up`); vindas do menu lateral ou do menu do jogo voltam ao Início, como antes. | Menu lateral continua como alternativa. |
| 15 | L1/R1 trocam de seção com a biblioteca na frente, exceto na grade de Jogos (lá seguem trocando ordenação/modo, como no ARMSX2) e nos Ajustes (abas). SELECT avança de seção em qualquer tela principal. | Não rouba L1/R1 do jogo nem da grade. |
| 16 | Favoritos guardados por URI do jogo (`Favorites.kt`), como os ocultos; duplicados = mesmo serial (`Duplicates`), jogos sem serial nunca contam. | Mesma identidade que o app já usa; sobrevive a novas varreduras. |
| 17 | Painel do Início só com dados reais: recentes/tempo de jogo (`PlayTime`), BIOS selecionada, RAM/armazenamento/temperatura da bateria lidos do Android a cada 5 s. | Nada de valores de exemplo. |
| 18 | Tocar numa capa (ou A no controle) abre a página do jogo; JOGAR já vem focado, então são dois toques/dois A. O menu de segurar a capa continua igual. | Pedido da especificação; nada removido. |
| 19 | Ajustes: as 11 abas originais agrupadas em 7 seções (Aparência, Desempenho, Gráficos, Áudio, Controles, Sistema, Avançado), sem mover nenhuma opção. Modo Simples (padrão) mostra só perfis e nitidez; a busca muda para Avançado. | Preserva todas as opções e o escopo Global/Por jogo. |
| 20 | Volta com pilha (`UiNavigator.parents`): Jogos → jogo → Ajustes do jogo volta passo a passo. | |
| 21 | Assinatura fixa: `platforms/android/app/nexus2-debug.keystore` (senha pública "android", como a chave de debug do Android) e `versionCode = 2000 + run_number`. | A chave de debug padrão era gerada a cada build no CI, e o Android recusava atualizar ("conflito com o pacote"). Não é segredo nem serve para loja. |
| 7 | Agendamento diário do `nightly.yml` do upstream desativado. | Ele publica nightlies do ARMSX2 e gastaria minutos do Actions. |

## Etapas

1. [x] Compilar o APK original sem alterações.
2. [x] Rebrand (PR #2): nome, applicationId, ícone, paleta, splash, Sobre/licenças.
3. [~] Polimento: logo no app, traduções com o nome Nexus2, perfis rápidos, remoção de blur (PR #3).
4. [~] Perfil "Equilíbrio" (2x, blending Basic) como recomendado para Dimensity 8400 / Mali-G720.
5. [~] Rede: atualizador e notícias apontam para este repositório; checagem automática de driver é opt-in. Discord, RetroAchievements e "checar atualização ao abrir" já eram opt-in. Capas continuam baixando do GitHub (xlenore).
6. [ ] Testes no Poco X7 Pro.

## Redesign

- Canvas do sistema de design: https://claude.ai/artifact/GN1gUSNnTeGU74ES7vGkPP
- [x] Etapa 3: sistema de design e mockups aprovados.
- [x] Etapa 4: navegação (PR #4).
- [x] Etapa 5: painel do Início, favoritos e duplicados (PR #5).
- [~] Etapas 6–10 (PR #6): página do jogo, ferramentas em grupos + Diagnóstico, Ajustes em 7 seções com modo Simples/Avançado, navegação com pilha de volta.

## Redesign 2 (cinematográfico)

- [x] Etapa 1: componentes compartilhados `ui/nexus/NexusUi.kt` (linha, divisória, seção, chip, botões, fundo do jogo, compatibilidade). Perfis unificados: Compatibilidade, Equilibrado, Desempenho + Personalizado.
- [x] Etapa 2: Home centrada no último jogo (capa ampliada e desfocada como arte, pois só há box art), recentes, estado do sistema em linhas, atividade recente (último save, último jogo, última atividade).
- [~] Etapa 3: biblioteca com filtros Todos/PS2/Favoritos/Recentes e contagem; página do jogo com arte, região, formato, tamanho do arquivo, JOGAR, Configurações/Save States/Memory Card e bloco de informações.
- [~] Etapa 4: barra Início/Jogos/Saves/Ajustes; aba Saves separando Save States (lista real das pastas) e Memory Cards.
- [~] Etapa 5: Ajustes em linhas (Gráficos, Emulação, Áudio, Controles, Sistema, Desempenho e diagnóstico, Perfil atual); cada uma abre sua página com as abas reais.
- [~] Módulo por jogo: cabeçalho (capa, região, perfil, restaurar padrão), só Gráficos/Emulação/Áudio/Controles, "↺ Global" por opção (remove só aquela chave do arquivo do jogo e regrava o INI), perfis por jogo.
- [~] Etapa 6: menu de pausa mantido (já tem salvar/carregar estado, vídeo, avanço rápido, indicadores); só a cor fixa trocada pelo tema. Controles virtuais sem mudança de lógica.
- [~] Desempenho e diagnóstico: FPS, VPS, velocidade, tempo de frame, uso de GPU, backend, resolução e memória ao vivo (só com jogo aberto), temperaturas.

## Refinamento 3 (biblioteca e configurações durante a emulação)

- [~] Fase 1: menu do jogo em Geral (só ações), Vídeo (renderizador/resolução/proporção/filtros primeiro, resto recolhido), Emulação (compatibilidade + correções avançadas recolhidas), Desempenho, Controles (+ OSD), Sistema (saves, memory cards, patches, info do jogo, GS dump, relatório). Abas com ícone + texto, descrições em 1 linha, seções planas, cabeçalho com "Configurações personalizadas" quando o jogo tem ajustes próprios.
- [~] Fase 2: Biblioteca sem a seção de recentes (o histórico continua e aparece só no Início); filtros Todos / Favoritos / regiões presentes; toque abre a página do jogo; segurar: Favoritar, Configurações individuais, Informações, Remover da biblioteca (é o "ocultar": o arquivo nunca é apagado; ⋮ → Mostrar jogos removidos).
- [~] Fase 3: Inter (OFL) para textos/valores, fonte de título mantida; o switch global de patches de blur não aparece mais nas páginas por jogo; GPUs sem fonte de driver (Mali-G720 e outras Mali 5ª geração) não veem lista de downloads, opções Turnip nem texto de Adreno, e o driver do sistema nunca é trocado sozinho; textos de Ajustes → App dizem se afetam Início ou Biblioteca.

## Fundo com a arte do jogo

- O fundo do Início e da Biblioteca segue o jogo em execução e, se nenhum estiver rodando, o último jogado: a capa ampliada, com desfoque (Android 12+) e gradiente escuro. Sem histórico, ou se a capa não carregar, fica um fundo estático do Nexus2 (preto com brilho violeta/azul). Nunca a arte de outro jogo.
- Não há arte de cena no repositório de capas, então a "arte" é a capa (a capa personalizada do usuário primeiro).
- A imagem é decodificada pequena (270×400) e fica no cache de memória e disco do Coil. A única animação é um crossfade de 450 ms quando o jogo muda.
- Removidos do caminho padrão: onda XMB (GL), onda 2D, partículas e protetores como fundo. Os arquivos continuam no código (o protetor de tela por inatividade segue existindo). Imagem de fundo própria do usuário continua tendo prioridade.

## NEXUS PERFORMANCE — Fase 1 (auditoria) e medição

- Auditoria (2 agentes, só leitura): CPU/ARM64 e Mali-G720. Principais achados: regra MediaTek desliga framebuffer fetch no Vulkan (palpite, só o 8300 isento); "Auto" escolhe OpenGL na G720; Mali sem dual-source faz blend em software mesmo no Mínimo; 3 opções de VU na UI não são lidas pelo núcleo; "Desempenho sustentado" troca a afinidade 7→0; nice −1 não aplicado no modo 7.
- Medição: pause → Desempenho → Analisar desempenho. Comparar = estado privado + mesma cena, 3 configurações (6 s aquecimento + 20 s), contadores do núcleo a 4 Hz; Sustentado = 1º e último minuto de 10 min. Configurações de teste só como overrides do jogo; blob original restaurado byte a byte (e recuperado na próxima abertura se o app morrer). Nada estimado: sem dado = "Não disponível" (1% lows não existem no núcleo).
- Página Ajustes → Nexus Performance: estado do sistema, ao vivo, "O que está limitando seu jogo?" (só com evidência), resultados, diagnóstico do log do núcleo.

### Medições reais (Poco X7 Pro, MT6899, Mali-G720 MC7, driver r49p1)

- Log: fbfetch=NO(barrier-fallback) confirmado (regra MediaTek); dualSrc=yes (a auditoria supunha não); afinidade 0xf0 com núcleo prime 0x80 separado.
- Yakuza (SLUS-21348), mesma cena: 2x Médio 99,2% (10% do tempo <97%, mín 89%); 2x Básico 100%/0%; 1x Mínimo 100%, GPU 24%. Jogo fixo em 30 FPS.
- Tony Hawk's Downhill Jam (SLUS-21456): MTVU off 53,7 FPS do jogo; MTVU on 37,5 (2x Básico) e 36,3 (1x Mínimo). EE 91% com MTVU off, 55% com on.
- Decisões: MTVU saiu dos perfis (decidido por jogo); "Otimizar este jogo" testa uma variável por vez (MTVU, blending→Básico, resolução ±1) na mesma cena e aplica só o vencedor no jogo, com Desfazer; padrão global Mali = blending Básico (botão, reversível). Rótulos corrigidos: getVPS() = FPS interno do jogo.

## Identidade própria (reformulação 4)

Regra: só a camada visual muda. Motor, opções, valores, chaves de configuração, ordem/categorias dos ajustes e lógica de entrada ficam como estão.

- [~] Etapa 1: apresentação na primeira abertura (`ui/onboarding/NexusIntroScreen.kt`, uma vez, chave `nexus.introSeen`; não aparece ao reabrir o assistente pelo app) → assistente original sem mudanças. Página "Licenças e créditos" (`ui/about/LicensesCreditsScreen.kt`, rota `AppRoute.Licenses`) juntando ARMSX2/PCSX2 com links, GPL-3.0 + aviso de copyright, código-fonte do Nexus2, licenças de terceiros e créditos de música/sons que já existiam. Sobre o Nexus2 no visual Nexus (linhas) em vez dos painéis herdados. Biblioteca: cabeçalho novo (`ui/home/NexusLibraryHeader.kt`) em três níveis — título + contagem com o menu lateral à direita; barra de comando (busca, se ligada em Ajustes → App, + atualizar, visualização, opções); filtros como abas com sublinhado violeta. Relógio/bateria saíram (o Android já mostra). A posição "barra embaixo" e a cor personalizada da barra continuam funcionando. Controle: zona da barra na ordem atualizar → visualização → opções → menu lateral.
- [~] Etapa 2 (design aprovado no canvas https://claude.ai/artifact/6DQgcpei2GYvs6w3QbQKBj): menu ⋮ da biblioteca virou uma folha inferior com três grupos — Biblioteca (ordenação, só favoritos/duplicados, removidos, arcade), Aparência (estilo da capa, nomes, região da capa, títulos em inglês, capas de memory card, movimento dos ícones, fundo) e Experiência (proteção de tela, museu de ícones, ícones online, info de ícones). Todos os itens, ações e condições de antes; Sair fica embaixo em todos os grupos. Controle: esquerda/direita troca de grupo. Ajustes gerais: só visual, a fazer.
- Licenças e créditos reescrita em linguagem simples (pedido do dono): resumo "Em poucas palavras", origem PCSX2 → ARMSX2 → Nexus2 (cada um abre o repositório), o que a GPL-3.0 garante, e só então os textos completos (GPL com o aviso de copyright original, licenças de terceiros) e créditos de mídia.
- [ ] Etapa 3: menu durante o jogo e ajustes por jogo (mesmas abas e opções, nova apresentação). Aprovado: o destaque (aba ativa, Continuar, seleção) e um leve tom do painel seguem a cor da capa do jogo em execução, calculada uma vez ao abrir o menu (sem capa: violeta).
- [~] Etapa 4 + Ajustes gerais: janelas (ConfirmOverlay/NotifyOverlay) no modelo aprovado — título grande, botões em duas metades, confirmar na cor de destaque; menu lateral com ícones Nexus em vez de emoji (marcas de troféu, arcade, Discord, GitHub e Sair mantidas); `ArmsTopBar` (14 telas: Ajustes, BIOS, memory cards, saves, controles, patches, texturas, etc.) vira cabeçalho aberto sem pílula (cor personalizada da barra continua valendo); `GlassPanel` plano; botão voltar com o ícone Nexus; linhas de ajuste sem contorno (contorno só em valor do jogo) e cantos 16. Menu do jogo: aba Geral em linhas planas; corrigido texto preto nas ações (o painel translúcido não definia a cor do texto). Cor do jogo (relato do dono: todos os jogos ficavam violeta): o cálculo começado na página do jogo era cancelado ao tocar em Jogar e o cancelamento ficava guardado como "sem cor" até reiniciar o app. Agora só se guarda resultado de capa analisada, o pré-cálculo roda fora da tela (não é cancelado) e qualquer matiz presente vale (violeta só para capa sem cor nenhuma); capas que não são bitmap também. Controles virtuais: visual já trocado no PR #20; lógica de entrada não mexida.

## Faixa de ícones PS2 (biblioteca)

- Ordem da biblioteca: título → busca + ferramentas → faixa de ícones → filtros → quantidade e ordem → capas. Busca agora ligada por padrão (Ajustes → App desliga).
- Ícones: só os originais que o app já lê (`MemcardCovers`): ícone do save nos memory cards, senão o do próprio disco (`DiscIcons`, só leitura), senão o do pacote online se o usuário o baixou pelo Museu. Nada novo é baixado ou inventado; nada é gravado em cards ou discos. Sem ícone: marca de memory card com "Genérico".
- Antes só rodava com "Capas de cartão de memória" ligado; agora `MemcardCovers.stripActive` faz a varredura também para a faixa, sem trocar as capas.
- Animação só com a biblioteca aberta e nenhum jogo carregado, e respeita "Movimento dos ícones". Toque/A abre a página do jogo (início do jogo inalterado). "Ver todos" abre o Museu de Ícones. Controle: a faixa usa a zona antes vazia de "Recentes". Liga/desliga em ⋮ → Aparência → Faixa de ícones PS2.

## Sons da interface

- Todos os sons do menu trocados por sons originais sintetizados (`tools/nexus_sfx_synth.py`, sem amostras; nenhum som da Sony): sinos cristalinos, ar e reverberação longa, grave suave — lembram o clima da interface do PS2 sem copiá-la. Mesmos nomes de arquivo em `res/raw`, então pacotes de som personalizados continuam funcionando. `sfx_cursor.wav` (sem uso) removido; crédito "Interface SFX Pack 1" trocado pelo dos sons sintetizados.
- Toque com som onde antes era mudo: trocar de seção na barra inferior, voltar pelo botão da tela, filtros da biblioteca, grupos do menu ⋮ (novo evento `TAB`) e ferramentas do cabeçalho.

- Revisão 2 (pedido do dono, com vídeo de referência): música da biblioteca trocada por faixa original "Nexus Night" (`tools/nexus_music_synth.py`): ambiente escura e abafada, acordes lentos em Fá menor, grave fundo, eco longo e chiado leve; perfil de frequência medido igual ao da referência (centroide ~410 Hz), loop sem emenda. Sons de toque refeitos com caráter próprio: cursor = bolha curta, aba = batida de madeira, confirmar = clique firme + sino, voltar = "thup" descendente, chave = estalo + bolha subindo/descendo, menu de pausa = acorde grave.

## Economia de minutos do GitHub Actions

- Antes: cada mudança compilava duas vezes (no PR e de novo no `main` após o merge). Agora `android-apk.yml` roda só em PR (e manual); `release-apk.yml` dispara quando o PR é mergeado e publica o APK do último build com sucesso daquele commit do PR. Metade dos minutos por atualização. Publicação manual por run id continua.
- Motivo: em 29/11 a cota grátis acabou (orçamentos em US$ 0 bloqueiam cobrança; o build falha em ~50 s sem jobs).

## Correção: app fechava ao abrir (29/11)

- Causa (relatório do sistema no vídeo do dono): SIGSEGV em `libemucore.so` dentro de `NativeApp.getAchievementsJSON`, chamado pela seção de conquistas do Início sem jogo carregado. O núcleo não protege essa chamada sem VM (já documentado em SecondScreen). Não era o áudio novo.
- Correção só em Kotlin: `AchievementsProgress.liveJson()` é o único caminho para esse JSON e devolve vazio sem jogo rodando/pausado; todas as chamadas passaram por ele. Início usa os últimos valores salvos.
- Sons de toque v3 (pedido do dono): timbres de kalimba (lâmina de metal) e marimba (madeira), notas curtas e definidas com clique de ataque; cada ação com assinatura própria — aba = uma nota de kalimba, entrar = duas notas subindo, voltar = duas notas de madeira descendo, confirmar = acorde brilhante com batida grave, cursor = tique de madeira, chaves = par subindo/descendo. Música mantida.
- Links do ARMSX2 (pedido do dono): Discord, GitHub e site do ARMSX2 ficam só no menu lateral, numa seção própria "ARMSX2 (projeto base)" com rótulos "Discord/GitHub/Site do ARMSX2" e a nota "Canais do projeto ARMSX2, não do Nexus2". Removido o botão "enviar pelo Discord" dos pacotes de textura (abria o Discord do ARMSX2). Os links de repositório na página Licenças e créditos ficam (atribuição GPL).

## Menu do jogo reorganizado + identidade sonora "Nexus Pulse" (30/11)

- Medição real do dono: NBA Street Vol. 2 com OpenGL + ANGLE subiu de 18 para 60 FPS (Vulkan direto dava 18). O ANGLE já vem do ARMSX2. Hipótese, não medida: sem framebuffer fetch (regra MediaTek), o caminho Vulkan do emulador faz cópias/barreiras caras na Mali.
- Menu no jogo: abas Desempenho, Gráficos, Compatibilidade, Controles, Sistema (+ RetroAchievements). A aba Geral saiu: Continuar fica no cabeçalho e Avanço rápido/Reiniciar/Trocar disco/Fechar (e botões de arcade) numa faixa de ações rápidas abaixo dele. Cabeçalho: NEXUS2, capa, nome, "Ajustes próprios deste jogo"/"Ajustes globais" (existe arquivo de override ou não) e FPS lido uma vez ao abrir.
- Desempenho: três números no topo (FPS do jogo, limite de velocidade, resolução interna — lidos ao abrir, sem atualização contínua), ferramentas de otimização, ajuste automático, limite de velocidade, resolução interna (mesma ligação `upscaleFloat` da aba Gráficos), informações na tela, e o resto em "Desempenho avançado" recolhido. Recompilador foi para Compatibilidade.
- Gráficos: renderizador/driver/ANGLE/resolução/filtros à vista; grupos recolhidos "Pacotes de texturas", "Tela e imagem", "Gráficos avançados", "Shaders RetroArch". Sistema: Informações, Ferramentas, Save states, Parâmetros.
- Verificação: mesmas 77 chamadas `updateSettings`, 58 interruptores e 18 ações; só a linha de resolução foi acrescentada em Desempenho. Nenhum valor, chave, padrão ou arquivo de configuração mudou.
- Não feito (exigiria lógica nova de gravação): restaurar por categoria. Restaurar o jogo inteiro continua em Todas as configurações.
- Sons v4 "Nexus Pulse" (`tools/nexus_sfx_synth.py`): senos e vidro FM suaves, ar filtrado, grave controlado e sala estéreo por convolução; originais, sem amostras. Agora em OGG (564 KB no total, antes WAV). Eventos novos: abertura do app (1x por sessão, desligável), iniciar jogo, biblioteca atualizada (só quando o jogador pede), notificação (GS dump), aviso/erro (falha ao ler biblioteca, relatório de fechamento). Sons não tocam com o celular no silencioso/vibrar. Prévia em Ajustes › App. Música "Nexus Night" mantida. Áudio dos jogos intocado (SoundPool separado do caminho Oboe/SPU2).

## Início limpo + RetroAchievements corrigido (30/11)

- Causa real da falha do RA (vídeo do dono: "Entrando..." e volta ao formulário, sem erro): o login funcionava (cliente rc_client do núcleo, servidor oficial; só retorna sucesso com resposta do servidor e grava usuário + token em `<DataRoot>/achievements.ini`). Mas a tela só sabia do login pelo JSON do núcleo, que desde a correção do fechamento (PR #27) não é lido sem jogo rodando. Regressão nossa.
- Correção só em Kotlin: `RaSession` lê `achievements.ini` (usuário + presença do token; o token nunca é exibido nem logado). Pontos e avatar: valores reais guardados da última leitura (jogo rodando) com data, ou pela API web oficial `API_GetUserProfile` quando o dono cadastrou a chave. Sem dado = "Não disponível". Logout limpa usuário e números guardados (antes o Início continuava mostrando o nome).
- Estados: desconectado (formulário), entrando, conectado (cartão com avatar, nome, pontos HC/SC, origem dos números, Atualizar, Sair), erro (usuário/senha, sem resposta, outro com a mensagem do servidor), sem conexão (checado antes de enviar).
- Início: "Atividade recente" removida (repetia os jogos). Entrou "Última sessão" (uma linha: jogo, data, duração, conquistas se registradas). "Sistema pronto" virou "Identificação do jogo": segue o jogo selecionado em Jogos (senão o último jogado), com capa, nome, código de região do banco de jogos (NTSC-U/NTSC-J/PAL…) e bandeira, serial, CRC (identificado da imagem), formato, tamanho e "Consultar informações do jogo". Número de discos e idioma não entram: o app não tem esses dados com segurança.
- BIOS e estado da biblioteca foram para Sistema e ferramentas (Ferramentas). No Início só aparece aviso se faltar a BIOS.

## Menu do jogo: sem Otimizar/Comparar/Sustentado; FPS correto (30/11)

- Pedido do dono: remover os botões "Otimizar este jogo", "Comparar" e "Sustentado" do Desempenho. Verificado antes: só esses botões chamavam `NexusBenchmark.start*`; nada do núcleo, drivers, `NexusDeviceDefaults` ou do ajuste automático depende deles. Mantidos: o código do NexusBenchmark, a recuperação se o app fechar no meio de um teste (`recoverIfInterrupted`) e o "Desfazer" em Nexus Performance, para otimizações já aplicadas.
- O "FPS do jogo" no topo e no cabeçalho mostrava ~6 porque era lido depois de pausar. Agora é lido em `InGameOverlay.open()` um instante antes da pausa (uma leitura, sem atualização contínua).

## Início: números do último jogo, Sistema, Estatísticas; ícones sem repetição (01/12)

- Faixa de números do Início: "Jogos" (biblioteca), "neste jogo" (`PlayTime.playedSeconds` do último jogo) e "sessões neste jogo" (`PlayTime.sessionCount`). Antes mostrava o total de todos os jogos ao lado do último jogo. Tocar abre a nova página Estatísticas.
- Cartão principal: "Última sessão" (data) + "Duração da última sessão" (só aquela sessão, do log). O tempo total do jogo ficou só na faixa. A seção separada "Última sessão" saiu (repetia o cartão).
- "Identificação do jogo" só aparece para um jogo escolhido em Jogos que não seja o do cartão principal.
- Seção "Sistema" no Início: arquivo da BIOS e se existe, jogos encontrados, núcleo iniciado (`nativeReady`), e "Pronto para jogar" só quando os três são verdade.
- Página Estatísticas (`AppRoute.Stats`): tempo total, sessões, jogos jogados, tempo por jogo (mais jogados primeiro) e histórico de sessões (log do PlayTime, até 200). Dados já gravados, nada novo é registrado.
- Jogos relacionados: não feito. O app não tem gênero/série dos jogos; seria recomendação inventada.
- RetroAchievements: sem mudança (conta, pontos e últimas conquistas pela chave da API web já existem).
- Museu de ícones: mostrava o mesmo jogo 2–3 vezes (save + disco + pacote baixado). Agora um por jogo: save mais recente, senão o do disco, senão o baixado. Ícones baixados de jogos sem outro ícone continuam.

## Sem contagem de sessões; bandeira da BIOS (01/12)

- Pedido do dono: sem número de sessões. Faixa do Início: "Jogos · neste jogo · Histórico (Ver)" — o terceiro abre a página. Página virou "Histórico de jogo": tempo total e tempo por jogo (com a última vez jogado); saiu o histórico de sessões e as contagens. Página do jogo sem a linha "Sessões". Os registros continuam gravados (nada apagado).
- Sistema no Início: bandeira da BIOS selecionada lida da própria imagem (`getBiosInfoFromFd`, como a tela de BIOS), antes do nome do arquivo. Saiu "Jogos na biblioteca".

## Abertura cinematográfica do Nexus2 (01/12)

- `res/raw/boot_intro.mp4` refeito por `tools/nexus_boot_intro.py` (Python/numpy/PIL + ffmpeg): 720×720, 30 fps, 6,5 s, H.264 + AAC, 661 KB (antes 668 KB). Tudo desenhado e sintetizado no script: linha de luz no horizonte → partículas e hexágonos translúcidos em perspectiva + luz central → logo formada por partículas que convergem, revelada de baixo para cima, onda de luz diagonal → "NEXUS2" (metal claro, o 2 no degradê violeta→azul) → fade para preto. Logo redesenhada dos mesmos caminhos e degradês de `nexus_logo.xml`. Som original: grave subindo, ar filtrado, brilhos de vidro, acorde suave na revelação.
- Integração pela `BootSplashActivity` existente (uma vez por processo, toque/Voltar pula, não roda ao voltar de jogo nem do segundo plano; o VideoView é liberado ao fechar). Mudanças: abertura ligada por padrão (`ui.bootLogo` default true), interruptor "Som da abertura" (`ui.bootIntro.sound`, silencia o MediaPlayer), tempo-limite 6→9 s, e o som curto de início (MenuSfx BOOT) só toca quando a abertura não tocou. Vídeo próprio do usuário continua funcionando.

## Início estilo console, a partir da imagem de referência do dono (01/12)

- `ui/home/NexusHome.kt` (chamado por HomeDashboard, que mantém carregamento, recuperação e LastCrashDialog): cabeçalho com logo + NEXUS2 e cápsula (busca, controles, conquistas, relógio/bateria via LibraryStatusCluster); painel "Continuar jogando" do último jogo realmente jogado (lista de recentes por uso), última sessão, tempo neste jogo (abre o histórico), Continuar e Ver detalhes; estado vazio com acesso à biblioteca; carrossel de capas (recentes primeiro, depois a biblioteca, até 30) com encaixe, capa central maior e com borda em degradê, linha de luz e título; quatro painéis: Sua coleção (jogos), Memory Cards (cartões na pasta memcards), Conquistas (sessão RA + desbloqueios registrados), Sistema (BIOS/núcleo/jogos).
- Fundo azul-marinho com brilhos e feixes, desenhado uma vez (sem animação). Console e controle da Sony da referência não foram usados (marcas/desenho da Sony).
- Barra inferior com 5 abas: Início, Jogos, Memória (Saves), Conquistas (nova aba, a tela RetroAchievements), Sistema (Ajustes). Separadores finos e destaque violeta→azul.
- Saíram do Início (para caber sem rolagem): fileira de recentes, seção de conquistas detalhada, Identificação do jogo, lista Sistema.
- Horizontal por padrão (pedido do dono): `LauncherOrientationPreferences` padrão 1 (paisagem) para o app/biblioteca; escolha já salva é mantida; orientação dos jogos (por jogo) inalterada. A barra inferior passa a valer também deitado (compacta), no lugar do trilho lateral. Início deitado: Continuar jogando à esquerda (capa na altura do painel, Continuar + botão de detalhes), carrossel à direita com capas dimensionadas pela altura disponível, quatro painéis numa linha.
- Correção (vídeo do dono, Poco deitado): o botão Continuar e o título do carrossel saíam cortados. O Início deitado agora divide a altura real (linha do meio com `weight`, carrossel medido por `BoxWithConstraints`), cabeçalho compacto, painel com texto em uma linha e botões de 38 dp, painéis de 56 dp.
- Faixa "no meio da tela" (vídeo): era o app travado deitado num celular em pé; o gravador mantém o vídeo em pé e encaixa a imagem deitada. A orientação do app passa a ser rotação automática por padrão (em pé = Início vertical, deitado = layout console); escolha salva mantida. Início vertical agora ocupa a altura toda (carrossel com `weight`, medido), capa do último jogo maior, Continuar + detalhes na mesma linha, nome no carrossel em até 2 linhas, atalhos de 66 dp. Faixa de ícones PS2: nomes 12 sp em 2 linhas, mais espaço, selecionado com fundo, borda e leve aumento.

## Em pé por padrão, jogos deitados; página do jogo amigável (02/12)

- Orientação (pedido do dono): app em "usar a do aparelho" por padrão (em pé; deitado só com a rotação automática do celular ligada). Jogos em paisagem: padrão `output.orientation = 1` e migração única `migrateGameLandscape` (global ainda em 0 → 1; orientações por jogo e outras escolhas intactas).
- Início: atalho "Sua coleção" removido (o carrossel já mostra os jogos). Em pé, 3 atalhos numa linha com ícone em cima; relógio/bateria só deitado (em pé a barra do Android já mostra; "NEXUS2" cortava). Carrossel toca o tique NAV quando uma nova capa chega ao centro; título com 30 dp deitado.
- Página do jogo: capa maior com brilho, região com bandeira e nome, compatibilidade como etiqueta, JOGAR em degradê, "Seu histórico" em três cartões (tempo, última vez, conquistas), conclusão da campanha, e "Detalhes técnicos" recolhido (serial, formato, tamanho, cópias, BIOS).
- Abertura em tela cheia (pedido do dono, vídeo mostrava faixas em cima e embaixo): vídeo agora 720×1600 (9:20, formato do Poco em pé), cena deslocada para o centro e partículas espalhadas na altura toda; 901 KB. Atalhos do Início sem a bolinha de estado. Página do jogo sem "Conclusão da campanha" (GameCompletion continua no código, só saiu da tela).

## Tema "PS2 clássico" + página do jogo visual (02/12, prévia aprovada pelo dono)

- Prévia: https://claude.ai/artifact/8jy7vmLD7PirA5KvapCCM1 (Início, Página do jogo, Memória).
- Tema: cores do esquema escuro trocadas (fundo #050B1C, superfície #0C1730, primária azul #7FB3FF; violeta saiu da primária). Início: fundo azul-noite com névoa e colunas de luz (desenhado uma vez), botões de vidro azul com borda fina e cantos de 5–6 dp, rótulos espaçados, NEXUS2 fino. Barra inferior: traço azul sobre a aba ativa no lugar da pílula.
- Página do jogo: banner com a capa desfocada atrás e nítida à frente, etiquetas de região/compatibilidade, JOGAR de vidro; "Ícone do jogo" com o ícone PS2 original girando (MemcardCovers.loadIcon: save, disco ou pacote baixado; senão genérico); anel de tempo jogado (proporção ao jogo mais jogado da biblioteca), barras dos últimos 7 dias (log de sessões do PlayTime); emblemas reais (RaLibrary.badgesFor → API_GetGameInfoAndUserProgress, casado pelo hash do disco; só com a chave da API web), senão o número registrado; detalhes técnicos como etiquetas.
- Aba Memória: grade com os saves dos memory cards como ícones 3D (MemcardCovers.viewerIcons, só os de cartão), toque abre o gerenciador.
- Ajustes do dono (vídeo 02/12): fundo do Início trocado pelo da página do jogo (degradê azul-noite + capa do último jogo desfocada no topo; as colunas de luz saíram). Carrossel: capas menores para três caberem inteiras em pé. Atalhos em pé com 104 dp (a segunda linha sumia). Estilo levado ao menu do jogo (painel de vidro azul-noite, cantos 6–12 dp, rótulos espaçados) e a Ajustes/Memória (fundo `Ps2NightBrush`, cantos 6 dp em NexusUi/SettingsWidgets/SettingsScreen).
- Biblioteca sem a faixa "Ícones PS2" (pedido do dono). Os ícones continuam lidos (página do jogo, aba Memória) e o Museu de ícones segue no menu ⋮ da biblioteca; a opção "Faixa de ícones PS2" saiu do menu.
- Suavização (prints do dono): página do jogo e Início sem molduras duras — JOGAR/Continuar e Detalhes com cantos de 16–18 dp e preenchimento em degradê azul, cartão "Ícone do jogo" com brilho suave, etiquetas em pílula, capa com cantos de 10 dp, emblemas com 12 dp. Histórico animado: anel cresce até o valor (900 ms, ponta arredondada) e barras dos 7 dias sobem juntas (850 ms), arredondadas no topo, em degradê, hoje em destaque, iniciais dos dias embaixo e ponto discreto nos dias sem jogo.
- Ícone do jogo mostrava "Genérico": a leitura dos ícones só começava pela faixa da biblioteca (removida). Agora começa no Início assim que a biblioteca é conhecida (e na biblioteca sempre), e a página do jogo espera a leitura terminar (até ~4 s) antes de cair no genérico.
- Parte de baixo do Início = prévia "Rodapé A" (aprovada por comentário): os três atalhos (repetiam a barra) deram lugar a dois cartões suaves — Disco (capa do último jogo recortada em círculo, girando a cada 9 s, com reflexo e furo; toque inicia o jogo) e Relógio (hora fina grande, data, bateria e temperatura lidas do broadcast da bateria a cada minuto; "Bom para jogar" / "Aparelho esquentando" ≥35 °C / "Bateria baixa" ≤20%, os mesmos limites do BatteryWatcher). Deitado, os dois numa faixa de 96 dp.
- Menu do jogo em Inter (pedido do dono): o MaterialTheme do menu troca a família dos estilos display/headline/title pela Inter; tamanhos, pesos e cores iguais. As telas do app mantêm a fonte de identidade.
- Vidro fosco no menu do jogo (opção A escolhida pelo dono): o jogo segue pausado ao abrir o menu (para voltar do mesmo ponto); `InGameOverlay.open()` copia a imagem real da superfície do jogo com `PixelCopy` (¼ do tamanho, uma vez) para `menuBackdrop`, e o menu a mostra desfocada (26 dp) atrás de tudo, com um véu azul-noite de 38%. O painel ficou translúcido (azul-noite 72%) com borda de 1 dp em degradê branco (reflexo no topo). Cópia liberada ao fechar. Sem cópia (Android < 7 ou superfície indisponível) volta o escurecimento antigo. Desfoque ao vivo exigiria janela separada (quebra o controle) e o jogo rodando — descartado.
- Capas 3D pareciam cortadas/tortas (print do dono): a arte 3D (caixa de lado, com lombada) era recortada num retângulo com moldura. `GameCoverArt(whole = true)` mostra a arte inteira (ContentScale.Fit, sem recorte arredondado) no Continuar jogando, no carrossel e na página do jogo; o destaque do carrossel virou um brilho azul atrás da capa em vez da moldura. Grade da biblioteca e fundos desfocados mantêm o recorte.
- Ajustes (vídeo/print do dono, 02/12): disco só decorativo (sem toque) e mostra o jogo do centro do carrossel; tocar na capa do centro abre a página do jogo (onde se joga). Relógio sem a etiqueta "Bom para jogar". Em pé: capas do carrossel maiores (até 1/2,7 da largura), cartões de baixo com 138 dp. Deitado: faixa de baixo com 78 dp e título do Continuar em uma linha, para o botão não cortar.

## 02/12 — Início alinhado à esquerda, entrada animada, BIOS × região
- Carrossel do Início começa colado à esquerda (o selecionado é o primeiro à esquerda); centro do disco escuro com aro azul.
- Entrada do Início em etapas: cabeçalho desce, painel "Continuar" vem da esquerda, capas crescem, disco/relógio sobem (só alpha/posição/escala, < 1 s).
- Página do jogo: mostra a BIOS usada (a do jogo, senão a global) com bandeira; aviso quando a região da BIOS difere da do jogo. Jogos sem conquistas: só "Sem conquistas".
- Abertura nova (sem vídeo, desenhada no app: ui/nexus/NexusBootIntro.kt): escuro → luz azul → N com profundidade e reflexo → NEXUS2 → o nome some, o N voa até o logo do cabeçalho do Início, perde a profundidade, vira o ícone hexagonal e o NEXUS2 aparece ao lado; o Início entra em seguida. Uma vez por abertura do app, toque pula. Vídeo próprio do usuário (Ajustes › App) continua tocando como antes.
- Abertura 3D (aprovada 02/12): clipe pré-renderizado em three.js (res/raw/boot3d_land/port.mp4, 1600×720 e 720×1600, ~0,5 MB cada) — linha de luz azul, N sobe como vidro azul e vira metal, NEXUS2 letra a letra, reflexo no chão. No último quadro troca por duas camadas idênticas (fundo sem o N + N recortado, desenhado com Screen) e o N voa até o logo do cabeçalho, vira o ícone plano e o NEXUS2 aparece ao lado. Disco do Início: círculo perfeito (arte girando dentro de um recorte fixo) e centro de CD real.
- 02/12 noite: centro do disco branco sólido (aro branco interno mais forte + aro escuro na borda); removida a linha sob as capas do Início; o cabeçalho do Início passa a usar o mesmo N 3D da abertura (azulejo preto), e o voo pousa nele sem virar a versão plana.
- Áudio (02/12): medido EBU R128 dos sons embutidos — inicialização -20 LUFS, clique -23, navegação -34, música -15,6. Agora: música espera a abertura acabar e entra com fade de 3 s; sons embutidos nivelados (~-25 LUFS) por fator por evento; um som de interface faz o anterior sumir em ~80 ms (inicialização, lançar jogo, menu, dormir/acordar continuam soando). Pacote de sons novos sintetizado (original) aguardando aprovação.
- Sons novos (aprovados 02/12): pacote original sintetizado (tools: scratchpad, sinos de vidro uma oitava abaixo, pouco eco), nivelado a -25 LUFS (tiques pelo pico, -19 dBFS). A abertura 3D leva o próprio som dentro do vídeo (-24 LUFS), tocado no volume dos sons do app e só com o som de inicialização ligado; o toque antigo de inicialização não toca junto.
- 03/12: sons de entrar (sfx_click, sfx_submenu) refeitos sem "estalo"; voltar (sfx_back) virou um sopro de vento leve (filtro descendo de 3,6 a 1,3 kHz, graves cortados abaixo de 700 Hz, 0,3 s); entrar virou uma nota única que desliza para cima (sem segundo ataque, que soava como travada): tom redondo (seno + oitava fraca), ataque suave de 18 ms, quase sem eco, -23/-24 LUFS. Menu do jogo › Correções avançadas não repete mais o que já aparece no menu (correções do GameDB, recompiladores, pular BIOS, patches de compatibilidade, opções de tela de Gráficos); a tela completa de Ajustes continua com tudo. Música da pausa por jogo: Sistema › "Música da pausa" escolhe um arquivo só daquele jogo (a trilha original fica dentro do disco, misturada ao áudio, e não dá para extrair sozinha); sem arquivo, toca a música geral.
- 03/12 (2): entrar/abrir seção/voltar refeitos no estilo pedido (vídeo de referência de menu de console atual): som escuro e redondo, ataque lento de 70 ms, um acorde suave em cima que derrete num acorde grave, nada acima de ~1,4 kHz, ~0,4 s. Notas próprias (entrar Ré/Fá# → Sol/Si; seção Mi/Lá → Lá/Dó#; voltar Lá/Dó# → Mi/Lá, mais grave). O vento saiu.
- 03/12 (3): menu do jogo — "Resolução interna" (Desempenho) e "Upscale" (Gráficos) eram a mesma opção (upscaleFloat). Ficou só em Gráficos, junto do ajuste fino, com o nome "Resolução interna". Conferido: nenhuma outra opção aparece duas vezes no menu do jogo. Música automática do jogo na pausa: o áudio do jogo só existe no núcleo C++ (Oboe), sem caminho para o app; pegar exigiria mexer no núcleo.
- 03/12 (4): som do jogo na pausa. Núcleo (mudança mínima, autorizada pelo dono): pcsx2/SPU2/spu2.cpp guarda os últimos 30 s da saída do SPU2 (int16 estéreo, 5,8 MB, alocado só quando ligado; desligado custa 1 leitura atômica por bloco de 64 amostras), ao lado do envio do Remote Play; zera a cada boot. JNI: setPauseAudioTap/copyPauseAudio/getPauseAudioRate. PauseMusic: sem música escolhida para o jogo, monta um loop (mín. 4 s, ignora silêncio < -50 dB, fim cruzado com o início em 1,5 s, WAV no cache) e toca na pausa; senão a música geral. Interruptor "Tocar o som do jogo" em Sistema › Música da pausa (ligado por padrão). Limite: é o som misturado (música + efeitos + vozes).
- 03/12 (5): CD oficial na tela inicial. Fonte: Internet Archive, item ntsc-hi-res-8-bit (scans de Kirkland e ABeezy, renomeados para o OPL): 1.821 NTSC em 256×256 + 778 de outras regiões em 128×128. O Archive entrega um arquivo de dentro do zip (testado: 200, ~0,8 s, idêntico ao do pacote), então nada é hospedado por nós; só o índice de códigos (assets/disc_art_index.txt, 28 KB, 2.599 jogos). Sem scan: continua a capa virada disco. Ambiente de nuvem "Ps2" criado com archive.org liberado.
- 03/12 (6): menu do jogo redesenhado (referência do dono: painel central de vidro, navegação à esquerda). Layout largo: painel centralizado (94% × 94%, cantos 28 dp, vidro azul-noite sobre o jogo desfocado), coluna à esquerda com capa + CD (sai de trás da capa; gira 3 s e desacelera até parar em 2,6 s, sem loop depois — ui/nexus/NexusDisc.kt, compartilhado com a Home) e categorias em cápsula; conteúdo à direita com indicadores (bateria segmentada, termômetro, FPS, CPU, GPU — leituras reais na abertura; sem leitura = não aparece), Continuar, Amigos e ações rápidas com ícones da família ic_nx. Componentes: interruptor próprio (NexusSwitch, mola suave), opções em cápsula, grupos com abertura animada, seletor ‹ valor ›. Cores: azuis do app (nexusInGame), não mais a cor da capa. Controle: com a coluna à esquerda, Direita entra no conteúdo e Esquerda volta (railLeft). Compacto (retrato): continua a folha lateral, com capa+CD no topo e abas em cápsula. Nada do emulador mudou.
- Revisão estática do menu no jogo: controle do slider de taxa de quadros agora usa o azul do Nexus2 (nada mais precisou de correção).
- 03/12 (7): CDs — índice ganhou 3.946 códigos de outras regiões/edições que apontam para o CD do mesmo jogo (agrupado pelo título em inglês do GameIndex.yaml, como o CoverRegionIndex), total 6.545; o download do CD tenta de novo até 3 vezes (1,5/3/4,5 s) quando o Archive falha. Som do jogo na pausa: a seção mostra o motivo real (tocando N s / só N s capturados / silêncio / captura indisponível) e grava no log (tag PauseMusic) para diagnosticar. Música do YouTube: não (termos do YouTube e direitos autorais).
- 03/12 (8): cor por gênero — assets/genre_index.txt (7.185 códigos; gêneros do Wikidata P136 de jogos com plataforma PS2, agrupados pelo título em inglês do GameIndex), GameGenre.kt com 11 famílias e cores (Ação vermelho, Aventura azul, RPG violeta, Corrida laranja, Esporte verde, Luta rosa, Tiro âmbar, Terror lilás, Música magenta, Plataforma lima, Estratégia/quebra-cabeça turquesa). rememberGameAccent usa o gênero; sem gênero, a cor da capa. Menu do jogo: destaque (cápsulas, interruptor, botão) na cor do gênero sobre o azul-noite, com etiqueta do gênero. Ajustes do app: componentes compartilhados (interruptor em pílula, linhas de vidro com cantos 16 dp, opções em cápsula, seções com cabeçalho de vidro e seta que gira) e tela inicial de Ajustes em cartões de vidro.
- 03/12 (9): música da pausa trocada pelo áudio enviado pelo dono (29,6 s): virou loop sem emenda de 26,25 s (fim 26,88 s cruzado em 2,5 s, potência constante, com o início 0,63 s), -19,6 LUFS como a anterior, OGG (o MP3 tinha silêncio de codificação a cada volta). Fades mais suaves: entrada 2,6 s e saída 0,9 s, em curva (quadrática) em vez de linear.
- 03/12 (10): Trocar disco abre um painel com a biblioteca dentro do menu do jogo (SwapDiscPanel.kt, camada de navegação própria como Amigos): toque = troca o disco (MainActivityRuntime.swapDiscTo → NativeApp.changeDisc, o mesmo caminho do seletor), Iniciar = abre como jogo novo (launchGame já para o atual), Procurar arquivo… mantém o seletor antigo. Disco (NexusDisc): CD oficial sem fundo escuro nem contorno extra (a borda meio transparente do scan mostrava um segundo anel) e 2% maior para aparar a borda por igual; sem CD oficial, usa a capa 2D plana recortada no centro (antes a 3D com lombada, ampliada, deixava faixas), anel interno translúcido de disco de PS2, reflexo com leve arco-íris fixo, sombra de contato; giro mais lento (150°/s) e mesma parada suave após 3 s; a capa cobre menos o disco (mostra ~70%).
- 03/12 (11): painel Trocar disco agora é horizontal (prateleira de capas 118×162 dp que rola de lado, o jogo no leitor primeiro com a faixa "No leitor agora"; a capa em foco do controle cresce 6% e ganha a borda na cor do destaque; Iniciar embaixo de cada capa; Procurar arquivo… numa pílula embaixo). Painel largo (94%, até 1180 dp) e da altura do conteúdo.
