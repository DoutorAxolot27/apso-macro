# Hardware: MacroPad Mini 6-key (seis teclas e knob)

> **Situação: ID e mapeamento de fábrica confirmados (15/12/2026).** Nada abaixo deve ser marcado como confirmado usando apenas o simulador.

## O que se sabe pelo anúncio (não comprovado)

- Seis teclas mecânicas e um knob giratório, conexão USB.
- O anúncio fala em personalização de teclas e em funcionar plug-and-play.
- Desconhecidos: fabricante, firmware, VID/PID, protocolo de configuração, suporte a F13–F24, RGB, memória interna e clique do knob.

## B1: diagnóstico somente leitura (quando o aparelho chegar)

1. Conectar o MacroPad numa porta USB direta (sem hub).
2. Abrir o **Gerenciador de Dispositivos** e procurar as entradas que aparecem ao conectar (Teclados, Dispositivos de Interface Humana).
3. Em cada uma, abrir **Propriedades › Detalhes › IDs de Hardware** e copiar os valores aqui.
4. Anotar se ele aparece como dispositivo composto (várias interfaces: teclado, consumer/mídia, configuração).

### ID confirmado (15/12/2026)

O MacroPad é **`VID_1189&PID_8890`**. Confirmado tirando o cabo do MacroPad: esse ID sumiu da lista e o outro continuou.

| Campo | Valor |
| --- | --- |
| VID | `0x1189` (fabricante ainda não confirmado) |
| PID | `0x8890` |
| Interfaces | 4 interfaces, 5 coleções (abaixo) |
| Tamanho dos relatórios (in/out/feature) | ? |
| Utilitário original (nome/versão) | MINI KeyBoard V02.1.1 (3 camadas, até 16 teclas e 3 knobs; F1–F12 apenas, sem F13–F24) |
| Firmware | ? |

### Interfaces (`--hid-list` e Get-PnpDevice, 15/12/2026)

```text
MI_00          page 0x0001 usage 0x0006  keyboard
MI_01          page 0xFF00 usage 0x0001  vendor
MI_02/Col01    page 0x0001 usage 0x0006  keyboard
MI_02/Col02    page 0x000C usage 0x0001  consumer control
MI_03          page 0x0001 usage 0x0002  mouse
```

Hipóteses (ainda sem teste de teclas):
- **MI_00 e MI_02/Col01**: teclados. Por aqui devem sair letras, atalhos ou F13–F24.
- **MI_02/Col02**: teclas de mídia. O knob pode mandar volume por aqui.
- **MI_03**: mouse. Alguns MacroPads usam isso para o knob rolar a página ou para cliques. A leitura agora inclui o mouse **só deste aparelho**.
- **MI_01**: interface do fabricante (page 0xFF00), provavelmente usada pelo app original para gravar a configuração. **Não enviar nada para ela** antes da Fase F.

> **Erro corrigido:** de 14 a 15/12/2026 este documento e o app usaram `VID_1A2C&PID_2D43`, que é o **teclado principal do usuário**, não o MacroPad. Os IDs e a árvore de interfaces daquele aparelho (MI_00 + MI_01 com Col01–Col06) e a leitura `--hid-listen` com Alt+Tab eram do teclado principal e foram descartados daqui. Esses eventos só apareceram na tela e no terminal; não foram gravados no log nem enviados. O app agora só aceita `1189/8890`, e um teste garante que `1A2C/2D43` nunca é aceito.

## B2: mapeamento (tela de diagnóstico, v0.2.0)

Como medir: **Diagnóstico › MacroPad real › Iniciar leitura**, apertar os controles e clicar em **Copiar resultados**. A leitura é somente leitura e descarta eventos de outros aparelhos.

### Primeira leitura das teclas (`--hid-listen 30`, 15/12/2026)

Pedido ao usuário: K1 a K6 em ordem, knob 3 passos para cada lado, clique no knob. Eventos na ordem em que chegaram:

```text
MI_02/Col02  hid  [02 E9 00]  ~Volume+      (+ solta)
MI_00  keyboard  C (VK 0x43)  DOWN/UP       x5
MI_02/Col02  hid  [02 CD 00]  ~Play/Pause   (+ solta)
MI_02/Col02  hid  [02 EA 00]  ~Volume-      (+ solta)
MI_02/Col02  hid  [02 E9 00]  ~Volume+      (+ solta)
```

O que já está confirmado:
- A leitura do MacroPad funciona: teclas comuns chegam pela `MI_00` e mídia pela `MI_02/Col02` (relatório id 2, código consumer de 16 bits).
- A configuração de fábrica usa pelo menos: a letra **C**, **Volume+**, **Volume-** e **Play/Pause**.
- Nada chegou pelo mouse (`MI_03`) nem pela `MI_02/Col01`.

Ainda não dá para saber qual controle mandou cada evento: chegaram 9 ações para 13 movimentos pedidos. O mapeamento por controle sai do **Teste guiado** (Diagnóstico), que pede um controle por vez e gera a tabela abaixo.

