# Roadmap do APSO Macro

Atualize este arquivo a cada entrega.

| Versão | Conteúdo | Situação |
| --- | --- | --- |
| **v0.1.0** | Estrutura, interface, simulador, abrir apps/sites/arquivos, mídia (Windows), perfis salvos | **Entregue** (14/12/2026) |
| **v0.2.0** | Diagnóstico USB, entrada real e integração com o MacroPad de seis teclas | **Entregue** (15/12/2026): B1, B2 e B3 (Modo 2); K1 real abriu um site |
| **v0.3.0** | Knob (rajadas), bandeja, perfis múltiplos, instalador | **Entregue** (15/12/2026): atalhos, cor por perfil, ícone perto do relógio, backup, duas teclas juntas, rolar, pacote com Java embutido e gravação das teclas no MacroPad |
| v0.4.0 | Configuração direta e RGB, **só se o protocolo for validado** | Em parte adiantado: gravação de teclas já validada na v0.3.0; LED (3 modos, sem RGB) pendente |
| **v0.5.0** | Macros compostas, OBS e integrações opcionais | **Entregue em parte** (23/12/2026): sequências, digitar texto, resolução da tela, teclas escondidas; controle direto do OBS e microfone ficam para depois |
| v1.0.0 | Estabilidade, documentação, testes e distribuição | Planejado |

## v0.1.0: o que entrou

**Fase A: fundação**
- A1: projeto Gradle (`com.apso.macro`), Java 17, JavaFX 17, Gson, JNA.
- A2: contratos `DeviceProvider`, `InputEventSource`, `ActionExecutor`, `ProfileRepository` e `PlatformAdapter`; modelos `DeviceDescriptor`, `ControlId`, `InputEvent`, `Binding`, `Profile` e `ActionResult`. A fila de execução é limitada (32 itens, uma thread), fora da thread JavaFX. Repetição de tecla segurada é ignorada.
- A3: `VirtualMacroPad` com K1–K6, KNOB_CW, KNOB_CCW, KNOB_PRESS, desconexão e reconexão simuladas.

**Fase C: interface (subconjunto)**
- Barra lateral com Dispositivos, Perfis, Ações, Configurações e Diagnóstico.
- Grade 3×2 clicável e knob com três controles separados.
- Painel de propriedades com nome, tipo, parâmetros, testar e salvar.
- Alterações não salvas sinalizadas; ao fechar, o app pergunta Salvar, Descartar ou Cancelar.
- Ações indisponíveis aparecem desabilitadas, com o motivo.
- Tema escuro com detalhes verdes e tema claro; PT-BR e EN-US.
- A janela lembra tamanho, tela aberta e última tecla selecionada.

**Fase D: ações (D1 completo)**
- OPEN_APP, OPEN_PATH, OPEN_URL, VOLUME_UP/DOWN, MUTE_TOGGLE, MEDIA_PLAY_PAUSE/NEXT/PREVIOUS, SWITCH_PROFILE e NONE.

**Fase E: perfis**
- E1: `%LOCALAPPDATA%/APSO/Macro/`, `schemaVersion`, gravação atômica, `.bak`, migrador de esquema, configurações separadas dos perfis.
- E3: criar, renomear, duplicar, excluir (vai para `deleted/`), importar com revisão e exportar.

**Testes:** 39 testes JUnit (validação, JSON, persistência, perfis, roteamento, simulador, fila, executores, traduções).

## v0.2.0: o que entrou

