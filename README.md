# PokeDragon Mobile

Launcher Android do servidor **PokeDragon Cobblemon**. É um fork do
[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) (release `gladiolus`): roda o
Minecraft Java direto no celular, sem precisar de outro app.

## O que muda em relação ao Pojav

- Nome, ícone, cores e pacote `com.pokedragon.launcher` (instala ao lado do Pojav, sem conflito).
- Tela própria no estilo do launcher de PC: status do servidor e novidades com imagem vindos do `manifest.json`,
  cabeça da skin do jogador, login simples (Microsoft ou nick) e engrenagem com memória, resolução e controles.
- Sempre o modpack **Mobile**. **Jogar** pede só o nick na primeira vez e instala tudo: modpack, Fabric,
  Minecraft e Java 21. Depois o jogo abre direto no servidor (`--quickPlayMultiplayer`).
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

O APK sai em `app_pojavlauncher/build/outputs/apk/debug/`.

## Licença

GPL-3.0, como o PojavLauncher (veja `LICENSE`).
