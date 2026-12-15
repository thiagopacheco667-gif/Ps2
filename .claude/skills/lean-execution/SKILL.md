---
name: lean-execution
description: Checklist operacional para implementar, refatorar, depurar ou validar build/CI no Nexus2 com pouco contexto e sem perder qualidade. Use ao mexer em código Kotlin/recursos, ao investigar falha do GitHub Actions ou antes de commit/push/PR.
---

# Execução enxuta e verificada (Nexus2)

## 1. Busca cirúrgica
- Comece por `Grep` (símbolo, chave i18n, rota) e `Glob`; o mapa de pastas está no CLAUDE.md.
- Leia com `offset/limit` só a função envolvida; `grep -n "fun X"` para achar a linha.
- Não releia arquivo que você mesmo editou (o Edit já falharia se não aplicasse).

## 2. Antes de editar
- 3+ arquivos ou lógica crítica (navegação, ConfigStore, saves, memory cards): plano de 3–6 itens.
- Mudança visual: mostrar no editor (artifact) e esperar aprovação do dono.
- Núcleo C++ (`pcsx2/`) e saves/ISOs/configs: não tocar sem necessidade comprovada.

## 3. Validação incremental (sem SDK local)
1. Cada símbolo novo usado tem `import` ou nome completo? (`grep -n "^import" arquivo`)
2. Extensões de DrawScope (`clipPath`, `withTransform`) e `asImageBitmap` precisam de import explícito.
3. i18n: chave nos dois arquivos (I18n.kt após `"memcard.badge.icon" to "ICON",`; pt-BR.json antes do `}` final) e JSON válido.
4. Sem `AlertDialog`/`DropdownMenu`/`ModalBottomSheet` (use `PadModal`).
5. Drawables novos referenciados existem em `res/drawable*`.
6. `git diff --stat` e leitura do diff antes do commit.

## 4. CI / GitHub Actions
- Só `gh api` REST funciona (porcelain e GraphQL são recusados).
- Status: `gh api repos/thiagopacheco667-gif/Ps2/commits/<sha>/check-runs --jq '.check_runs[]|[.name,.status,.conclusion,.id]|@tsv'`
- Falha: só erros — `.../actions/jobs/<id>/logs | grep -E " e: |What went wrong" -A2 | head -30`. Nunca o log inteiro.
- "foojay … not found" ou rede: `gh api -X POST .../actions/runs/<run_id>/rerun-failed-jobs`.
- Cota esgotada: run falha em ~50 s sem jobs; volta no dia 1º.
- Logs grandes ou varredura do repo: delegar a subagente e pedir só o diagnóstico.

## 5. Encerramento
- Branch → PR → `send_later` ~35 min → check verde → merge squash (`-f sha=<head>`) → esperar release-apk → link fixo.
- Apagar o `send_later` pendente após o merge.
- Relatar ao dono em pt-BR: o que mudou, o que não foi testado no aparelho, o que conferir.
