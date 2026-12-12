# ZeroVisual: маршруты по проекту

Проверено 10.12.2026. Это навигация по исходникам, не заявление о готовности всех функций.
Начинать с [HANDOFF.md](../../HANDOFF.md): актуальная работа, ограничения, результаты проверок. Он gitignored и не входит в автоматический индекс.
[Обзор](overview.md) читать один раз; `index.json` опрашивать скриптом, не загружать целиком.

## Как читать пути

Корень репозитория: `C:/Users/KOMETA/ZeroVisual_Client`.
`J` ниже = `<версия>/src/main/java/com/zerovisual/`; `R` = `<версия>/src/main/resources/`.
Версии: `1.16.5`, `1.21.4`, `1.21.11`, `26.3`, `1.8.9` — отдельные каталоги сборки, не названия Git-веток.
Текущий фокус — 1.16.5. Для него проверены маршруты ниже; в других версиях сначала искать соответствие, а не предполагать одинаковый API.
Для переноса логики использовалась 1.21.4; для размеров шрифтов и значков — 1.21.11. 1.8.9 имеет другой ввод клавиш и платформенные адаптации.

## Маршруты (наблюдались в коде и предыдущих проверках)

| Задача | Где начать → куда идти | Что проверить |
|---|---|---|
| Запуск и события | `R/fabric.mod.json` → `J/ZeroVisualClient.java` → `J/module/ModuleManager.java` | Регистрация модуля, tick, HUD/world callbacks, включённость |
| Настройки функции | `J/module/impl/{visuals,cosmetics,hud,utilities,performance}/` → `J/setting/` | Точное имя функции/настройки, доступные режимы, сериализация |
| Тени, формы, прозрачность | `J/render/Render2D.java`, `DrawContext.java`, `WorldRender.java` → вызывающий модуль | Матрица камеры применяется один раз; alpha/blend/depth/cull; вложенный scissor |
| HUD и размещение | `J/module/HudModule.java` → `J/module/impl/hud/` → `J/gui/HudEditor.java`, `Theme.java` | `place`, границы карточки, координаты, режим чата |
| Меню функций и клики | `J/gui/ClickGuiScreen.java` → `Panel.java` → `ModuleButton.java` → `component/` | Рендер отдельно от hitbox/обработчика; преобразование мыши и обрезка |
| Профили и перенос | `J/gui/ProfilesScreen.java` → `J/config/ConfigManager.java` → `ClickGuiScreen.loadLayout/saveLayout` | `modules`, `settings`, `hud`, `gui`; профили в игровом `config/zerovisual/profiles/` |
| Шрифты и значки | `J/module/impl/utilities/ClickGui.java` → `Render2D.styled` → `R/assets/zerovisual/font/*.json` | Размер STB vs FreeType, baseline, fallback; TTF исключены из индекса как бинарные |
| Mini me / ник питомца | `J/module/impl/cosmetics/Pet.java` → `J/mixins165/EntityRendererMixin.java` | `Pet.posedEntity`, исключение из Nametags; перенос до масштабирования |
| Nametags / головы | `J/module/impl/visuals/Nametags.java`, `J/module/impl/hud/TargetHud.java` → `DrawContext` | Игрок или косметическая копия; UV-область головы отдельно от размера вывода |
| Частицы / прыжок / убийство | `ZeroVisualClient` callbacks → `cosmetics/HitParticles.java`, `cosmetics/KillEffect.java`, `visuals/JumpCircles.java` под `module/impl/` | Событие spawn/trigger, камера, glyphs, порядок относительно облаков |
| Шляпа / прочая косметика | `J/module/impl/cosmetics/ChinaHat.java`, `Wings.java`, `Halo.java` → `WorldRender` | Две стороны геометрии, состояние после соседних модулей, вид сверху/снизу |
| Эмоции | `J/emote/` → `J/util/EmoteRig16.java`, `ModelPartSlicer16.java` → `J/mixins16/BipedEntityModelMixin.java` | Каналы позы, разрезы, восстановление pivot/углов после эмоции |
| MusicMenu | `J/gui/MusicScreen.java` → `J/music/MusicCatalog.java`, `MusicPlayer.java`, `MusicRoom.java` | Экран отдельно от воспроизведения и сетевой синхронизации |
| Игра с другом | `J/gui/PwfScreen.java` → `J/pwf/PwfManager.java`, `PwfSession.java`, `PeerLink.java` | Приглашение/подключение; `PwfSelfTest` подтверждает только локальные сценарии |
| Relay / внешние сервисы | [relay/README.md](../../relay/README.md) → `relay/src/index.js` → `music.js`, `ai.js`, `link.js`, `player.js` | Cloudflare Worker маршруты; чтение кода не означает разрешение на deploy |
| Подпись и релиз | `<версия>/build.gradle` → `J/util/BuildVerifier.java` → `.github/workflows/{build,release}.yml` | `signModJar`, `META-INF/zerovisual.sig`, проверка публичным ключом; приватный ключ не выводить |
| Интеграция с Minecraft | `R/zerovisual.mixins.json`, `zerovisual.mixins165.json` → `J/mixins16/`, `mixins165/` | В 1.16.5 оба конфига активны; не искать только в `mixin/` новой версии |

## Короткие запросы

```powershell
$mapper = 'C:/Users/KOMETA/.codex/skills/project-map/scripts/project_map.py'
python $mapper query docs/project-map Render2D --families
python $mapper query docs/project-map Nametags --prefix 1.16.5/ --limit 8
python $mapper query docs/project-map '' --prefix relay/ --limit 10
python $mapper check docs/project-map
python $mapper build . --out docs/project-map
```

После запроса открыть несколько нужных диапазонов `rg -n`, затем сверить с текущим кодом. Общий относительный путь не доказывает одинаковое поведение.

## Проверки и ограничения

- Из каталога 1.16.5: `./gradlew.bat build --offline --max-workers=4`; итоговый JAR в `build/libs/`, подпись добавляется автоматически при наличии настроенного ключа.
- Игровой harness — в `ZeroVisualClient.java`: искать `devWorld`, `devEnable`, `devOnly`, `devScreenshotMs`, `devExitMs`. Настройки и ограничения запусков — в HANDOFF.
- Скриншоты проверок: `1.16.5/run/screenshots/fix-*.png`; игровой `run/`, сборки и бинарные ресурсы намеренно не индексируются.
- Клиент компилируется ≠ функция визуально корректна; локальный spawn/trigger ≠ реальный бой/внешний сервер; сетевую синхронизацию проверять отдельно.
- Не менять пользовательские игровые инстансы, не делать commit/push без запроса. Карта не расширяет разрешения задачи.
- Указатели на методы предпочтительнее сохранённых номеров строк. После переименований обновить индекс и вручную проверить эти маршруты.