### Teste guiado (15/12/2026): mapeamento de fábrica

| Controle | Envia | Por onde |
| --- | --- | --- |
| K1 | Volume+ | `MI_02/Col02` (mídia) |
| K2 | letra C | `MI_00` (teclado) |
| K3 | letra C | `MI_00` |
| K4 | letra C | `MI_00` |
| K5 | letra C | `MI_00` |
| K6 | letra C | `MI_00` |
| Knob horário | Volume- | `MI_02/Col02` |
| Knob anti-horário | Volume+ | `MI_02/Col02` |
| Clique do knob | Play/Pause | `MI_02/Col02` |

O que isso significa:
- **K2 a K6 são iguais para o Windows**: mandam a mesma tecla pela mesma interface. Nem o Raw Input consegue separar uma da outra. Para usar as seis teclas com ações diferentes, o MacroPad precisa ser reconfigurado (Modo 1 ou Modo 3 da B3).
- O knob vem com o volume **invertido** (horário diminui). Basta trocar na configuração.
- O mouse (`MI_03`) e o teclado `MI_02/Col01` não foram usados pela configuração de fábrica.
- Ainda não medido: repetição ao segurar uma tecla e o que acontece ao desconectar/reconectar.

### Como gravar combinações no MINI KeyBoard (confirmado 15/12/2026)

- Montar a combinação **toda na aba lateral KEY**: clicar em Ctrl, Shift e Alt no teclado da tela e depois na tecla (ex.: `! 1`), e só então em **Download**.
- Pela aba lateral **Ctrl Shift Alt**, o aparelho grava **só os modificadores**: a tecla escolhida não é enviada (lido: Ctrl+Shift+Alt sem o número).
- Uma tecla sozinha (ex.: `A`) grava normalmente.
- Leitura com K1 = Ctrl+Shift+Alt+1: `Ctrl, Shift, Alt, 1 (VK 0x31) DOWN` e depois os quatro `UP`, tudo pela `MI_00`.
- A última linha do teclado da tela (`1`–`0`, `·`) é o **teclado numérico**, não a linha de números.

### Teste guiado após reconfigurar (15/12/2026)

| Controle | Envia |
| --- | --- |
| K1 | Ctrl+Shift+Alt+1 |
| K2 | Ctrl+Shift+Alt+2 |
| K3 | Ctrl+Shift+Alt+3 |
| K4 | Ctrl+Shift+Alt+4 (regravada; confirmada no segundo teste) |
| K5 | Ctrl+Shift+Alt+5 |
| K6 | Ctrl+Shift+Alt+6 |
| Knob horário | Volume- (ainda invertido) |
| Knob anti-horário | Volume+ |
| Clique do knob | Play/Pause |

As seis teclas agora são **diferentes entre si**, tudo pela `MI_00`. Isso basta para o Modo 2 da B3 (Raw Input reconhecendo cada tecla deste aparelho).

## Fase F: o que o MINI KeyBoard V02.1.1 faz (leitura estática, 15/12/2026)

Fonte: arquivos do app original em `ref/mini-keyboard/` (fora do build, ignorados no Git). Lidos só por reflexão (`ReflectionOnlyLoad`), **sem executar** o programa. Nada foi enviado ao aparelho.

- É um app .NET (WinForms) com a biblioteca `HidLibrary`. Procura dispositivos com **VID 0x1189** e usa o que tem `mi_01` no caminho: a interface do fabricante (`MI_01`, page 0xFF00). Confirma a hipótese da B1.
- Cada comando é um relatório de saída com **report ID 0** e **8 bytes** úteis (o app monta 65, mas só copia os 8 primeiros), escrito com timeout de 500 ms.
- Gravar teclas: o app manda um ou mais relatórios com o número da tecla, o tipo e os códigos, e depois o comando **`AA AA`** (gravar na memória).
- **LED:** só existem **3 modos prontos** (botões Mode0, Mode1, Mode2). O comando usa o byte de tecla `0xB0`, marca o tipo com o bit `0x08` e põe o modo (0, 1 ou 2) no byte 2; depois manda **`AA A1`** (gravar LED na memória). **Não há comando de cor RGB** no app: cor personalizada não é suportada por este firmware, até onde o app mostra.
- Trocar camada (Layer 1–3): relatório começando com `A1` e o número da camada.

Consequências para o APSO Macro:
- **LED por perfil** só poderia escolher entre os 3 modos, não uma cor livre.
- Cada troca de modo grava na memória flash do aparelho (`AA A1`). Fazer isso a cada troca de perfil gastaria a memória, que aguenta um número limitado de gravações. Precisa descobrir se existe um jeito de trocar sem gravar antes de implementar.
- Qualquer envio ao aparelho continua bloqueado até o usuário autorizar um teste controlado (Fase F).

## B3: estratégia

