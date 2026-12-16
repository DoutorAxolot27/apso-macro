# Estado atual (16/12/2026)

Resumo para retomar o trabalho depois de limpar a conversa.

## O que é

APSO Macro: app Java 17 + JavaFX para o MacroPad Mini (6 teclas + knob, USB `VID_1189&PID_8890`).
Repositório público (MIT): https://github.com/DoutorAxolot27/apso-macro. Versão no app: **0.3.0**
(o número da próxima entrega é escolha do usuário).

## Como o MacroPad está configurado

- Gravado pelo próprio APSO (Dispositivos › Gravar teclas no MacroPad) com o conjunto **F13–F21**:
  K1–K6 = F13–F18, knob esquerda = F19, clique = F20, direita = F21. Confirmado no Teste guiado.
- Nenhum programa deve usar F13–F21: só o APSO escuta e decide a ação pelo perfil ativo.
- Depois de regravar teclas: Diagnóstico › Teste guiado › **Usar estas teclas**.

## Problema em aberto: atalho "aparece depois de soltar"

Com a ação **Enviar atalho**, a tecla manda primeiro o F14 (ao apertar) e o APSO só manda o atalho
**depois que a tecla é solta** (de propósito: com o F14 ainda apertado, o OBS não reconhece o atalho).
Na janela de atalhos do OBS isso aparece como "F14" e depois o atalho.

**Solução feita, ainda não testada:** Dispositivos › **Atalhos próprios no MacroPad**. Grava o atalho
direto no aparelho (como o MINI KeyBoard): a tecla passa a mandar só o atalho, ao apertar, sem F14.
Essa tecla fica fixa (igual em todos os perfis) e o APSO não roda ação nela.
Teste sugerido: gravar Ctrl+Shift+Page Up só na K2; no OBS, Iniciar gravação = Ctrl+Shift+Page Up.

Também corrigido: segurar a tecla por mais de 1,5 s fazia o atalho falhar ("às vezes não vai");
agora ele é enviado mesmo assim.

## Feito nesta fase (v0.5.0 em andamento)

Digitar texto; sequência de ações com tempo entre passos; lista de apps do PC; mudar resolução
(liga/desliga, com tarja preta, testado); F13–F21; apps abertos pelo APSO não prendem arquivos dele
(o OBS travava a atualização); `instalar` diz qual programa está segurando arquivos; atalho enviado
devagar (80 ms) para o OBS perceber; atalhos próprios gravados no MacroPad.

## Ainda não testado no aparelho

Atalhos próprios no MacroPad, digitar texto, sequência, lista de apps, duas teclas juntas, rolar.

## Próximos passos possíveis

1. Testar os atalhos próprios (acima).
2. Controle direto do OBS pelo WebSocket (gravar, pausar, cena, microfone) — senha no cofre do Windows.
3. Silenciar microfone.
4. LED: o aparelho só tem 3 modos prontos, sem cor (ver `docs/hardware.md`).

## Como instalar a versão nova

Fechar o OBS e o APSO (ícone perto do relógio › Sair), depois:

```powershell
.\gradlew.bat instalar
```

## O que ainda não está no GitHub

Atalhos próprios no MacroPad, envio lento do atalho, espera por F13–F24 e este arquivo
(último commit enviado: `3f27321`).
