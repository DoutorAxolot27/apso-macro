# Estado atual (21/12/2026)

Resumo para retomar o trabalho depois de limpar a conversa.

## O que é

APSO Macro: app Java 17 + JavaFX para o MacroPad Mini (6 teclas + knob, USB `VID_1189&PID_8890`).
Repositório público (MIT): https://github.com/DoutorAxolot27/apso-macro. Versão no app: **0.5.0**
(publicada em 23/12/2026 com um .zip pronto para baixar).

## Como o MacroPad está configurado

- Gravado pelo próprio APSO (Dispositivos › Gravar teclas no MacroPad) com o conjunto **F13–F21**:
  K1–K6 = F13–F18, knob esquerda = F19, clique = F20, direita = F21. Confirmado no Teste guiado.
- Nenhum programa deve usar F13–F21: só o APSO escuta e decide a ação pelo perfil ativo.
- Depois de regravar teclas: Diagnóstico › Teste guiado › **Usar estas teclas**.

## Problema do atalho: tecla funcionava em qualquer perfil

O OBS gravou a tecla crua do MacroPad (**F15** em "Pausar gravação") em vez do atalho do perfil.
Como F15 é igual em todos os perfis, a K3 pausava em qualquer um.

**Solução feita (21/12/2026), falta testar no aparelho:** o APSO agora esconde F13–F21 dos outros
programas (`PadKeyHider`). Só ele vê a tecla, e o atalho do perfil ativo sai ao apertar, sem esperar
soltar. Só esconde com o APSO aberto e o MacroPad conectado.

Teste: instalar; no OBS, apagar o F15 de Pausar e Despausar gravação e gravar de novo apertando a
K3 no perfil rec (deve aparecer Ctrl+Shift+PageDown); trocar de perfil e ver que a K3 não pausa mais.

"Atalhos próprios no MacroPad" **não** serve para isso: a tecla fica igual em todos os perfis.

Também corrigido: segurar a tecla por mais de 1,5 s fazia o atalho falhar ("às vezes não vai");
agora ele é enviado mesmo assim.

## Feito na v0.5.0

Digitar texto; sequência de ações com tempo entre passos; lista de apps do PC; mudar resolução
(liga/desliga, com tarja preta, testado); F13–F21; apps abertos pelo APSO não prendem arquivos dele
(o OBS travava a atualização); `instalar` diz qual programa está segurando arquivos; atalho enviado
devagar (80 ms) para o OBS perceber; atalhos próprios gravados no MacroPad.

## Ainda não testado no aparelho

Atalhos próprios no MacroPad, digitar texto, sequência, lista de apps, duas teclas juntas, rolar.

## Próximos passos possíveis

1. Testar as teclas escondidas com o OBS (acima).
2. Controle direto do OBS pelo WebSocket (gravar, pausar, cena, microfone) — senha no cofre do Windows.
3. Silenciar microfone.
4. LED: o aparelho só tem 3 modos prontos, sem cor (ver `docs/hardware.md`).

## Como instalar a versão nova

Fechar o OBS e o APSO (ícone perto do relógio › Sair), depois:

```powershell
.\gradlew.bat instalar
```

## O que ainda não está no GitHub

Nada: tudo enviado na versão v0.5.0.
