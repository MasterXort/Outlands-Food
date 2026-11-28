# Outlands-Food

Real-time food spoilage plugin for the Outlands server (Minecraft 1.21.11, Paper/Purpur, Java 21).

Status: **work in progress, stage 2 of 11 (config loading)**. The full README (installation, configs, commands,
permissions, known limitations, manual test checklist) is written at the last stage.

## Build

Requires JDK 21 (Gradle toolchains pick it up).

```
./gradlew build        # compile, run tests, build build/libs/Outlands-Food-<version>.jar
./gradlew runServer    # local Paper 1.21.11 test server (asks to accept the Minecraft EULA on first start)
```

## Specification

The technical specification lives outside this repository (`1claude-docs/Outlands-Food-plugin.md` in the server workspace).
