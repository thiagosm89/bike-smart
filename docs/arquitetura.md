# Arquitetura

Tablet Android, uma activity, UI em Compose. A bike não tem API HTTP. Tudo passa pelo GATT do Fitness Machine Service.

```text
MainActivity
  BikeApp (navegação + gaveta)
    telas Compose
      BikeViewModel          estado único (DashState)
        FtmsClient           fila serial de BLE
        WorkoutEngine        relógio e bloco atual
        PlaylistPlayer       fila de áudio
        AppStore             SharedPreferences "smart13k"
```

`BikeViewModel` é a única ponte. Tela não chama Bluetooth. `FtmsClient` não conhece treino nem pessoa.

## Módulos

| Pacote | Papel |
|---|---|
| `ui` | Telas, tema, formatação pt-BR, gráfico de barras. `AppScreen` decide a rota. |
| `ble` | Scan, GATT, fila de escrita, notify de Indoor Bike Data e Fitness Machine Status. |
| `ftms` | UUIDs, opcodes, parse, faixa de resistência, treinos, presets, calorias, texto do pedido à OpenAI (`WorkoutCoach`). |
| `data` | JSON em preferências: treinos por pessoa, pessoas, histórico, faixas, último aparelho, chave da OpenAI. |
| `net` | POST `https://api.openai.com/v1/chat/completions` com o modelo `gpt-6.3-astra`. Não guarda o áudio. |
| `audio` | `MediaPlayer` com foco de áudio, as cinco faixas embutidas em `res/raw`, e `VoiceCapture` (reconhecimento pt-BR). |

## Estado

`DashState` guarda tela, link, métricas, treino ativo, pessoa selecionada, histórico, calorias da sessão, playlist, `openAiReady` (se há chave) e a conversa da montagem (`coachExchanges`, `coachProposals`). Essa conversa vive só na sessão do app: sai ao trocar de pessoa ou em **Nova conversa**, e não vai para as preferências. O texto da chave não entra nesse estado. A UI só lê esse estado e chama funções do view model.

Navegação (`AppScreen`):

| Valor | Tela |
|---|---|
| `PAINEL` | Treino livre. É a raiz do botão voltar. |
| `TREINO_RIDE` | Treino em barras. |
| `TREINOS` / `EDITOR` / `VOZ` | Lista, editor de blocos e fala que pede o treino. |
| `CONEXAO` | Busca e detalhes do protocolo. |
| `PESSOAS` / `HISTORICO` | Cadastro e histórico local. Um registro sai pelo botão Tirar. |
| `DESEMPENHO` | Barras diárias, semanais e mensais. A conta está em `data/Performance.kt`. |
| `CONFIG` | Configurações. O campo da chave da OpenAI fica nesta tela. |

A gaveta é um `ModalNavigationDrawer` em `BikeApp`. O ícone em `AppMenu` só abre `LocalMenuDrawer`. O painel em `SideMenu` fica por cima do conteúdo e lista Livre, Treino, Pessoas, Histórico, Desempenho, Conectar ou Bike, Configurações e as pessoas.

## Bluetooth

`FtmsClient` enfileira todo acesso GATT num `Channel`. Uma operação termina antes da próxima. Isso evita escrever carga e start ao mesmo tempo.

Características usadas:

| UUID | Uso |
|---|---|
| `0x2AD2` Indoor Bike Data | Notify de velocidade, cadência, distância, potência, resistência. |
| `0x2AD6` Resistance Range | Leitura da faixa. Acima de 50 no máximo, trata como décimos (1–32). |
| `0x2AD9` Control Point | Write + indicate. Controle, start, stop, carga. |
| `0x2ADA` Machine Status | Notify/indicate. Opcode `0x07` é a borboleta mudando a marcha. |

Opcodes: `0x00` pedir controle, `0x04` carga alvo, `0x07` start, `0x08` stop/pause (`0x01` parar, `0x02` pausar). Resposta de sucesso: `0x80`, opcode, `0x01`.

A carga tem três formatos (`ResistanceCommandFormat`): décimos sint16, nível em 1 byte, nível em 2 bytes. Sem override, tenta o próximo formato se a bike responder inválido. O override fica em Detalhes da conexão.

`noteExternalLevel` grava a marcha que a bike escolheu e não devolve o mesmo comando. `requestLevel` é o que o app manda.

Conectar pede controle e **não** manda start. `startMachine` pede controle, manda start, espera 400 ms, zera `lastSentLevel` e `failedLevel` e só então reenvia a carga desejada. Sem isso, o primeiro bloco se perde enquanto a bike ainda está parada no peso 1.

## Sessão e calorias

Uma sessão aberta (`sessionOpen`) conta tempo, distância e kcal. Treino livre e treino guiado compartilham essa sessão. `openSession` zera os acumuladores. `closeSession` grava histórico se durou pelo menos 15 s e há pessoa selecionada. Guarda no máximo 200 registros, os mais novos primeiro.

Calorias em `ftms/Calories.kt`: com peso, equação ACSM de ergômetro de pernas (`VO2 = 10,8 × W / kg + 7`, 5 kcal por litro de O₂). Sem peso, `watts × segundos / 1000`. A tela mostra uma casa decimal.

## Persistência

`AppStore`, arquivo de preferências `smart13k`. Chaves: `workouts`, `selected`, `address`, `name`, `auto`, `format`, `tracks`, `riders`, `rider`, `history`, `openai`. A lista de músicas só é semeada com as faixas embutidas quando a chave `tracks` ainda não existe. Apagar a lista depois não a recria.

`workouts` é um objeto `people`: cada id de pessoa tem `items` e `selected`. Uma lista antiga em array é atribuída à pessoa selecionada na primeira abertura e regravada nesse objeto. `selected` antigo só entra nessa migração. Cada treino pode trazer `importance` e `basis`; treino antigo sem esses campos continua válido. A chave `openai` é a chave da API, só no tablet.

O pedido à OpenAI manda o perfil e as falas anteriores da montagem. A resposta é JSON com `ready`, `reply` e `workouts`. `ready` falso é uma pergunta. `ready` verdadeiro traz de 1 a 4 treinos, cada um com importância e embasamento. **Configurações** grava com **Guardar chave** e remove com **Apagar chave**. **Guardar chave** com campo vazio não altera o valor.

## Música

URIs `android.resource://com.appbike.painel/raw/<nome>`. Os MP3 estão em `res/raw` e o Gradle não comprime `mp3`, para o `MediaPlayer` abrir direto. Faixas extras entram pelo seletor de documentos (`audio/*`), com permissão persistente, sem `READ_MEDIA_AUDIO`.

Crédito obrigatório na tela: Kevin MacLeod (incompetech.com), CC BY 4.0. Não substitua por fonograma comercial.

## Build

`minSdk` 26, `compileSdk` 36, `targetSdk` 35, Java 17, Compose BOM `2024.12.01`. `gradle.properties` suprime o aviso do AGP 8.7.3 com compileSdk 36. A tela fica ligada e gira (`fullSensor`).