**Escolhido: Modo 2** (15/12/2026). O MINI KeyBoard só vai até F12, então as teclas foram regravadas como Ctrl+Shift+Alt+1 a 6. O app aprende o que cada controle manda no Teste guiado e reconhece pelo Raw Input só este aparelho. Controles de mídia/mouse (knob e clique) ficam com o efeito do próprio aparelho, porque uma ação do app somaria com ele.


- **Modo 1:** firmware original + teclas reservadas (F13–F24) configuradas pelo utilitário do fabricante, se ele aceitar.
- **Modo 2:** Raw Input para saber de qual teclado veio a tecla. A ação normal da tecla no Windows **não** é bloqueada.
- **Modo 3:** gravar a memória interna por HID, só depois de identificar e validar o protocolo.

Sem drivers de interceptação no MVP.

## Problema conhecido: jogos também recebem Ctrl+Shift+Alt+número (15/12/2026)

O APSO Macro só **lê** as teclas (Raw Input) e não impede que elas cheguem às outras janelas. Por isso, com K1–K6 gravadas como Ctrl+Shift+Alt+1…6, o jogo em foco também recebe: no Minecraft, o Shift agacha e o número troca de slot.

Opções em estudo:
1. **Bloquear essas combinações** com um gancho de teclado do Windows (WH_KEYBOARD_LL), só para Ctrl+Shift+Alt+número, sem guardar nada do que é digitado. Os modificadores precisariam ser segurados por alguns milissegundos para saber se vem um número depois. Não é driver; não precisa de administrador.
2. **Trocar as teclas gravadas no MacroPad** por teclas que os jogos não usam (opções limitadas: o MINI KeyBoard só vai até F12).

## Fase F: gravação de teclas pelo APSO Macro (15/12/2026)

Correção: a interface do fabricante (MI_01, page 0xFF00) usa **report ID 3** com 64 bytes de dados (relatório de 65), confirmado por `HidP_GetCaps`/`HidP_GetValueCaps` numa consulta só de leitura. Com report ID diferente de 0, o MINI KeyBoard escolhe a camada antes e põe a camada no byte de tipo. Sequência para uma tecla simples na camada 1 (`MiniKeyboardProtocol`):

| Relatório | Bytes (sem o ID 03) | Significado |
| --- | --- | --- |
| 1 | `A1 01` | camada 1 |
| 2 | `NN 11 01 00 MM 00` | tecla NN, tipo 1 na camada 1, 1 caractere, parte 0: modificadores MM |
| 3 | `NN 11 01 01 MM KK` | parte 1: modificadores + código HID KK |
| … | | repete 2–3 para cada controle |
| fim | `AA AA` | grava na memória |

Números dos controles: KEY1–KEY6 = 1–6; knob esquerda = 13, clique = 14, direita = 15. Modificadores: Ctrl 0x01, Shift 0x02, Alt 0x04. Códigos: `1` = 0x1E, `Num 1` = 0x59.

Na tela **Dispositivos › Gravar teclas no MacroPad** dá para gravar "Ctrl+Alt+numérico 1–9" (recomendado, não mexe no Minecraft) ou "Ctrl+Shift+Alt+1–9", só na K6 como teste ou em tudo. Cada envio pede confirmação; o app confere caminho (`vid_1189&pid_8890&mi_01`), page/usage e tamanho do relatório antes de mandar. **Teste físico (15/12/2026):** "Gravar só a K6" funcionou; o Teste guiado mostrou K6 = Ctrl (0x11) + Alt (0x12) + Num6 (0x66) em MI_00, e as outras teclas continuaram como estavam. Protocolo confirmado para teclas simples na camada 1. Depois, "Gravar tudo" gravou os 9 controles: K1–K6 = Ctrl+Alt+Num 1–6 (VK 0x61–0x66), knob anti-horário = Num 7, clique = Num 8, horário = Num 9 — todos em MI_00, conferidos pelo Teste guiado. O knob agora passa pelo APSO Macro (não manda mais volume nativo).

### F13–F21 (gravado e confirmado em 15/12/2026)

Mesmo com Ctrl+Alt+numérico, o Minecraft ainda recebia o **Ctrl** (que faz correr). Novo conjunto recomendado em Dispositivos › Gravar teclas: **F13–F21 sem modificadores** (códigos HID 0x68–0x70: K1–K6 = F13–F18, knob esquerda/clique/direita = F19/F20/F21). Nenhum teclado comum tem essas teclas, então jogos e programas não reagem a elas. **Teste físico:** o firmware aceita os códigos 0x68–0x70. Depois de gravar pelo APSO, o Teste guiado mostrou, todos pela MI_00 e sem modificadores:

| Controle | Envia |
| --- | --- |
| K1–K6 | F13–F18 (VK 0x7C–0x81) |
| Knob · anti-horário | F19 (VK 0x82) |
| Clique do knob | F20 (VK 0x83) |
| Knob · horário | F21 (VK 0x84) |

Falta confirmar no Minecraft que nada mais vaza para o jogo.