- [x] B1: ID do MacroPad confirmado: VID 1189, PID 8890 (o 1A2C/2D43 registrado antes era o teclado principal) em [hardware.md](hardware.md).
- [x] `HidDevicePath`, `HidNames`, `KnownDevices` e `RawInputMonitor` (somente leitura, filtra pelo VID/PID).
- [x] `--hid-list` lista as interfaces no terminal (testado no PC com o aparelho).
- [x] Diagnóstico › MacroPad real: iniciar/parar leitura, eventos no registro, copiar resultados.
- [x] Dispositivos: o cartão do MacroPad real mostra se ele foi detectado.
- [x] B2: mapeamento de fábrica lido pelo Teste guiado: K1 = Volume+, K2–K6 = letra C (iguais), knob = volume (invertido), clique = Play/Pause.
- [x] B3: Modo 2. O MacroPad foi regravado com Ctrl+Shift+Alt+1–6 e o app aprende as teclas pelo Teste guiado (**Usar estas teclas**, salvo em `devices/mini6-mapping.json`). A leitura liga ao abrir o app; knob e clique ficam com o próprio aparelho (mídia). Teste físico: K1 do MacroPad abriu um site pela ação "Abrir site" (15/12/2026). K2–K6 ainda não testadas com ações.

Correção: a espera da fila nos testes (`awaitIdle`) tinha uma corrida que fazia um teste falhar às vezes; agora usa um contador próprio.

## v0.3.0: o que entrou

- [x] D: ação **Enviar atalho** (`SEND_SHORTCUT`, campo `keys` no perfil). Até 4 modificadores e uma tecla; espera Ctrl/Shift/Alt/Win serem soltos (até 1,5 s) antes do `SendInput`, porque o MacroPad ainda está segurando Ctrl+Shift+Alt quando a ação roda. Teste físico: atalho na K2 do MacroPad funcionou (15/12/2026).
- [x] **Cor por perfil** (Perfis › Cor do perfil; campo `color` no JSON, opcional). Perfis sem cor ganham uma da paleta.
- [x] **Ícone perto do relógio** na cor do perfil ativo (inicial do nome, tooltip com o nome; menu: abrir, trocar perfil, pausar, sair). Fechar a janela deixa o app rodando (Configurações › Segundo plano).
- [x] **Aviso de troca de perfil** no canto da tela (2 s, não pega o foco).
- [x] **Um app só por PC** (trava em `%LOCALAPPDATA%\APSO\Macro\instance.lock`): abrir de novo só mostra a janela do que já está rodando.
- [x] **Instalar e abrir com o Windows**: `.\gradlew.bat instalar` copia para `%LOCALAPPDATA%\Programs\APSO Macro` e cria o atalho no menu Iniciar; Configurações › Abrir com o Windows grava em `HKCU\...\Run` (abre com `--tray`, sem janela).
- [x] **Backup da configuração** (Configurações › Exportar/Importar): .zip com todos os perfis, o mapa das teclas e o perfil ativo. Importar mostra a lista de ações antes de gravar; perfis inválidos ficam de fora.
- [x] Texto "APSO MACRO" em letras de pixel (desenho próprio 5x7 com sombra), bem apagado no canto da janela.
- [x] **Duas teclas juntas** (Ações › Duas teclas juntas): 15 combinações (K1+K2 … K5+K6), gravadas no perfil só quando têm ação. As teclas que fazem parte de uma combinação esperam 0,25 s antes de rodar sozinhas; as outras rodam na hora.
- [x] D3: **rajadas** — cada passo do knob continua contando (volume e rolagem não perdem passos); abrir app/pasta/site e trocar perfil não repetem no mesmo controle em menos de 0,4 s.
- [x] **Rolar para cima/baixo** (ação para o knob; espera Ctrl/Shift/Alt soltarem para não virar zoom).
- [x] **Pacote com Java embutido** (`.\gradlew.bat pacote`, jpackage app-image, ~75 MB): `APSO Macro.exe` com ícone próprio. `.\gradlew.bat instalar` agora instala o pacote e recusa rodar com o app aberto. Sem WiX, então não há .msi; não é assinado.
- [ ] Teste físico: combinações, rolagem e rajada no MacroPad real.
- [ ] Problema conhecido: o MacroPad manda Ctrl+Shift+Alt+número e os jogos também recebem (no Minecraft: agacha e vai para o slot). O app só lê, não bloqueia. Ver opções em docs/hardware.md.
- [x] F2 (parcial): **Gravar teclas no MacroPad** pelo próprio app (Dispositivos), com confirmação e teste só na K6. Teste físico (15/12/2026): K6 e depois os 9 controles gravados como Ctrl+Alt+Num 1–9 pelo APSO, conferidos no Teste guiado.
- [ ] Ideia: **LED por perfil**. A leitura do app original mostrou que o aparelho só tem **3 modos de LED**, sem cor RGB, e que cada troca grava na memória flash. Ver docs/hardware.md (Fase F). Nada é enviado ao aparelho sem autorização.
- [ ] Ideia: apertar 2 teclas juntas como um controle extra.

