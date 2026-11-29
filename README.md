# Nexus2

Emulador de PlayStation 2 para Android, com interface e experiência próprias, construído sobre o motor de emulação do **ARMSX2**, que por sua vez deriva do **PCSX2**.

> O Nexus2 é um projeto independente e não oficial. Não tem vínculo com os desenvolvedores do ARMSX2, do PCSX2 nem com a Sony Interactive Entertainment.

## Download

APK mais recente (Android, arm64):
**https://github.com/thiagopacheco667-gif/Ps2/releases/latest/download/Nexus2.apk**

Cada versão instala por cima da anterior, sem apagar saves nem configurações.

## O que o Nexus2 muda em relação ao ARMSX2

O motor de emulação é o do ARMSX2. O Nexus2 troca e organiza a parte do aplicativo:

- Apresentação na primeira abertura, com créditos e licenças.
- Biblioteca com cabeçalho próprio, busca, filtros por região e faixa de ícones PS2 (ícones originais lidos dos memory cards e dos discos).
- Menu durante o jogo e ajustes por jogo na cor da capa do jogo em execução.
- Início com o último jogo, tempo de jogo e conquistas.
- Ferramentas de medição de desempenho ("Nexus Performance").
- Sons da interface e música da biblioteca originais.

O histórico de decisões e mudanças está em [`NEXUS2.md`](NEXUS2.md).

## O que você precisa fornecer

O Nexus2 **não inclui** BIOS nem jogos. Use a BIOS do seu próprio console e cópias dos seus próprios jogos.

## Créditos

- **ARMSX2**: motor de emulação e base do app Android. https://github.com/ARMSX2/ARMSX2
- **PCSX2**: emulador de PlayStation 2 do qual o ARMSX2 deriva. https://github.com/PCSX2/pcsx2

Copyright © 2002-2026 PCSX2 Dev Team and ARMSX2 contributors. As licenças das bibliotecas de terceiros estão no app, em Ajustes → Sobre o Nexus2 → Licenças e créditos.

## Licença

GPL-3.0, a mesma do ARMSX2 e do PCSX2. Veja [`COPYING.GPLv3`](COPYING.GPLv3). O código-fonte completo desta versão, incluindo as mudanças, está neste repositório.

## Marcas

"PlayStation" e "PS2" são marcas da Sony Interactive Entertainment, usadas aqui apenas para indicar compatibilidade.

## Compilação

O APK é compilado pelo GitHub Actions (`.github/workflows/android-apk.yml`) a cada pull request. Ao fazer o merge, `release-apk.yml` publica esse mesmo APK como a versão mais recente.
