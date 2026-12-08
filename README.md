# PokeDragon Mobile

Launcher Android do servidor **PokeDragon Cobblemon**. É um fork do
[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) (release `gladiolus`): roda o
Minecraft Java direto no celular, sem precisar de outro app.

## O que muda em relação ao Pojav

- Nome, ícone, cores e pacote `com.pokedragon.launcher` (instala ao lado do Pojav, sem conflito).
- **Jogar** baixa/atualiza o modpack do servidor (Mobile ou Normal, escolha salva) e instala o Fabric antes de abrir.
- Botões de Site e Discord do PokeDragon; app em português por padrão.
- RAM padrão 50% maior e controles na tela pensados para Cobblemon.

O código PokeDragon fica em `app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/pokedragon/`.

## Build

Precisa do Android SDK, NDK e JDK 17 (o `jbr` do Android Studio serve):

```bash
./gradlew :app_pojavlauncher:assembleDebug
```

O APK sai em `app_pojavlauncher/build/outputs/apk/debug/`.

## Licença

GPL-3.0, como o PojavLauncher (veja `LICENSE`).
