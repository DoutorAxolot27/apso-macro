# APSO Macro

Gerenciador de MacroPads da APSO Studio: atribui ações a botões físicos, abre aplicativos e sites, controla mídia e organiza perfis. Funciona sozinho, sem servidor, conta, assinatura ou nuvem, e não depende do Peppa Client.

**Versão:** 0.5.0 ([baixar](https://github.com/DoutorAxolot27/apso-macro/releases)). Lê o MacroPad real (Mini 6-key, VID 1189 / PID 8890) e grava nele as teclas que o app usa (Dispositivos › Gravar teclas no MacroPad). K1–K6, o knob e combinações de duas teclas disparam as ações depois do **Teste guiado** (Diagnóstico). Roda escondido perto do relógio e pode abrir com o Windows. O simulador continua disponível.

## Requisitos

- Windows 10 ou 11
- Java 17 ou mais novo (JDK, para compilar)
- Internet só na primeira compilação, para o Gradle baixar dependências

## Comandos

```powershell
.\gradlew.bat build      # compila e roda os testes
.\gradlew.bat test       # só os testes
.\gradlew.bat run        # abre o app (funciona sem hardware)
```

Pasta de dados separada para testes (não mexe nos seus perfis):

```powershell
.\gradlew.bat run --args="--home C:\ApsoDev\macro-teste"
```

## Como usar

| Tela | O que faz |
| --- | --- |
| **Dispositivos** | Mostra o simulador e o estado do MacroPad real, com as capacidades confirmadas. |
| **Perfis** | Criar, renomear, duplicar, excluir, ativar, importar (com revisão) e exportar perfis JSON. |
| **Ações** | Clique numa tecla (K1–K6) ou no knob (horário, anti-horário, clique) e escolha a ação. Salve com **Salvar** ou Ctrl+S. |
| **Configurações** | Idioma (PT-BR / EN-US), tema escuro ou claro e acesso à pasta de dados. |
| **Diagnóstico** | Simulador do MacroPad, pausar macros, simular desconexão e registro de eventos. |

### Ações disponíveis

- Abrir aplicativo (`.exe`, com argumentos separados, um por linha)
- Abrir arquivo ou pasta com o app padrão
- Abrir site (`http`/`https`)
- Volume +/−, silenciar, reproduzir/pausar, próxima e anterior (teclas de mídia do Windows)
- Enviar atalho (ex.: `Ctrl+Shift+S`): grave clicando no campo e apertando as teclas. Vale só no perfil ativo: com o app aberto, as teclas F13–F21 do MacroPad ficam escondidas dos outros programas. Espera Ctrl/Shift/Alt soltarem antes de enviar. Só no Windows.
- Rolar para cima/baixo (rodinha do mouse)
- Digitar texto: digita um texto pronto (até 1000 caracteres, Enter vira nova linha) na janela em foco. O texto não vai para o log. Só no Windows.
- Sequência de ações: até 20 passos em ordem (abrir app/arquivo/site, mídia, rolar, atalho, digitar texto e **Esperar** de 50 ms a 10 s; tempo entre passos de 0 a 10 s; no máximo 60 s de espera somados). Para no primeiro passo que falhar. Não pode ter sequência dentro de sequência nem troca de perfil no meio.
- Mudar resolução da tela (monitor principal): liga/desliga entre a resolução escolhida (ex.: 1920x1080 para gravar) e a normal. A troca é temporária (não grava no Windows; reiniciar volta à normal), mantém a frequência atual quando o monitor aceita e é testada antes de aplicar. Sem administrador.
- Trocar perfil (só troca o perfil ativo; nunca executa ações do outro perfil)
- Nenhuma ação

O comando de um aplicativo é montado como lista de argumentos (`ProcessBuilder`), nunca como linha de shell. Para `.bat`, `.cmd` e outros arquivos, use **Abrir arquivo ou pasta**.

## Rodar em segundo plano

- **Pacote:** `.\gradlew.bat pacote` gera `build\jpackage\APSO Macro\APSO Macro.exe` com o Java embutido (não precisa de Java instalado no PC; não é assinado).
- **Instalar:** `.\gradlew.bat instalar` copia esse pacote para `%LOCALAPPDATA%\Programs\APSO Macro` e cria o atalho **APSO Macro** no menu Iniciar. Feche o app antes (ícone perto do relógio › Sair); com ele aberto, o comando se recusa a rodar.
- **Desinstalar:** feche o app, desmarque "Abrir com o Windows", apague `%LOCALAPPDATA%\Programs\APSO Macro` e o atalho do menu Iniciar. Os dados ficam em `%LOCALAPPDATA%\APSO\Macro` (apague se quiser).
- **Fechar a janela** deixa o app perto do relógio: as teclas do MacroPad continuam funcionando. Para sair de vez: botão direito no ícone › **Sair**.
- O **ícone** fica na cor do perfil ativo, com a inicial do nome. Ao trocar de perfil aparece um aviso rápido no canto da tela.
- **Configurações › Abrir com o Windows** (só no app instalado) faz o app abrir escondido ao entrar no Windows.
- Só um APSO Macro roda por vez. Abrir de novo só mostra a janela do que já está aberto.

## Backup da configuração

**Configurações › Exportar configuração…** salva um `.zip` com todos os perfis, as ações e as teclas aprendidas do MacroPad. **Importar configuração…** mostra o que vai entrar e só grava depois que você confirma. Serve para levar a configuração de uma pasta de teste (`--home`) para o app instalado, ou para outro PC.

## Onde ficam os dados

`%LOCALAPPDATA%\APSO\Macro\`

```text
settings.json        idioma, tema, perfil ativo, tamanho da janela
profiles\<id>.json   um arquivo por perfil (+ .bak da versão anterior)
devices\             mini6-mapping.json: teclas aprendidas no Teste guiado
deleted\             perfis excluídos (dá para recuperar)
logs\                logs rotativos (3 × 512 KB), sem texto digitado
```

A gravação é atômica (arquivo temporário seguido de troca), e a versão anterior fica no `.bak`. Se um perfil corromper e o `.bak` estiver bom, o app usa o backup e avisa na tela Perfis.

Exemplo de perfil:

```json
{
  "schemaVersion": 1,
  "id": "default",
  "name": "Principal",
  "bindings": {
    "K1": { "type": "OPEN_APP", "path": "C:/Windows/System32/notepad.exe", "args": [] },
    "K2": { "type": "OPEN_URL", "url": "https://www.youtube.com/" },
    "KNOB_CW": { "type": "VOLUME_UP" },
    "KNOB_CCW": { "type": "VOLUME_DOWN" },
    "KNOB_PRESS": { "type": "MUTE_TOGGLE" }
  }
}
```

Controles ausentes viram `NONE`. Um perfil importado passa por validação e por uma tela de revisão; ele não é ativado nem executado automaticamente.

## Diagnóstico

- **Diagnóstico › Simulador**: os botões passam pelo mesmo caminho que um dispositivo real usará (fonte → roteador → fila de ações).
- **Diagnóstico › Eventos**: mostra controle, ação e resultado. Uma tecla segurada só dispara uma vez.
- Logs: `%LOCALAPPDATA%\APSO\Macro\logs\apso-macro-0.log`.
- **Diagnóstico › Teste guiado**: pede um controle por vez (K1–K6, knob para cada lado e clique) e monta a tabela do que cada um envia; **Copiar tabela** copia em Markdown e **Usar estas teclas** liga o MacroPad real às ações (salvo em `devices/mini6-mapping.json`).
- **Diagnóstico › MacroPad real**: leitura somente leitura do aparelho (VID 1189, PID 8890). Mostra tecla, interface e bytes de cada evento; **Copiar resultados** copia tudo.
- No terminal: `.\gradlew.bat run --args="--hid-list"` lista as interfaces do MacroPad e fecha.
- Hardware real: veja [docs/hardware.md](docs/hardware.md).

## Desinstalar

1. Feche o APSO Macro.
2. Apague a pasta do programa (quando houver instalador, use *Aplicativos instalados* do Windows).
3. Para remover também perfis e configurações, apague `%LOCALAPPDATA%\APSO\Macro\`.

## Documentação

- [docs/roadmap.md](docs/roadmap.md): entregas e o que vem depois
- [docs/arquitetura.md](docs/arquitetura.md): pacotes, contratos e decisões técnicas
- [docs/hardware.md](docs/hardware.md): roteiro de identificação do MacroPad (Fase B)

APSO Studio. Não é afiliado a fabricantes de MacroPads.

## Licença

MIT. Veja [LICENSE](LICENSE). Os arquivos do utilitário original do fabricante (MINI KeyBoard) não fazem parte deste repositório.
