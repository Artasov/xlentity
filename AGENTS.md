# xlentity · серверный NeoForge

Если чат открыт отдельно, прочти `F:\dev\xlmine\AGENTS.md`. Проверка — `.\gradlew.bat build`.

- [EntitySpawnHandler](src/main/java/com/xlentity/main/EntitySpawnHandler.java) применяет атрибуты, эффекты и экипировку при спавне. [Nightmare Stalker](docs/nightmare-stalker-balance.md) имеет отдельные правила и mixin.
- [Config.java](src/main/java/com/xlentity/config/Config.java) читает `config/xlentity.json`. Сделай backup и проверь JSON до `/xlentity reload`. При ошибке чтения `loadOrCreate` может записать значения по умолчанию поверх файла.
