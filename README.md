# PokeDragon Mobile

Launcher Android do servidor **PokeDragon Cobblemon**. É um fork do
[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) (release `gladiolus`): roda o
Minecraft Java direto no celular, sem precisar de outro app.

## O que muda em relação ao Pojav

- Nome, ícone, cores e pacote `com.pokedragon.launcher` (instala ao lado do Pojav, sem conflito).
- Tela própria no estilo do launcher de PC: status do servidor e novidades com imagem vindos do `manifest.json`,
  cabeça da skin do jogador, login simples (Microsoft ou nick) e engrenagem com memória, resolução e controles.
- Modpack **Mobile** (mais leve) por padrão; na engrenagem dá pra trocar pelo **Normal** do PC. **Jogar** pede só o nick na primeira vez e instala tudo: modpack, Fabric,
  Minecraft e Java 21. Na engrenagem dá pra ligar "Entrar direto no servidor" (`--quickPlayMultiplayer`),
  que vem desligado.
- **Modo leve** na tela inicial: resolução de ~480 linhas, memória recomendada, modpack Mobile e gráficos no mínimo;
  desligar devolve o que estava antes. Em aparelho de até 4 GB já vem ligado na primeira abertura.
- Renderizador LTW por padrão; a variável do renderizador foi renomeada para o Sodium não recusar o jogo.
- RAM padrão 50% maior e controles na tela pensados para Cobblemon.

O código PokeDragon fica em `app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/pokedragon/`.

## Build

Precisa do Android SDK, NDK 28.2 e de um JDK 17+ (o `jbr` do Android Studio serve).
Antes do primeiro build, traga o Java 21 e o renderizador LTW (vêm do APK oficial do Pojav e ficam fora do git):

```powershell
powershell -ExecutionPolicy Bypass -File scripts/baixar-componentes.ps1
```

```bash
./gradlew :app_pojavlauncher:assembleDebug
```

Sem esse passo o APK abre, mas o jogo não roda (falta o Java).

O APK de teste sai em `app_pojavlauncher/build/outputs/apk/debug/` (pacote `com.pokedragon.launcher.debug`).

## Versão final (para distribuir)

A versão final é otimizada (R8 encolhe código e recursos) e leva só as peças ARM, que é o que os
celulares usam: fica com ~56 MB em vez de ~88 MB.

1. Crie a chave de assinatura (uma vez só). Ela fica em `%USERPROFILE%\PokeDragon-chave\` e a senha no
   `keystore.properties` da raiz, os dois fora do git. **Guarde uma cópia dos dois**: sem a chave, quem já
   instalou não consegue atualizar o app.

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts/criar-chave.ps1
   ```

2. A cada versão nova, suba `POKEDRAGON_VERSION_CODE` e `POKEDRAGON_VERSION_NAME` no topo de
   `app_pojavlauncher/build.gradle` e gere o APK:

   ```bash
   ./gradlew :app_pojavlauncher:assembleRelease
   ```

O APK sai em `app_pojavlauncher/build/outputs/apk/release/`. Para testar a versão final num emulador x86,
use `assembleRelease -PtodasAbis`.

## Licença

GPL-3.0, como o PojavLauncher (veja `LICENSE`).
