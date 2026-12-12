# Painel Smart 13K — guia para agentes

App Android (Kotlin, Jetpack Compose) para a bike ergométrica **MegaGym Smart Advanced 13K** num tablet Samsung. Pacote `com.appbike.painel`. O tablet fala Bluetooth LE **FTMS** (serviço `0x1826`): lê velocidade, cadência, potência, distância e marcha, e escreve o nível de carga (1–32).

Leia isto antes de alterar código. Os detalhes estão em:

- [docs/arquitetura.md](docs/arquitetura.md) — módulos, estado, persistência e como o comando chega na bike
- [docs/funcionalidades.md](docs/funcionalidades.md) — o que cada tela faz e os comportamentos que não podem quebrar

## Manutenção da documentação

Toda mudança de funcionalidade ou de comportamento visível atualiza a documentação **no mesmo trabalho**, antes de encerrar.

1. Se mudou fluxo, regra de negócio, protocolo, persistência ou navegação, edite `docs/funcionalidades.md` na seção correspondente. Descreva o comportamento novo: o que o usuário faz, o que o app faz, o que a bike recebe.
2. Se mudou módulo, classe de fronteira, formato salvo ou ordem de comandos, edite `docs/arquitetura.md`.
3. Se surgiu uma funcionalidade nova, acrescente uma seção em `docs/funcionalidades.md` e, se ela tiver módulo próprio, uma linha no mapa de `docs/arquitetura.md`.
4. Não deixe o código e os docs divergentes. Não descreva intenção futura como se já existisse.
5. Mantenha os nomes de tela, botão e comando iguais aos do código (`Iniciar bike`, `OP_START`, `AppScreen.PAINEL`).

## Onde mexer

| Pedido | Primeiro arquivo |
|---|---|
| Tela, navegação, gaveta, modal | `ui/BikeApp.kt`, `ui/RideChrome.kt`, a screen do fluxo |
| Sessão, calorias, treino, pessoa, apagar pedal | `ui/BikeViewModel.kt` |
| Gráfico diário, semanal ou mensal | `data/Performance.kt`, `ui/PerformanceScreen.kt` |
| Bluetooth, start/stop, carga | `ble/FtmsClient.kt`, `ftms/FtmsProtocol.kt` |
| Parse de pacote ou fórmula | `ftms/` e o teste ao lado em `src/test` |
| O que fica no tablet | `data/AppStore.kt`, `data/Rider.kt` |
| Treinos por pessoa, voz, OpenAI | `data/RiderWorkouts.kt`, `ftms/WorkoutCoach.kt`, `ui/VoiceWorkoutScreen.kt`, `ui/SettingsScreen.kt` |
| Música | `audio/PlaylistPlayer.kt`, `audio/BundledMusic.kt` |

## Verificação

```text
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Teste de UI é no tablet ou no emulador: exercite o fluxo alterado (abrir, tocar, fechar). Teste unitário cobre protocolo, calorias, motor de treino e fração das barras. Não dá para provar a marcha física da bike só com teste de unidade.
