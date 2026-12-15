# Arquitetura

## Fluxo de um evento

```text
Fonte de eventos            Roteamento                  Execução                    Interface
(VirtualMacroPad,      →    InputRouter            →    ActionDispatcher      →     MainView (log, status)
 futuro HID/Raw Input)      - tecla segurada = 1x       - fila limitada (32)        via Platform.runLater
                            - pausa                     - 1 thread, fora do FX
                            - perfil ativo → Binding    - ActionRegistry
                                                          → ActionExecutor
```

Cada camada só conhece a interface da próxima. A interface nunca executa ações diretamente: até o botão **Testar** passa pela fila.

## Pacotes

| Pacote | Conteúdo |
| --- | --- |
| `app` | `Main`, `MacroApp` (JavaFX), `AppContext` (monta as peças), logs, `SnapshotRunner` (ferramenta de desenvolvimento) |
| `device` | `ControlId`, `DeviceDescriptor`, `DeviceCapabilities`, `DeviceProvider` |
| `device.mock` | `VirtualMacroPad` (simulador) |
| `device.hid`, `device.windows` | Reservados para a Fase B; ainda vazios de propósito |
| `input` | `InputEvent`, `InputEventSource`, `InputRouter` |
| `action` | `ActionType`, `Binding`, `ActionResult`, `ActionExecutor`, validação, executores, registro e fila |
| `profile` | `Profile`, `ProfileValidator`, `ProfileManager`, `ProfileRepository` |
| `persistence` | JSON (Gson), gravação atômica, pastas, migração de esquema, `settings.json` |
| `platform` | `PlatformAdapter` (Windows: SendInput via JNA; outros: java.awt.Desktop) |
| `integration` | Reservado (Peppa, NewzEditor, OBS), sempre opcional |
| `ui` | Telas JavaFX montadas em código (sem FXML), `I18n` |

## Decisões

- **Sem FXML.** As telas são montadas em código. Isso reduz arquivos e permite reconstruir a interface ao trocar de idioma sem reiniciar.
- **Perfis imutáveis na memória.** O `ProfileManager` só guarda cópias validadas; o editor trabalha num rascunho (`Profile.copy()`). Assim a thread de ações lê o perfil ativo sem trava.
- **Validação em dois níveis.** O formato (caminho absoluto, URL http/https, limites) é validado ao salvar ou importar. A existência do arquivo só é verificada na hora de executar, com um aviso não bloqueante no editor, para que perfis de outro PC possam ser importados.
- **OPEN_APP só aceita `.exe`/`.com` no Windows.** Scripts `.bat`/`.cmd` passariam pelo `cmd.exe`, que reinterpreta argumentos; para eles existe OPEN_PATH.
- **Teclas de mídia por SendInput.** Não exigem administrador nem driver. Volume e mute agem no dispositivo de áudio padrão do Windows.
- **SWITCH_PROFILE não encadeia.** Só muda o perfil ativo, então não existe recursão entre perfis.
- **Excluir não apaga.** O arquivo vai para `deleted/` com data e hora.
- **Sem HID de escrita.** Nada é enviado ao dispositivo até o protocolo ser identificado e validado (Fases B e F).

## Testabilidade

- `OpenAppExecutor` recebe um `ProcessStarter`; nos testes, nenhum processo é aberto.
- `PlatformAdapter` falso nos testes de URL, arquivo e mídia.
- `ActionDispatcher.awaitIdle()` permite esperar a fila de forma determinística.
- `--home <pasta>` isola os dados; `--snapshot <pasta>` salva PNGs das telas e fecha (usado para revisar o visual).
