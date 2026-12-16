# Exp Addon

An addon for [BlackAddons](https://gitlab.blackaddons.com/blackaddons/blackaddons-reimagined), for Minecraft 26.3 and
26.2, made by lhamarx. It is not made or endorsed by the BlackAddons Team.

Auto Experiments plays Chronomatron and Ultrasequencer at the Experimentation Table on Hypixel Skyblock. It reads the
stake you pick, answers the rounds that give the most Superpairs clicks and closes the game. Your own clicks are
ignored while it answers, so you can't break the pattern by accident.

Automating experiments breaks Hypixel's rules. Use it at your own risk.

## Download

- Minecraft 26.2: [exp-addon-26.2-1.0.0.jar](download/exp-addon-26.2-1.0.0.jar)
- Minecraft 26.3: [exp-addon-26.3-1.0.0.jar](download/exp-addon-26.3-1.0.0.jar)

Open the file and press the download button (the arrow at the top right).

## Use

Put the jar for your Minecraft (`exp-addon-26.2-<version>.jar` or `exp-addon-26.3-<version>.jar`) into
`.minecraft/mods` next to BlackAddons, which provides the API at runtime. Open the ClickGUI (Right Shift or `/b`)
and find the **Auto Experiments** tab.

## Build

You need JDK 25. `blackaddons-api` comes from the public BlackAddons package registry, so no account is needed.

```sh
gradle build-all      # or build-26.3 / build-26.2
```

The jars land in `<version>/build/libs/`.

## Layout

- `core/` - the whole addon. Only `blackaddons-api` is on its classpath, so it works on every Minecraft version.
- `26.3/`, `26.2/` - ship `core` with that version's manifest. Their build is `gradle/platform.gradle.kts`.
- `fabric.mod.json` - one manifest for every version, filled in from `gradle.properties`.

Built from the BlackAddons addon template (CC0). The addon uses only the published `blackaddons-api` and contains no
code taken from the BlackAddons repository or from other mods.
