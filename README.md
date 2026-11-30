# Outlands-Food

Плагин порчи еды для сервера **Outlands** (Minecraft 1.21.11, Paper/Purpur, Java 21).
Еда портится по **реальному времени**: в инвентаре, в сундуках, пока игрок офлайн и пока сервер выключен.

| | |
|---|---|
| Версия | 0.1.0 |
| Платформа | Paper API 1.21.11 (работает и на Purpur), только Paper API, без NMS |
| Java | 21 |
| Soft-depend | `Nexo`, `Shopkeepers` |
| Команда | `/outlands-food`, без алиасов |
| Статус | этапы 1–11 из ТЗ готовы, 374 unit-теста зелёные. **На живом сервере плагин ещё не запускался**: список проверок первого запуска в разделе [8](#8-чек-лист-первого-запуска) |

Разделы 1–8 для администратора сервера (по-русски). Раздел [For developers](#for-developers) для тех, кто придёт через GitHub (по-английски).

---

## 1. Что делает плагин

Каждая еда из профиля проходит стадии порчи. Стадия считается лениво, по одной формуле, без тиков на каждый предмет:

```
age      = rate × (now − anchor)        // rate сейчас всегда 1.0
progress = age / lifetime               // 0 … 100%
стадия   = первая, у которой progress < until
progress ≥ 100%  →  предмет гнилья
```

Стадии по умолчанию (`stages.yml`, пресет `default`):

| id | В lore | Конец стадии | Сытость | Насыщение | Эффект при поедании |
|---|---|---|---|---|---|
| `fresh` | Свежее | 8.3% срока | 100% | 100% | нет |
| `stale` | Полежавшее | 75% | 100% | 100% | нет |
| `old` | Старое | 91.7% | 50% | 50% | нет |
| `spoiled` | Испорченное | 100% | 10% | 10% | Голод I, 3 минуты, шанс 100% |
| (100%) | предмет гнилья | | несъедобно | | |

Пример для хлеба (`lifetime: 24h`): свежий около 2 ч, полежавший до 18 ч, старый до 22 ч, испорченный до 24 ч, затем гниль.

Что ещё делает плагин:

| Механика | Поведение |
|---|---|
| Метка | На предмете хранится профиль, момент `anchor` и `rate` (PDC плагина). Еда без метки считается свежей в момент первого касания |
| Партии | `anchor` округляется **вниз** по сетке `batch` (30 мин по умолчанию). Еда одной партии стакается; округление всегда делает еду «старше», перекладывание её не омолаживает |
| Отображение | Одна строка в конце lore с названием стадии. Собственный lore предмета (в том числе Nexo) не трогается |
| Поедание | Сытость, насыщение и эффекты берутся из стадии: плагин пишет их в компоненты `food` и `consumable` предмета. Базовые значения всегда берутся с прототипа предмета (ванильного или Nexo), поэтому множители не накапливаются |
| Гниль | На 100% стак превращается в предмет гнилья группы **1 к 1**. Если гнилья больше максимального стака его предмета, остаток кладётся в инвентарь, при нехватке места выпадает рядом. Гниль несъедобна |
| Гниль: `empty_into` | ПКМ предметом гнилья: забрать 1 шт., выдать указанный предмет (миска с гнильём даёт миску) |
| Гниль: компостер | ПКМ по компостеру: забрать 1 шт., с шансом `compost_chance` поднять уровень. Если задан `empty_into`, вернуть его предмет |
| Готовка | Печь, коптильня, плавильная печь, костёр: результат получает порчу источника, **откатанную на одну стадию** с сохранением относительной позиции внутри стадии. Источник на первой стадии (`fresh`) не откатывается. Если в слоте результата печи лежит та же еда другой партии, обе стороны получают метку более старой |
| Крафт | Верстак и рецепты Nexo: порча результата равна **среднему** порче съедобных ингредиентов (по одному на слот). Несъедобные не учитываются, нет съедобных ингредиентов: результат свежий |

Когда плагин смотрит предметы (`inspect`): подбор, клик и перетаскивание в инвентаре, открытие контейнера, смена слота хотбара, вход игрока, попытка съесть, а также периодически (`settings.scan_interval`, по умолчанию 60 с) по инвентарям онлайн-игроков и открытому ими контейнеру. Игроки разнесены по тикам, не обрабатываются все в одном.

Какие инвентари трогаются: инвентарь игрока и ванильные контейнеры (блок-контейнеры, большой сундук, сущности с инвентарём: вагонетка, лодка с сундуком, осёл и т. п.). **Не трогаются** окна других плагинов, торговое окно и сетка крафта 2×2. Поэтому редактор и торговое окно Shopkeepers остаются «чистыми».

Какая еда **не портится** (в профилях по умолчанию её нет): золотые и зачарованные яблоки, золотая морковь, плод хоруса, сушёная ламинария, медовая бутылка, гнилая плоть, паучий глаз, ядовитый картофель, ведро молока (не еда).

---

## 2. Установка

1. Положите `Outlands-Food-0.1.0.jar` в `plugins/`. Скачать jar можно из артефакта `plugin-jar` последнего запуска GitHub Actions или собрать самому ([сборка](#build)).
2. Нужны Paper (или Purpur) **1.21.11** и **Java 21**. Nexo и Shopkeepers необязательны: плагин грузится и без них.
3. Запустите сервер. **Если `plugins/Outlands-Food/config.yml` нет**, плагин копирует из jar все файлы по умолчанию:

   ```
   plugins/Outlands-Food/
   ├── config.yml
   ├── stages.yml
   ├── rot_groups.yml
   ├── messages.yml
   └── profiles/   meat.yml  fish.yml  produce.yml  baked.yml  soups.yml
   ```

   Дальше файлы не перезаписываются никогда. Исключение: если `config.yml` уже есть, а `messages.yml` нет (сервер обновился с версии без него), копируется только `messages.yml`.
4. Права: `outlands-food.reload`, `.info`, `.set`, `.strip`, по умолчанию у `op` ([команды](#4-команды-и-права)).

### Как проверить, что всё загрузилось

В консоли (строки идут с префиксом `[Outlands-Food]`):

| Строка | Значит |
|---|---|
| `Nexo found: nexo: items are recognised` | Nexo найден, `nexo:` предметы распознаются |
| `Outlands-Food 0.1.0 enabled: 32 profiles, scan every 1200 ticks` | плагин включён; 32 профиля из конфигов по умолчанию; 1200 тиков = 60 с |
| `Nexo items loaded: configs checked again, N profiles` | Nexo загрузил предметы (и после каждого `/nexo reload`): конфиги прочитаны заново, `nexo:` id проверены по-настоящему |
| `profiles/meat.yml [beef]: ...` | проблема в конфиге: `файл [id записи]: что не так`. Уровень ERROR = запись не загружена, WARN = загружена, но проверьте |
| `N config error(s): the entries above were not loaded, everything else works` | итог по ошибкам |
| `Cannot load the configs, no food will spoil: ...` | загрузка конфигов упала целиком, плагин работает без профилей |
| `Rot item 'nexo:...' cannot be created yet, using minecraft:rotten_flesh instead.` | предмета гнилья нет, подмена ([Nexo](#5-nexo)) |
| `messages.yml lacks [...]: the shipped text is used` | в вашем `messages.yml` не хватает ключей |

Быстрая проверка в игре: возьмите хлеб, выполните `/outlands-food info` (профиль `bread`, стадия, процент). Если предмет не еда из профиля, будет «В руке не еда…».

---

## 3. Конфиги

Формат файлов один: YAML, UTF-8. Одинаковые ключи в одном файле считаются ошибкой (стандартный загрузчик молча оставил бы последний). Неизвестный ключ даёт warning (ловит опечатки).

| Файл | Что |
|---|---|
| `config.yml` | общие настройки и режим отладки |
| `stages.yml` | пресеты стадий: пороги, названия, множители, эффекты |
| `rot_groups.yml` | группы гнилья |
| `profiles/*.yml` | профили еды: любое количество файлов, читаются в порядке имён |
| `messages.yml` | тексты команд, ключи английские, тексты русские, MiniMessage |

### Форматы значений

| Что | Формат | Примеры |
|---|---|---|
| Длительность | число+единица `d` `h` `m` `s`, каждая единица один раз, в любом порядке, единица обязательна, больше нуля | `30m` `12h` `2d` `1h30m` `60s` |
| Процент | число с `%` или без, от 0 до 100, точность **0.1%** (больше одного знака после запятой округляется до десятых, предупреждение в консоль) | `8.3%` `8.3` `75` |
| Предмет | `minecraft:<id>` или `nexo:<id>` | `minecraft:bread` `nexo:pelmeni` |

### `config.yml`

```yaml
settings:
  batch: 30m            # rounding step for freshness batches (same batch = stackable)
  scan_interval: 60s    # how often online players' inventories are re-checked

debug:
  time_scale: 1.0       # TEST SERVERS ONLY: speeds up spoilage. Warns on startup if not 1.0
  log_level: info       # info | debug

shopkeepers:
  refuse_stages: [spoiled]   # shops do not take food of these stages; [] = any stage
```

| Ключ | Значение |
|---|---|
| `settings.batch` | шаг партии: чем меньше, тем точнее порча, но тем реже еда стакается. Профиль может переопределить своим `batch` |
| `settings.scan_interval` | как часто перепроверяются инвентари онлайн-игроков. Округляется вверх до целых тиков |
| `debug.time_scale` | ускорение времени, см. [тестовый режим](#7-ограничения-и-тестовый-режим) |
| `shopkeepers.refuse_stages` | id стадий (из `stages.yml`), еду которых магазин Shopkeepers **не принимает** в сделке, по умолчанию `spoiled`. Гниль, не успевшая превратиться в предмет, отказывается всегда, пока список не пуст. `[]` = брать любую. Id, которого нет ни в одном пресете, даёт предупреждение (для значения по умолчанию его нет). Подхватывается `reload` |
| `debug.log_level` | `debug` дополнительно пишет в консоль метки, смены стадий, пересчёт скорости и превращения в гниль (строки с `[debug]`) |

Плохое поле заменяется значением по умолчанию с ошибкой в логе, остальное читается. Нет `config.yml`: предупреждение и значения по умолчанию.

### `stages.yml`

```yaml
presets:
  default:
    - id: fresh
      until: 8.3%
      display: "<!italic><green>Свежее"
      food: 1.0
      saturation: 1.0
    # ... stale, old: см. файл
    - id: spoiled
      until: 100%
      display: "<!italic><red>Испорченное"
      food: 0.1
      saturation: 0.1
      effects:
        - type: hunger
          level: 1
          duration: 3m
          probability: 1.0
```

Полный файл со всеми четырьмя стадиями ставится при первом запуске.

| Поле стадии | Обязательное | Что |
|---|:-:|---|
| `id` | да | id стадии, уникален в пресете |
| `until` | да | стадия длится до этого процента срока годности. Пороги строго возрастают, последний = 100% |
| `display` | да | строка в lore, MiniMessage. `<!italic>` выключает курсив |
| `food`, `saturation` | да | множители базовой сытости и насыщения предмета. `nutrition = max(0, round(база × food))` |
| `effects` | нет | эффекты при поедании **добавляются** к собственным эффектам предмета (сырая курица, иглобрюх сохраняют свои). `type`: `hunger` или `minecraft:hunger`, `level: 1` = эффект I, `duration`, `probability` 0.0–1.0 (если не задан, 1.0; с 0 эффект отбрасывается) |

Тип эффекта проверяется по реестру игры: опечатка отклоняет **весь пресет**, а с ним все профили, которые на него ссылаются.

Свой пресет добавляется в тот же `presets:`:

```yaml
presets:
  long_lived:           # example: three stages, no hunger effect
    - id: fresh
      until: 50%
      display: "<!italic><green>Свежее"
      food: 1.0
      saturation: 1.0
    - id: old
      until: 90%
      display: "<!italic><gold>Старое"
      food: 0.5
      saturation: 0.5
    - id: spoiled
      until: 100%
      display: "<!italic><red>Испорченное"
      food: 0.1
      saturation: 0.1
```

> Плагин узнаёт свои строки в lore по **тексту названий стадий из текущего `stages.yml`**. Если переименовать `display` (изменить текст, не цвет), у уже выданных предметов старая строка останется в lore как чужая, а новая добавится. Меняйте тексты названий до выдачи еды игрокам. Старую строку плагин убрать уже не сможет (он её не узнаёт), только пересоздание предмета.

### `rot_groups.yml`

```yaml
groups:
  rotten_bowl:            # soups and stews -> "миска с гнильём"
    item: "nexo:rotten_bowl"
    empty_into: "minecraft:bowl"
    compostable: true
    compost_chance: 0.65
  rotten_produce:         # fruits and vegetables -> "гнилые плоды"
    item: "nexo:rotten_produce"
    compostable: true
    compost_chance: 0.65
  rotten_scraps:          # bread, baked goods, meat, fish -> "гнилушки"
    item: "nexo:rotten_scraps"
    compostable: true
    compost_chance: 0.65
```

| Поле | Обязательное | Что |
|---|:-:|---|
| `item` | да | предмет гнилья. Должен существовать (для `nexo:` см. [Nexo](#5-nexo)) |
| `empty_into` | нет | ПКМ: забрать 1 шт., выдать этот предмет |
| `compostable` | нет (по умолчанию `false`) | можно положить в компостер вручную |
| `compost_chance` | да, если `compostable: true` | шанс 0.0–1.0 поднять уровень компостера |

`compost_chance: 0.65` и сроки годности в профилях по умолчанию предложены ТЗ как исходные значения и могут меняться. Новую группу владелец добавляет сам в этот файл.

### `profiles/*.yml`

Схема записи (id профиля уникален во всех файлах):

```yaml
<profile_id>:
  items: ["minecraft:...", "nexo:..."]   # one item key belongs to ONE profile
  lifetime: 24h                          # fresh -> 100% spoiled
  stages: default                        # preset id from stages.yml
  rot: rotten_scraps                     # group id from rot_groups.yml
  batch: 30m                             # optional, overrides settings.batch
```

Профили по умолчанию (32 штуки) лежат в `profiles/` и разбиты по файлам, чтобы разные админы правили разные файлы без конфликтов в Git:

| Файл | Профили (срок годности) |
|---|---|
| `meat.yml` | сырое мясо (говядина, свинина, курица, баранина, кролик) 12 ч; жареное 24 ч |
| `fish.yml` | треска, лосось, тропическая рыба, иглобрюх 8 ч; жареные треска и лосось 16 ч |
| `produce.yml` | яблоко, морковь, свёкла 72 ч; картофель 96 ч; печёный картофель 24 ч; арбуз 12 ч; ягоды 36 ч |
| `baked.yml` | хлеб, пирог из тыквы, торт 24 ч; печенье 48 ч |
| `soups.yml` | грибной суп, кроличье рагу, свекольник, подозрительное рагу 12 ч |

Каждая запись поместилась в одну строку: `beef: { items: ["minecraft:beef"], lifetime: 12h, stages: default, rot: rotten_scraps }`.

Пример собственного файла `profiles/custom.yml` (id `nexo:pelmeni` условные, подставьте свои):

```yaml
# Own foods. Nexo ids are checked after Nexo has loaded its items.
pelmeni:
  items: ["nexo:pelmeni", "nexo:pelmeni_fried"]
  lifetime: 36h
  stages: default
  rot: rotten_bowl
  batch: 15m
```

Особенности:

- Предмет Nexo получает профиль только по **прямому** ключу `nexo:<id>`. Если профиля нет, он **не** портится как свой базовый материал (Nexo-предмет на основе `bread` не гниёт как хлеб).
- `minecraft:cake` (предмет) в ванильном 1.21 не имеет компонента еды: торт получает метку и строку в lore, но сытость не масштабируется (нечего масштабировать). Так же плагин не трогает отдельный компонент эффектов подозрительного рагу.
- Дубликат id профиля или ключа предмета в двух профилях: побеждает первый (файлы идут по именам, внутри файла по порядку), второй отклоняется с ошибкой, в которой назван владелец ключа.

### Проверки при загрузке

| Что не так | Результат |
|---|---|
| Пороги `until` не возрастают или последний не 100% | пресет не загружается |
| Профиль ссылается на несуществующий пресет или группу гнилья | профиль не загружается, в логе файл и id записи |
| Предмет в профиле или в группе гнилья не существует | запись не загружается |
| Нужная группа гнилья не загрузилась | не загружаются **все** профили этой группы |
| Нет `stages.yml` или `rot_groups.yml` | ошибка, профили не загрузятся |
| Нет папки `profiles/` | предупреждение, ни одна еда не портится |
| Невалидный YAML | файл не загружается |

Ошибка в одной записи другие записи не ломает.

### Что делает `/outlands-food reload`

- Заново читает **все** конфиги и `messages.yml`, перезапускает периодическую проверку с новым `scan_interval`, подхватывает новые `batch` и `time_scale`.
- Заменяет конфиг целиком. Профиль, который после правки не загрузился, с этого момента не обрабатывается (метка и строка в lore на уже выданных предметах остаются).
- **Не переписывает стаки, которые уже показывают свою стадию** (решение владельца). Если вы поменяли `food`/`saturation`/`effects`, предметы получат новые значения, когда сменят стадию (за жизнь предмета до 3 раз). То же для предметов в сундуках и у офлайн-игроков. Принудительного прохода по всем предметам нет. Не пытайтесь «обновить» предмет через `strip`: после него еда помечается заново как свежая.
- Результат: «Профилей: N, предупреждений: M» или, при ошибках, «ошибок: K, подробности в консоли».
- Выполнить может любой отправитель с правом, в том числе консоль.

---

## 4. Команды и права

Корень `/outlands-food`, **без алиасов**. Команды регистрируются через Brigadier API Paper. Права `outlands-food.<команда>`, по умолчанию `op`. Подкоманда, на которую у отправителя нет права, не показывается в автозаполнении и недоступна.

| Команда | Право | Действие |
|---|---|---|
| `reload` | `outlands-food.reload` | перечитать все конфиги ([что делает](#что-делает-outlands-food-reload)) |
| `info` | `outlands-food.info` | профиль, стадия, процент, `rate`, `anchor` предмета в руке |
| `set <stage\|percent>` | `outlands-food.set` | выставить порчу предмету в руке |
| `strip` | `outlands-food.strip` | снять с предмета в руке всё, что добавил плагин |

`info`, `set`, `strip` действуют на предмет в основной руке и работают только от игрока (из консоли: «команда действует на предмет в руке…»).

### `info`

- Еда с меткой: профиль, стадия, процент, `rate`, `anchor`.
- Еда без метки: профиль, первая стадия и пометка «метки нет: еда считается свежей, метка появится при первом осмотре». **Ничего не записывается.**
- Повреждённая метка: то же плюс «метка повреждена, при первом осмотре получит новую (свежую)».
- Метка более новой версии плагина: профиль и `data_version`, «прочитать нельзя».
- Не еда из профиля: «В руке не еда, которая портится».

### `set <stage|percent>`

- Аргумент: id стадии профиля предмета (= **начало** стадии, регистр не важен) или процент 0–100 (`8.3`, `8.3%`, допускается запятая, точность 0.1%). Id стадии главнее процента с таким же текстом.
- **Округление по партии вниз:** возраст округляется до партии профиля в сторону «старше». Реальный результат может быть старше запрошенного на величину до одной партии. В ответе плагин пишет фактический процент и запрошенное значение.
- **`set 100%`** разрешён: пишется метка гнили, а в гниль стак превращается **при ближайшем осмотре** (не позже `scan_interval`, либо при смене слота хотбара или ПКМ). До этого в lore видна старая строка.
- `set` перезаписывает и метку гнили: `set 0%` «оживляет» ещё не превращённый стак.
- Неверный аргумент: сообщение со списком стадий профиля.
- Автозаполнение `set <Tab>`: id стадий профиля предмета в руке, затем `0%`, `50%`, `100%`. Если в руке не еда, подсказок нет. У `reload`, `info`, `strip` аргументов нет.

### `strip`

Снимает все ключи PDC плагина, строку lore плагина, возвращает компоненты `food` и `consumable` прототипа. Собственный lore предмета сохраняется; если после снятия lore пуст, он сбрасывается. Работает на любом предмете с нашими ключами или строкой (не привязан к профилю). Если снимать нечего: «На предмете в руке нет данных Outlands-Food».

**Зачем:** «чистые» шаблоны для Shopkeepers. Плагин снова пометит еду в инвентаре игрока при следующем осмотре, поэтому снятый предмет нужно сразу положить в шаблон магазина (там его никто не трогает, см. [Shopkeepers](#6-shopkeepers)).

### Тексты (`messages.yml`)

Ключи: `reload.{success,with_errors}`, `info.{marked,unmarked,corrupt,unreadable,rotten_stage}`, `set.{done,done_rotten}`, `strip.{done,nothing}`, `errors.{no_permission,player_only,not_food,bad_argument}`. Формат MiniMessage; значение может быть строкой или списком строк. Слова в угловых скобках, не являющиеся цветами (`<profile>`, `<percent>`, `<stage>`), подставляет плагин: оставьте имена, перемещать и убирать можно. Ключ, которого нет в вашем файле, берётся из jar (предупреждение в логе). Тексты игроков и админов в подстановках не разбираются как MiniMessage.

```yaml
reload:
  success: "<green>Готово: профилей <white><profiles></white>, предупреждений <white><warnings></white>."
```

---

## 5. Nexo

Определение предмета: если Nexo установлен и `NexoItems.idFromItem(item)` не пуст, ключ `nexo:<id>`; иначе `minecraft:<материал>`. **Без fallback**: у Nexo-предмета без профиля базового материала нет.

| Ситуация | Поведение |
|---|---|
| Nexo не установлен | `nexo:` ключи в конфигах принимаются без проверки существования и ничему не соответствуют. Плагин грузится без классов Nexo |
| Nexo установлен | После `NexoItemsLoadedEvent` (и после каждого `/nexo reload`) конфиги читаются заново, `nexo:` id проверяются по реестру Nexo. Отсутствующий id в профиле = запись не загружена, ERROR в логе. Исключение: предмет гнилья (см. ниже), для него это WARNING |
| Базовые значения еды Nexo-предмета | с прототипа `NexoItems.itemFromId(id).build()`: значения самого предмета Nexo, не его базового материала. Если у прототипа нет компонента `food`, предмет метится, но сытость не трогается |

### Предметы гнилья

В `rot_groups.yml` по умолчанию стоят `nexo:rotten_bowl`, `nexo:rotten_produce`, `nexo:rotten_scraps`. **Эти предметы нужно создать в Nexo самому, несъедобными.** Id заглушки; можно поменять в `rot_groups.yml`.

> **Решение владельца (первый запуск).** Если предмета `nexo:rotten_*` нет в Nexo, это WARNING в логе (`rot_groups.yml [группа]`): группа и её профили остаются загруженными, а гнильё подменяется на `minecraft:rotten_flesh` (несъедобный, предупреждение один раз на ключ). Опечатка в **vanilla**-ключе (`minecraft:rotten_fleshh`) по-прежнему ERROR: группа и её профили не загружаются. Для теста с рабочими `empty_into` и компостером без предметов Nexo: в `rot_groups.yml` поставьте `item: "minecraft:rotten_flesh"`.
> Подмена не распознаётся как гниль группы: у `rotten_flesh`-подмены нет `empty_into` и компостирования; у `rotten_bowl` без предмета Nexo пропадает миска.

### Обновление предметов Nexo: НЕ ПРОВЕРЕНО

Неизвестно, перезаписывает ли механизм обновления предметов Nexo (`NexoItems.updateItem`, колбэки обновления) наши PDC, lore или компоненты еды при входе, подборе и `/nexo reload`. Документации по этому нет. Ожидаемое поведение:

- сотрёт только lore: плагин вернёт строку при ближайшем осмотре (ТЗ 5, шаг 6);
- сотрёт PDC: метка потеряна, еда начнёт портиться заново как свежая. **Это настоящая потеря**, тогда в этом разделе появится нужная настройка Nexo.

Проверка (на тестовом сервере, Nexo 1.28): положить в инвентарь размеченную Nexo-еду, `/nexo reload`, перезайти, `/outlands-food info`.

---

## 6. Shopkeepers

ТЗ 10, статус: **требует теста на живом сервере**. Сделано сейчас:

- Торговые окна и редактор Shopkeepers плагин **не трогает** (чужие GUI и окна торговли исключены, см. [раздел 1](#1-что-делает-плагин)).
- **Шаблоны сделок чистятся автоматически.** Причина: Shopkeepers отдаёт сравнение предметов ванильной торговле, а она требует точного совпадения всех компонентов шаблона. Шаблон с меткой (время партии, скорость, стадия в `custom_data`, строка lore) совпадает только с едой той же партии и стадии: яблоко 2,6% не принималось против шаблона 0,5%, хотя обе «Свежее». Теперь плагин снимает свои метки со всех предметов, которые хранит Shopkeepers (через `UpdateItemEvent`): при закрытии редактора магазина, если в шаблонах есть метка, и один раз при старте сервера (для старых шаблонов). В лог пишется «Shopkeepers: marks removed from N stored item(s)». Ручной `strip` для шаблонов больше не нужен.
- Команда `strip` остаётся для ручной очистки любого предмета.
- **Фильтр по стадиям** (`shopkeepers.refuse_stages`, по умолчанию `spoiled`): по событию сделки Shopkeepers плагин отменяет сделку, если игрок отдаёт еду отказываемой стадии, и пишет ему `shopkeepers.refused` из `messages.yml`. Стадия считается на момент сделки (не по метке в предмете). Проверяются предметы, которые отдаёт **игрок**; товар из сундука игрока-владельца не проверяется.
- Нужен `ShopkeepersAPI-2.28.1.jar` форка при сборке (путь в `build.gradle.kts`); на сервере плагин работает и без Shopkeepers.

**Тест-план владельца:**

1. Админский магазин продаёт чистый шаблон: покупатель получает еду, метка ставится при получении.
2. Скупка: принимает ли магазин еду с меткой против чистого шаблона.
3. Магазин игрока со стоком в сундуке из **разных партий**: видит ли он товар.
4. Принимается ли испорченная еда по цене свежей: **проверено ботом**, магазин отказывает на `spoiled`, берёт `fresh`, `stale`, `old` (см. `sk-test-stand/food-purpur/bot-food-trade.mjs`).

---

## 7. Ограничения и тестовый режим

### Известные ограничения

- Lore еды **внутри бандлов и шалкеров** обновляется только при взаимодействии с ними.
- Поставленный торт (блок) не отслеживается, портится только торт-предмет.
- Компостер через воронку не принимает предметы гнилья (только вручную, ПКМ).
- Еда в неоткрытых контейнерах без метки считается свежей в момент первого касания.
- Шанс Голода у испорченной еды сейчас 100% (ТЗ 19, решение не принято).
- Котелок и многоингредиентная готовка с нагревом (ТЗ 9.3) в Food не делаются, только публичный API ([`averageWithRollback`](#public-java-api)).
- Холодильники, копчение, соление, заморозка: в модели данных заложены (`rate`, `PreservationProvider`, ключ `frozen_age`), но не реализованы; `rate` всегда 1.0.
- Метка более новой версии плагина не перезаписывается: предмет игнорируется.
- Повреждённая метка пересоздаётся как свежая, возраст теряется.

### `debug.time_scale`

Ускорение времени **только для тестовых серверов**: `time_scale: 60.0` делает час порчи минутой. При значении не 1.0 плагин пишет предупреждение при старте и при каждом `reload`. Значение должно быть числом больше 0.

На боевом сервере менять нельзя: метка хранит время, уже умноженное на масштаб. После смены значения (в том числе возврата к 1.0) порча **всех** уже помеченных предметов сдвигается: метка «из будущего» читается как свежая еда, метка из прошлого как давно испорченная. Предметы, помеченные на тестовом сервере с другим масштабом, после смены масштаба заводите заново.

---

## 8. Чек-лист первого запуска

Плагин ещё не запускался на сервере (`runServer` в этой рабочей среде не запускался: EULA принимает владелец). Всё ниже написано по Paper API и javap, но не видело живого сервера. Порядок: тестовый сервер, `debug.time_scale` 30–60, Nexo 1.28 по возможности.

### Сценарии из ТЗ 17

- [ ] Хлеб из печи/крафта получает метку и стакается в пределах партии.
- [ ] Стадии сменяются, lore и сытость/насыщение соответствуют стадии.
- [ ] Испорченное накладывает Голод I на 3 минуты.
- [ ] На 100% стак превращается в гниль 1 к 1; миска с гнильём даёт миску; компостер работает.
- [ ] Еда в сундуке и у офлайн-игрока портится по времени.
- [ ] Сырое мясо на «старом» после жарки: «полежавшее» с той же относительной позицией.
- [ ] Печь не встаёт при сырье из разных партий.
- [ ] Nexo-еда: профиль работает, собственный lore сохраняется; Nexo-предмет без профиля не портится.
- [ ] GUI плагинов и окна Shopkeepers не затрагиваются.
- [ ] Автозаполнение и права команд.

### Не проверено на сервере (этапы 4–10)

Главное и рискованное, по убыванию важности:

| № | Что проверить | Если не так |
|---|---|---|
| 1 | **Поедание.** Реально ли значения стадии (сытость, насыщение, эффект) применяются при поедании | В `OutlandsFoodPlugin` константа `FOOD_LEVEL_FALLBACK = true` (только сытость и насыщение; эффекты работают только через компонент) |
| 2 | **Возможный дюп.** Поесть в момент смены стадии (`time_scale`), стак должен уменьшиться ровно на 1. Подмена предмета в `PlayerItemConsumeEvent.setItem` могла не уменьшать стак | заменить `setItem` в `ConsumeListener`: cancel + запись в живой стак |
| 3 | **Nexo и обновление предметов** ([раздел 5](#обновление-предметов-nexo-не-проверено)) | описать настройку Nexo |
| 4 | **Слот результата печи.** Стак из `FurnaceInventory.getResult()` живой, и игра сливает результат в него; печь не встаёт при разных партиях | печь снова встанет, как без исправления |
| 5 | Метки на живых стаках: `Inventory.getItem`, курсор, `getCurrentItem` отражают запись; помеченная при подборе еда стакается с помеченной той же партии | метки теряются, предметы не стакаются |
| 6 | `InventoryPolicy`: сундуки, большие сундуки, печи, вагонетки, лошади, шалкеры обрабатываются; GUI Shopkeepers и торговое окно **нет** | |
| 7 | Гниль: замена еды в каждом триггере (клик, курсор, подбор, рука при поедании); переполнение `addItem` внутри клика; `DENY` на ПКМ действительно останавливает поедание | |
| 8 | `unsetData(FOOD/CONSUMABLE)` делает `rotten_flesh` несъедобным; подмена стакается с обычным `rotten_flesh` | |
| 9 | Компостер: уровень поднимается (сразу до 8), эффект и звук, ваниль не забирает предмет ещё раз | |
| 10 | Печь, коптильня, плавильная печь, костёр: `getSource()` живой, метка источника сохраняется | остаток источника помечается при первом осмотре |
| 11 | Крафт: `PrepareItemCraftEvent.setResult` доходит до слота; shift-клик; результат предпросмотра и помеченный позже предмет стакаются | при сбоях удалить `CraftingListener.onCraft` |
| 12 | Стоимость: чтение PDC без клонирования `ItemMeta` на каждый стак; `NexoItems.idFromItem` на каждом осмотре; `PrepareItemCraftEvent` при каждом изменении сетки | замеры |
| 13 | Компоненты прототипа: `getDefaultData(CONSUMABLE)` для подозрительного рагу, иглобрюха, сырой курицы (собственные эффекты сохраняются); `getData(FOOD/CONSUMABLE)` на `ItemBuilder.build()` Nexo | |
| 14 | `strip`: компоненты прототипа реально убираются из «патча» ванильного стака (шаблон равен обычному предмету); `getData(LORE)` у предмета без lore пуст | для ванили использовать `resetData` |
| 15 | Команда: регистрация через `LifecycleEvents.COMMANDS` в `onEnable`; автозаполнение `set` (читает PDC предмета в руке, ожидается главный поток); `greedyString` принимает `%`; игрок с одним правом `info` видит только `info` | |
| 16 | `set 100%`: стак превращается в гниль, что видит игрок до этого | |
| 17 | `reload` из консоли и от игрока: задача проверки перезапущена, одна, `scan_interval` применяется | |
| 18 | `messages.yml` с битым YAML: все тексты берутся из jar; как MiniMessage выглядит в клиенте (`<stage>` имеет свой цвет, после него цвет задаётся заново) | |
| 19 | Сервис `ServicesManager`: получить `OutlandsFoodApi` из второго плагина | |
| 20 | `NexoItemsLoadedEvent` приходит в главном потоке (если нет, плагин переносит обработку сам); Nexo, загрузивший предметы до включения плагина, обработан | |

---

# For developers

Outlands-Food is written so that more than one person can work on it: English code and comments, plain names, changes via GitHub. The specification (in Russian, kept in the server workspace as `1claude-docs/Outlands-Food-plugin.md`) is the source of truth for behaviour; section numbers below ("spec 5.2") refer to it. Local working notes (`HANDOFF-food.md`) are git-ignored.

## Build

JDK 21 is required (the Gradle toolchain resolves it through the foojay plugin; the system `java` on some machines is older, so point `JAVA_HOME` at a JDK 21).

```bash
export JAVA_HOME="/path/to/jdk-21"   # needed only if the default java is not 21
./gradlew build                      # compile, test, build build/libs/Outlands-Food-<version>.jar
./gradlew test                       # tests only
```

| What | Version (see `build.gradle.kts`) |
|---|---|
| Paper API | `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT` (`compileOnly`) |
| Nexo API | `com.nexomc:nexo:1.28.0` from `https://repo.nexomc.com/releases/` (`compileOnly`, non-transitive) |
| Tests | JUnit `org.junit.jupiter:junit-jupiter:6.1.3` |
| Gradle plugins | `xyz.jpenilla.run-paper` 3.1.0, foojay toolchain resolver 1.0.0 |

`plugin.yml` gets the project version injected at `processResources`. The descriptor is a plain `plugin.yml` (not `paper-plugin.yml`); the `/outlands-food` command is registered in code through Paper's Brigadier lifecycle API, permissions are declared in `plugin.yml`.

## Tests

JUnit 5, no server needed: `YamlConfiguration` works without one, `Material` does not. Everything with a decision in it is kept free of Bukkit so it can be tested: `core` (`SpoilMath`, planners, PDC codec behind a `TagStore` interface), `config` (parsers, validation), `command` (argument parsing, completions, info, messages). Thin Bukkit glue (`listener`, parts of `service`) is covered by the manual checklist above.

`DefaultConfigsTest` loads the files shipped in `src/main/resources/` and checks every vanilla item id against the real `Material` constants by reflection.

## Local server

```bash
./gradlew runServer     # Paper 1.21.11 test server in run/ (git-ignored)
```

On the first start the server stops until `run/eula.txt` has `eula=true`. **Accepting the Minecraft EULA is a decision for the person running the server**; do not script it. For manual testing set `debug.time_scale` (see section 7) in `run/plugins/Outlands-Food/config.yml`.

## CI

`.github/workflows/build.yml` runs on every push, pull request and manually: Temurin 21, `./gradlew build`, then uploads the plugin jar (`plugin-jar`) and the test reports (`test-reports`, also on failure) as artifacts.

## Package layout

Root package `ru.outlands.food` (spec 15, with the layout as built):

```
ru.outlands.food
├── OutlandsFoodPlugin      wiring, config/messages load, reload, scan task, service registration
├── api/                    OutlandsFoodApi, InspectResult, StageInfo: the ONLY public surface
├── config/                 ConfigLoader, readers, DurationParser, PercentParser, item/effect checkers,
│   └── model/              Settings, StagePreset, Stage, StageEffect, RotGroup, Profile, ItemKey (no Bukkit)
├── core/                   SpoilMath, SpoilCurve, SpoilClock, PdcCodec, SpoilData, ItemIdentity, planners (no Bukkit)
├── service/                SpoilService (inspect), InspectPlanner, DisplayRenderer, FoodComponentApplier,
│                           RotService, CookingService, CraftingService, StripService, OutlandsFoodApiImpl
├── preservation/           PreservationProvider, ConstantPreservationProvider (always 1.0)
├── listener/               Tagging, Consume, Cooking, Crafting, RotInteraction, FoodLevelFallback
├── task/                   PeriodicScanTask, ScanSchedule
├── integration/            NexoSupport, NexoLoadedListener, NexoIdResolver (only these touch Nexo classes)
└── command/                FoodCommand (Brigadier), CommandActions, Messages, SetArgument, Completions, ...
```

Differences from the spec sketch: validation lives in the model constructors and the readers (no `validation` package); there is no `ShopkeepersHook` (nothing to hook yet, spec 10); `service` also holds the cooking, crafting and strip services.

Design rules worth knowing before changing code:

- **One clock.** `SpoilClock` is the one place where `debug.time_scale` is applied; every `now` given to `SpoilMath` comes from it.
- **Prototype, never the stack.** Base nutrition comes from the item's prototype (vanilla default or the Nexo item), so repeated writes never compound.
- **Round towards older.** Every new `anchor` is rounded down to the batch, never up.
- **Paper's Data Component API is experimental.** Food components are touched only in `FoodComponentApplier` (and `RotService.makeInedible`); lore is read and written through the `LORE` component, not `ItemMeta`.
- **Nexo isolation.** Only `NexoSupport`, `NexoLoadedListener` and `NexoItemKeyFactory` import Nexo classes, so the plugin loads on a server without Nexo.
- **Preservation.** Cold storage, smoking and salting will plug in through `PreservationProvider`; `rate` is already stored on every mark and `settle` keeps the age unchanged when it changes.

PDC keys (namespace of the plugin): `data_version` (int, 1), `profile`, `anchor` (long, epoch ms rounded to the batch), `rate` (double, 1.0), `shown_stage`; `frozen_age` is reserved and never written.

## Public Java API

`ru.outlands.food.api.OutlandsFoodApi` is the only integration point for other plugins (spec 13.2). Obtain it from Bukkit's `ServicesManager`; declare `softdepend: [Outlands-Food]` (or `depend`) in your `plugin.yml` so the service exists when your plugin enables. There is no Maven publication: compile against the built jar (`compileOnly(files("libs/Outlands-Food-0.1.0.jar"))`).

```java
RegisteredServiceProvider<OutlandsFoodApi> provider =
        getServer().getServicesManager().getRegistration(OutlandsFoodApi.class);
if (provider == null) {
    return; // Outlands-Food is not installed
}
OutlandsFoodApi food = provider.getProvider();

// A cooking station gives its result the freshness of the ingredients, rolled back one stage:
List<ItemStack> ingredients = List.of(beef, carrot);
ItemStack result = new ItemStack(Material.COOKED_BEEF);
boolean marked = food.averageWithRollback(ingredients, result); // false: not perishable, or average is already rotten
food.getProgress(result).ifPresent(p -> getLogger().info("result is at " + p / 10.0 + "%"));
```

The registered instance survives `/outlands-food reload`.

**Contract**

| Rule | Detail |
|---|---|
| Thread | main thread only |
| Progress | `int` **permille** of the lifetime: `0` fresh, `500` half way, `1000` and above rotten (8.3% = `83`). Stage thresholds use the same unit |
| Mutation | **in place**: methods that change an item change the stack you pass and return what happened, never a copy. Pass the live stack of the slot, or put it back yourself |
| Not food | `null`, empty or without a profile: queries return `false` / empty `Optional` / empty `OptionalInt`, mutators return `false`; nothing is touched or thrown. Only an invalid argument value throws `IllegalArgumentException` |
| Rate | new marks get the rate of "no particular place" (1.0 today); the plugin corrects a stack in a place with another rate at its next inspection without changing the age |
| Rounding | the age of every mark written is rounded to the profile's batch **towards older**: never fresher than requested, up to one batch older |

| Method | What it does |
|---|---|
| `boolean isPerishable(ItemStack)` | the item has a profile (read-only; rotten food is still perishable; a Nexo item without a profile is not) |
| `OptionalInt getProgress(ItemStack)` | current progress; unmarked food is `0`; empty if not perishable or the mark is of a newer plugin version. Read-only |
| `Optional<StageInfo> getStage(ItemStack)` | stage worked out from the progress (`id`, `index`, `startPermille`, `endPermille`); empty if not perishable, unreadable or already rotten. Read-only |
| `boolean setProgress(ItemStack, int permille)` | writes mark, lore line and food components; `0..1000` else `IllegalArgumentException`; `1000` writes a rotten mark, converted to rot by the plugin at its next inspection; overwrites an existing mark |
| `InspectResult inspect(ItemStack, Inventory place)` | what the plugin does on pickup or click: mark, rate correction, stage, lore and components. `IGNORED`, `UNCHANGED`, `CHANGED`, `ROTTEN`; **does not convert** rotten food (no slot to put the rot into) |
| `int averageProgress(List<ItemStack>)` | spec 9.2 average over perishable stacks, each counted once, rounded down; `0` if none. Read-only |
| `boolean applyCookRollback(ItemStack source, ItemStack result)` | spec 9.1: result gets the source's progress rolled back one stage, same relative position; marks an unmarked source; `false` and untouched result if source or result is not perishable or the source is rotten. No furnace-output merge |
| `boolean averageWithRollback(List<ItemStack>, ItemStack result)` | average followed by rollback (spec 9.3), the average read as a share of the **result's** lifetime and thresholds; `false` if the result is not perishable or the average is already `1000`+ |
| `boolean strip(ItemStack)` | removes our mark, lore line and stage components (back to the prototype); `false` if there was nothing |

## Contributing

One change per pull request, `./gradlew build` green before pushing (CI runs the same). Config files in `src/main/resources/` use English keys and comments; texts for players are Russian MiniMessage. If you add a config example to this README, make sure it loads: copy it into a plugin folder or a test and check that `ConfigLoader` reports no issues.