## v0.5.0 (publicada em 23/12/2026)

- [x] "Enviar atalho" espera a tecla do MacroPad soltar e aperta o atalho devagar (80 ms), para o OBS perceber.
- [x] F13–F21 escondidas dos outros programas (`PadKeyHider`, gancho de teclado): cada atalho vale só no perfil ativo e sai ao apertar. Falta o teste físico.
- [x] Atalhos próprios no MacroPad (Dispositivos): grava qualquer atalho direto no aparelho, sem F13–F21 antes. Falta o teste físico.

- [x] Conjunto F13–F21 sem modificadores gravado pelo APSO e confirmado no Teste guiado (15/12/2026); evita que jogos recebam Ctrl/Shift/Alt. Falta o teste no Minecraft.
- [x] Apps abertos pelo APSO não herdam a pasta do Java embutido no PATH (o OBS prendia `msvcp140.dll` e travava a atualização); `instalar` diz qual programa está segurando arquivos.

- [x] D2: **Digitar texto** (`TYPE_TEXT`, campo `text`): `SendInput` com `KEYEVENTF_UNICODE` em blocos de 20 letras, depois de Ctrl/Alt soltarem; Enter e Tab viram as teclas de verdade. Até 1000 caracteres; o texto não vai para o log.
- [x] D2: **Sequência de ações** (`SEQUENCE`, campo `steps`; passo `WAIT` com `waitMs`): até 20 passos, espera de 50 ms a 10 s por passo, **tempo entre passos** ajustável (0–10 s, campo `gapMs`) e 60 s no total; mínimo de 40 ms entre passos; para no primeiro que falhar. Sem sequência dentro de sequência e sem trocar perfil no meio. Editor de passos em Ações (subir, descer, remover).
- [x] Digitar texto e sequência entram na proteção contra rajada (0,4 s).
- [x] **Escolher da lista de apps do PC** (Abrir aplicativo/arquivo e passos): lê os atalhos do menu Iniciar e da Área de Trabalho (.lnk pelo LinkInfo, sem COM e sem executar nada; .url). Se o atalho aponta para um .exe, usa o .exe; senão (Steam, Microsoft Store) abre pelo próprio atalho. Botão **Pasta…** nos passos.
- [x] **Mudar resolução da tela** (`DISPLAY_RESOLUTION`, campo `display`): `ChangeDisplaySettingsEx` sem gravar no registro, testado antes com `CDS_TEST`; apertar de novo volta à normal. A lista vem de `EnumDisplaySettings` (só o que o monitor aceita). Leitura no PC do usuário: 2560x1080 @ 60 Hz, aceita 1920x1080. Depois de trocar, pede "manter proporção" (`SetDisplayConfig`, escala ASPECTRATIOCENTEREDMAX, sem gravar) como as Configurações do Windows; o primeiro teste do usuário tinha esticado a imagem. Plano B: centralizar quando a altura é a mesma. Teste físico (15/12/2026): 1920x1080 com tarja preta, como nas Configurações; apertar de novo volta.
- [ ] Teste físico: digitar texto, sequência e trocar resolução no MacroPad real.
- [ ] Microfone (silenciar o microfone do Windows).
- [ ] OBS (WebSocket, senha no cofre do Windows, nunca em JSON).

## Fora do escopo até agora

- Microfone e OBS (D2) — planejados na v0.5.0.
- Tratamento de rajadas do knob além da fila limitada (D3).
- Troca de perfil pelo aplicativo em primeiro plano (E3, futuro).
- Bandeja, inicialização automática, instância única e instalador `jpackage` (Fase G).
