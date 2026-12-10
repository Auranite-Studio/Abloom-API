# Руководство по репозиторию Abloom API

Этот файл описывает текущий код и правила работы со всем репозиторием. Источники: `src/main/java`, `src/main/resources`, настройки Gradle и [документация разработчика](docs/index_dev.html). При расхождении примеров из HTML с реализацией ориентируйтесь на код; известные различия перечислены ниже.

## Назначение и окружение

- Abloom API — библиотечный мод с элементальным уроном, накоплением резонанса, эффектами, оружием с несколькими стадиями атаки, сопротивлениями и API интеграции.
- Minecraft **1.21.1**, NeoForge **21.1.215**, Java toolchain **21**, Gradle Wrapper **8.10**, плагин `net.neoforged.moddev` **2.0.107**. Используйте API `net.neoforged.*`; Forge-примеры из HTML требуют адаптации.
- Mod ID: `abloom`; основной пакет: `com.auranite.abloom`; точка входа: `AbloomMod` с `@Mod("abloom")`.
- Текущая версия: `1.0.0-beta.40+1.21.1-neoforge`; она указана отдельно в `build.gradle` и `src/main/resources/META-INF/neoforge.mods.toml`. При изменении версии обновляйте оба места.
- Лицензия: GPLv3. Мод рассчитан на клиент и сервер.
- Исходники компилируются в UTF-8. В Java встречаются английские и русские комментарии, отступы различаются между файлами; сохраняйте стиль изменяемого участка.

## Карта проекта

Пути Java в таблице указаны относительно `src/main/java/com/auranite/abloom/`.

| Путь | Ответственность |
| --- | --- |
| `AbloomMod.java` | Регистрация, setup, сетевые обработчики, reload, вход игрока, обновление тегов, очередь серверных задач |
| `handler/ElementDamageHandler.java` | Публичный фасад API и NeoForge entry points; оставляет совместимые перегрузки с `ElementType` |
| `handler/ElementDamageProcessor.java`, `ElementDamageAttributes.java` | Координация event/direct путей, защита от повторного расчёта и атрибутные модификаторы |
| `handler/ElementTypeResolver.java`, `WeaponStageTracker.java` | Определение элемента по источнику/предмету/зачарованию и прогрессия стадий по паре атакующий–цель |
| `handler/ResonanceAccumulator.java`, `ResonanceHandler.java`, `PrismConversionHandler.java` | Очки и синхронизация накопления, пороговые эффекты, Windswept и конверсия Prism |
| `handler/CriticalHitCalculator.java`, `CritResult.java`, `ElementDamageDisplay.java` | Обычные/резонансные криты, результат крита, цвета чисел урона и status/damage packets |
| `util/IElementalType.java`, `util/ElementType.java` | Общий интерфейс, 14 встроенных элементов, пользовательские типы и поиск по имени/типу урона |
| `util/DamageModificationManager.java` | Callback API для модификации урона другими модами |
| `util/ElementResistanceManager.java`, `registries/ElementResistanceRegistry.java` | Базовые сопротивления существ, теги и их кеши |
| `registries/` | Реестры оружия, снарядов, брони и пользовательских элементов; разделение Java-регистраций и данных датапаков |
| `datapack/` | JSON-модели, providers и `AbloomDataReloadListener` |
| `component/` | Элементальные свойства отдельных `ItemStack` через `DataComponents.CUSTOM_DATA` |
| `init/` | NeoForge DeferredRegister для предметов, эффектов, атрибутов, вкладки и attachments; стандартные снаряды |
| `effect/` | Реализации эффектов и их модификаторов атрибутов |
| `network/` | `CustomPacketPayload`, кодеки, синхронизация данных/эффектов/накопления и клиентские хранилища |
| `client/`, `util/EffectRenderUtil.java` | Частицы чисел урона, тексты, иконки эффектов и проценты накопления над существами |
| `handler/ElementalTooltipHandler.java` | Подсказки оружия, стадий, критов, частоты и сопротивлений брони |
| `mixins/PlayerMixin.java` | Отключение ванильного критического удара по `fallDistance` в `Player.attack` |

Ресурсы находятся в `src/main/resources/`: `data/abloom/` содержит определения урона, оружия, брони и тегов, `assets/abloom/` — модели, текстуры эффектов и переводы `en_us.json`/`ru_ru.json`. Четырнадцать предметов `abloom:<element>_stick` зарегистрированы как обычные `Item`; их боевые свойства задаются JSON.

`docs/index.html` и `docs/index_dev.html` — статические HTML-страницы. Workflow `.github/workflows/wiki_page.yml` публикует каталог `docs` в GitHub Pages при push в ветку `1.21.1` или ручном запуске; Java-сборку он не проверяет.

## Сборка и проверка изменений

В корне есть `gradlew`, `gradlew.bat` и `gradle/wrapper/gradle-wrapper.jar`/`.properties`. Используйте wrapper из корня:

```powershell
.\gradlew.bat --version
.\gradlew.bat test
.\gradlew.bat compileJava
.\gradlew.bat build
.\gradlew.bat runClient
.\gradlew.bat runServer
```

- На Unix-подобных системах используйте `./gradlew`; в PowerShell — `./gradlew.bat`. Gradle запускается wrapper-версией 8.10; компиляции нужен Java toolchain 21. `settings.gradle` подключает Foojay resolver, JVM запуска Gradle и Java toolchain проекта могут различаться.
- Артефакты сборки: `build/libs/`; локальное игровое окружение: `run/`. Не редактируйте результаты сборки и кеши вместо исходников.
- `build.gradle` подключает JUnit Jupiter 5 и включает `useJUnitPlatform()` и NeoForge `unitTest` для `mods.mcreator`. Unit-тесты находятся в `src/test/java`; сейчас они проверяют резисты компонентов, парсинг моделей данных, крит-роллы, клиентское хранилище накопления, реестры, callback-приоритеты и поиск элементов. Запускайте `./gradlew.bat test` в PowerShell или `./gradlew test` в Unix shell; отдельная настройка GameTest, линтер и formatter не объявлены. Успешный `test`/`build` сам по себе не подтверждает боевые механики.
- Для Java-изменений выполняйте подходящую компиляцию/сборку. Для изменений только документации достаточно проверки ссылок, примеров и `git diff --check`.
- Механики проверяйте в игре: обычный удар, достижение 100 очков, сопротивление/слабость и броня, стадии с паузой между ударами, обычный/мультикрит, DoT, Windswept, Prism и пользовательский элемент. Для изменений данных отдельно проверяйте `/reload`, удаление override и вход клиента на сервер.
- При изменениях общих классов проверяйте выделенный сервер: успешный запуск клиента не выявляет все обращения к клиентским классам на сервере.

## Инициализация, reload и состояние

1. Конструктор `AbloomMod` регистрирует DeferredRegister, конфиги, сетевые payloads и lifecycle listeners. Клиентский обработчик рендера подключается только на клиентской стороне.
2. `FMLCommonSetupEvent.enqueueWork` первоначально загружает ресурсы установленных модов в порядке **custom elements → weapons → armor**. Providers ищут соответствующие `data/<modid>/<directory>/` в ресурсах каждого мода.
3. Через `AddReloadListenerEvent` подключается `AbloomDataReloadListener`, основанный на каталоге `elemental_types`. На серверном resource reload (включая `/reload`) он обновляет определения custom-элементов, затем оружие и броню из активного `ResourceManager`.
4. Клиентский resource reload не изменяет общие static-реестры integrated server. После серверного reload `SyncAbloomDataMessage` хранит активный snapshot и рассылается подключённым игрокам; новый игрок получает его через `PlayerLoggedInEvent`. На клиенте данные применяются в порядке **custom elements → weapons → armor**.
5. `TagsUpdatedEvent` и загрузка серверного мира вызывают `ElementResistanceRegistry.init(...)`: очищаются tag-derived значения и маркеры ленивой загрузки, затем теги перечитываются. Программные регистрации сопротивлений сущностей сохраняются.

Сервер и клиент интегрированного мира используют общие static-реестры. Сохраняйте проверку `SidedThreadGroups.SERVER`, порядок применения категорий и раздельную очистку datapack-данных и Java-регистраций.

Оружие, броня и custom elements хранят datapack-данные отдельно от Java/API-регистраций; активное значение датапака имеет приоритет над Java-значением. `clearDatapackRegistrations()` и `clearDatapackElements()` предназначены для reload; полные `clear()`/`clearAll()` удаляют также регистрации из кода. Перед накладкой активных weapon overrides provider заново загружает mod-resource определения, чтобы пустой или изменённый world datapack не стирал встроенные weapon registrations. Не заменяйте reload-очистку полным `clear()`.

Очки резонанса хранятся на `LivingEntity` в attachment `ELEMENT_ACCUMULATOR` как `Map<IElementalType, Integer>`. Элемент снаряда хранится в `PROJECTILE_ELEMENT`; эти attachments объявлены без сериализации на диск. Тип Prism атакующего записывается в persistent data под ключом `Abloom_AttackerPrismType`.

## Типы элементов и резонанс

Используйте `IElementalType` в новом общем API. Его реализуют enum `ElementType` и record `ElementType.CustomElementType`. Пользовательский тип нельзя приводить к enum или включать в enum-switch без проверки `isCustom()`.

- `IElementalType.byName(...)` и `byDamageTypeId(...)` возвращают `Optional` и поддерживают оба вида элементов; `ElementType.safeValueOf(...)`/`IElementalType.fromName(...)` работают только со встроенными.
- Для custom-элемента предпочитайте полный ID, например `IElementalType.byName("yourmod:void")`. Внутренний ключ строится `ElementType.customTypeKey(...)`, кодирует namespace и path, поэтому одинаковые пути из разных namespace различаются; короткий alias возвращает пустой результат при неоднозначности.
- `CustomElementType.equals/hashCode` используют имя, чтобы ключи оставались сопоставимы после reload. Не сравнивайте пользовательские типы через `==`.
- Встроенные damage types имеют ID `abloom:<element>_dmg`, например `abloom:fire_dmg`; `getFullDamageTypeId()` использует namespace `abloom`. Сгенерированный custom damage type namespaced: `<namespace>:<path>_dmg`. Отображаемые цвета встроенных элементов задаются в `ElementDamageDisplay`, цвета custom-элементов берутся из их данных.

Порог резонанса — **100 очков**. При его достижении удар получает множитель резонанса, цель — эффект, накопление этого элемента сбрасывается. Это изменение урона текущего удара; отдельная сущность взрыва не создаётся.

| Элемент | Эффект на цели | Длительность, тики | Базовый множитель резонанса |
| --- | --- | --- | --- |
| `FIRE` | `burn` | 240 | 2.00 |
| `PHYSICAL` | `rupture` | 240 | 2.25 |
| `WIND` | `windswept` | 300 | 2.50 |
| `EARTH` | `stun` | 80 | 2.00 |
| `WATER` | `wetness` | 300 | 2.50 |
| `ICE` | `freeze` | 280 | 2.00 |
| `ELECTRIC` | `shock` | 280 | 2.25 |
| `ENERGY` | `overload` | 280 | 2.25 |
| `NATURAL` | `bloom` | 240 | 2.25 |
| `QUANTUM` | `break` | 80 | 2.00 |
| `ETHER` | `corruption` | 240 | 2.00 |
| `LIGHT` | `dispersion` | 300 | 2.25 |
| `SHADOW` | `eclipse` | 280 | 2.25 |
| `PRISMATIC` | Конверсия; `prism` на атакующем | 800 | Обычного накопления нет |

Одна секунда соответствует 20 тикам. Для обычной обработки неактивное накопление элемента сбрасывается через 300 тиков без урона этим элементом; проверка выполняется раз в 20 серверных тиков. `setThreshold(...)` оставлен в API, но бросает `UnsupportedOperationException`: порог является compile-time константой, также используемой клиентским отображением. При завершении сервера transient cooldown/state кэши сбрасываются; stage tracker дополнительно удаляет записи без доступа дольше 600 тиков.

Особые взаимодействия обычных атак:

- `WETNESS` повышает накопление на `50% × (amplifier + 1)`.
- `WINDSWEPT` позволяет следующему урону другого элемента вызвать shattered resonance без обычного накопления, с cooldown 100 тиков и половинной длительностью эффекта.
- `LIGHT` увеличивает Dispersion до трёх уровней (`amplifier` 0–2); каждый даёт `+0.15 INCOMING_DMG`. Атакующий получает `reflection_buff` на 900 тиков с `+0.10` buildup за уровень. Повторное применение обновляет длительности.
- Чистый `PRISMATIC` игнорирует сопротивления и не накапливает резонанс. При ударе по цели с активным резонансом атакующий получает Prism и конверсию в этот элемент. Конвертированный урон также не накапливает резонанс. Тип сохраняется для последующих целей; удар по цели с резонансом обновляет длительность Prism и при необходимости меняет тип. Проверяются также custom-эффекты; custom с `base_element: "PRISMATIC"` использует ту же механику.

## Обработка урона и интеграции

Обычный путь: `LivingDamageEvent.Pre` → `processDamageWithPriority(...)` → callbacks с приоритетом `> 0` → `ElementDamageProcessor.processLivingHurt(...)` → callbacks с приоритетом `<= 0` → `event.setNewDamage(...)`. `ElementDamageHandler` теперь фасад: расчёт делегирован package-private классам в `handler/`.

- NeoForge-listener имеет `EventPriority.LOW`. Числа callback API — отдельная система: `HIGHEST=300`, `HIGH=200`, `NORMAL=0`, `LOW=-100`, `LOWEST=-300`.
- Регистрируйте callback через `DamageModificationManager.registerModifier(...)`; сортировка идёт по убыванию, при равенстве сохраняется FIFO. `@DamagePriority` — устаревшая метаинформация, она не управляет исполнением.
- В callback `baseDamage` всегда исходный урон события, `currentDamage` — текущее значение после предыдущих callback/изменений NeoForge. Оба значения передаются как callback-ам до Abloom, так и callback-ам после него; меняя урон, основывайтесь на `currentDamage`.
- `ElementDamageProcessor` владеет `ThreadLocal`-защитой от повторного элементального расчёта при вложенном `hurt(...)`. Восстанавливайте предыдущее состояние через `finally`; следующий независимый DoT должен обрабатываться самостоятельно.

Элемент источника определяется по снаряду, custom override типа урона, стадиям/компоненту/регистрации оружия и затем damage type/ванильному соответствию. Неизвестный ванильный тип получает `PHYSICAL`. После выбора стадии проверяются зачарования основной и второй руки: `ENCHANTMENT_ELEMENT_MAP` переопределяет элемент, сохраняя прогрессию стадий. Встроенные соответствия: `minecraft:fire_aspect` и `minecraft:flame` → `FIRE`; другие моды могут дополнять публичную concurrent map.

Для event-пути текущая формула накопления (с учётом промежуточных округлений и clamp) выглядит так:

```text
R = clamp(tagResistance + target.elementResistMod + target.allResistMod
          + clamp(sum(armor component + armor registry), -0.99, 0.99)
          - attacker.elementResShred - attacker.allResShred, -0.99, 0.99)
B = attacker.elementDmgBonus + attacker.dmgBonus
D = currentDamage × stageDamageMultiplier × (1 - R)
    × (1 + target.incomingDmg) × (1 + B)  [с промежуточными нижними пределами в коде]
resonanceMultiplier = baseElementMultiplier + totalResonanceFrequency × 0.01
effectiveAccum = weaponOrProjectileAccum × (1 + attacker.buildup)
                 × (1 + 0.5 × (wetnessAmplifier + 1))  [множитель Wetness только при эффекте]
points = round(round((int)baseAccumulation + effectiveAccum) × max(0.001, 1 - R))
```

`baseAccumulation` по умолчанию 0. Event-путь применяет Wetness и buildup к накоплению оружия/снаряда, затем добавляет целую часть `baseAccumulation`, округляет и применяет `R`. Сопротивление уменьшает и урон, и накопление; сумма сопротивлений брони отдельно ограничивается `[-0.99, 0.99]`. Для каждого слота складываются сопротивление `ItemStack` и значение актуального `ArmorResistanceRegistry`. Урон до резонансного множителя получает сопротивление, `INCOMING_DMG` цели и бонус урона атакующего; код применяет промежуточные нижние пределы (`0.001` для сопротивления/входящего модификатора, затем `0` для бонуса атакующего). Pure `PRISMATIC` в event-пути игнорирует сопротивления и пропускает обычное накопление. `ElementResistanceManager.calculateReducedDamage(...)` и `calculateAccumulationPoints(...)` учитывают только базовый уровень сопротивления, а не полную формулу.

На пороговом ударе применяется множитель резонанса и крит из `RESONANCE_CRIT_CHANCE`/`RESONANCE_CRIT_DMG`; крит-статы оружия туда не переносятся. На обычном ударе складываются обычные атрибуты и crit-данные оружия/компонента. `CriticalHitCalculator` ограничивает шанс `[0, 2]`, бонус крит-урона `[0, 10]`; крит даёт `damage × (1 + critDamage)`, а при шансе выше 1 избыток становится вероятностью удвоить результат. Например, при 150% шанса крит гарантирован и с вероятностью 50% удваивается ещё раз; при 200% удвоение гарантировано. В числах урона используются `!!`/`!!!`. В `triggerShatteredResonanceExplosion(...)` уже рассчитывается resonance crit; event-ветка Windswept затем вызывает crit calculator ещё раз — учитывайте это при изменении shattered-пути.

Отдельный публичный путь `dealElementDamage(...)` вызывает прямой расчёт в `ElementDamageProcessor`, затем `hurt(...)` под защитой от повторного расчёта. Он используется эффектами DoT и отличается от event-пути: не применяет weapon stages, Prism conversion или Windswept-ветку, не использует buildup-атрибут, зато применяет Wetness к сумме base + переданные accumulation points. Прямой путь исторически берёт `RESIST_MOD` с атакующего, тогда как event-путь — с цели. Для custom type при создании `DamageSource` пока используется `abloom:physical_dmg`. Проверяйте эти пути отдельно; `applyElementalDamageInstant(...)` вызывает прямой путь.

Основной API: `dealElementDamage`, `addElementPoints`, `getElementPoints`, `resetElementPoints`, `resetAllElementPoints`, `getAccumulationProgress`, `triggerShatteredResonanceExplosion`. `addElementPoints(...)` добавляет очки с базовым сопротивлением, отмечает время последнего урона и синхронизирует состояние, но сам не запускает пороговый эффект. `resetAllElementPoints(...)` по-прежнему сбрасывает только встроенные элементы. Сохраняйте имеющиеся перегрузки с `ElementType`: они поддерживают бинарную совместимость интеграций, тогда как новые вызовы принимают `IElementalType`.

## Атрибуты и эффекты

`AbloomModAttributes` регистрирует syncable-атрибуты и добавляет их типам сущностей через `EntityAttributeModificationEvent`. Все перечисленные значения по умолчанию равны 0; ID имеют namespace `abloom` и имя в нижнем регистре.

| Атрибуты | Диапазон | Назначение |
| --- | --- | --- |
| `CRIT_CHANCE`, `RESONANCE_CRIT_CHANCE` | -2…2 | Шанс обычного/резонансного крита |
| `CRIT_DMG`, `RESONANCE_CRIT_DMG` | -10…10 | Дополнительный урон обычного/резонансного крита |
| `RESONANCE_ACCUMULATION_BUILDUP` | -1…1 | Множитель накопления `1 + value` |
| `RESONANCE_FREQUENCY_BONUS` | -500…500 | Прибавка к частоте оружия; единица даёт +0.01 к множителю резонанса |
| `<ELEMENT>_DMG_BONUS`, `DMG_BONUS` | -1…1 | Элементальный и общий бонус исходящего урона |
| `<ELEMENT>_RESIST_MOD`, `ALL_RESIST_MOD` | -1…1 | Элементальное и общее изменение сопротивления |
| `<ELEMENT>_RES_SHRED`, `ALL_RES_SHRED` | 0…1 | Снижение сопротивления цели со стороны атакующего |
| `INCOMING_DMG` | -1…1 | Изменение входящего урона на цели |

Персональные группы `<ELEMENT>_*` зарегистрированы для 13 элементов, без `PRISMATIC`. Custom-элементы используют атрибуты своего `base_element` либо ищут `<namespace>:<path>_<suffix>`; JSON сам не регистрирует новые Minecraft-атрибуты.

`AbloomModEffects` содержит **21 игровой эффект** и **14** отдельных `PlaceholderResonanceEffect` для иконок. Основные эффекты из документации реализованы через классы `effect/`:

- `burn`: поджигает цель; при воде/дожде/замерзании использует отдельный FIRE-урон. `freeze`: увеличивает `ticksFrozen`, после полного замерзания наносит ICE-урон раз в 20 тиков.
- `stun`: уменьшает скорость движения, атаку, скорость атаки и прыжок через ванильные атрибуты. `shock`: `-40%` скорости атаки и `-0.4 DMG_BONUS` на первом уровне.
- `rupture`: `-20%` базовой брони; `break`: `-100%` полной брони. `overload`: `-10%` базового max health и `+0.4 INCOMING_DMG`.
- `bloom`: `-0.35 NATURAL_RESIST_MOD`, `-0.15 PHYSICAL_RESIST_MOD` и NATURAL DoT; `corruption`: `-0.20 ALL_RESIST_MOD` и ETHER DoT.
- `eclipse`: `-10%` базового max health и `-15%` базовой брони. `critical_gain`: `+0.4 CRIT_DMG`; `suppression`: `-0.3 CRIT_DMG`; `reinforcement`: `+6` брони.
- `resonance_gain`: `+60` частоты и `+0.2` buildup. `reflection_buff`, `dispersion`, `wetness`, `windswept`, `prism` участвуют во взаимодействиях выше.
- `bleeding`: `-25%` базовой скорости и PHYSICAL-урон, когда цель не на земле и имеет больше 1 HP; условие шире одного только прыжка. `taunt`: привлечение враждебных/нейтральных мобов через `TauntTargetGoal`, добавляемый при входе моба в мир.

В модификаторах `MobEffect` величина обычно масштабируется как `amplifier + 1`; `amplifier=0` означает первый уровень. При изменении эффекта проверяйте используемую `AttributeModifier.Operation`, а не только численное значение.

## Оружие, компоненты, броня и снаряды

- Для Java-регистрации оружия есть `registerWeapon(Item, ...)`, `registerBuiltinWeapon(ResourceLocation, ...)`, `registerBuiltinWeaponWithStage(...)`; для брони — `ArmorResistanceRegistry.registerArmor(...)`.
- До шести стадий: в Java индексы **0–5**, в JSON-объекте и UI **1–6**. Стадия задаёт элемент, накопление и долю урона (`0.2` = 20%, по умолчанию `1.0`). Crit chance, crit damage и частота общие для оружия.
- Прогрессия хранится в `WeaponStageTracker` по паре **атакующий–цель**, а не в `ItemStack`. Cooldown сброса равен `(1 / attackSpeed + 1.5) × 20` тиков, fallback attack speed — 1.6; записи без доступа очищаются после 600 тиков, lifecycle cleanup также удаляет пары с ушедшей/умершей сущностью. При истёкшем cooldown текущий и следующий удар используют стадию 0. `ElementalWeaponRegistry.getCurrentStage(...)` просто возвращает первую стадию и не отражает прогрессию.
- `base_element` оружия нужен для базового определения и подсказки; при атаке стадией сопротивление считается по фактически выбранному элементу после overrides/конверсии.
- `ElementalWeaponComponent` использует ключи `element_type`, `accum_points`, `crit_chance`, `crit_damage`, `resonance_frequency`. `ElementalResistanceComponent` хранит map `elemental_resistance_bonus` в `CUSTOM_DATA`; значения ограничиваются `[-0.99, 0.99]`.
- `ElementalWeaponUtils` суммирует crit/frequency из реестра и компонента. `ElementDamageHandler.getEffectiveElementType(...)` также проверяет зачарования. Для проверки реальной регистрации используйте `isElemental`/`hasWeaponData`/`getRegisteredElementType`: некоторые getters возвращают `PHYSICAL` как fallback даже для незарегистрированных предметов.
- `ElementalProjectileRegistry` поддерживает регистрацию по `EntityType` и классу, attachments и helpers создания/запуска. Наследование элемента включено по умолчанию, но применяется в `applyElementToProjectile(...)`/helpers; для собственного пути создания снаряда вызывайте соответствующий API.
- Стандартные соответствия снарядов находятся в `AbloomModElementalProjectiles.registerAll()`: например, fireball → FIRE, dragon fireball/wither skull → QUANTUM, trident → WATER, snowball → ICE. ARROW в этом списке не зарегистрирован.

## Формат датапаков

Корень устанавливаемого датапака должен содержать `pack.mcmeta` и `data/`. Для конфигурации в ресурсах мода используйте его namespace. Основные пути:

```text
data/<namespace>/elemental_types/<name>.json
data/<namespace>/elemental_weapons/<name>.json
data/<namespace>/armor_resistances/<name>.json
data/abloom/tags/entity_type/element_resistance/<element>/resistance.json
data/abloom/tags/entity_type/element_resistance/<element>/weakness.json
data/<namespace>/damage_type/<name>.json
```

Пример оружия с двумя стадиями по формату `docs/index_dev.html`:

```json
{
  "item": "abloom:fire_stick",
  "base_element": "FIRE",
  "crit_chance": 0.5,
  "crit_damage": 1.0,
  "resonance_frequency": 125,
  "stages": {
    "1": { "element": "PHYSICAL", "accumulation_multiplier": 10.0, "damage_multiplier": 0.2 },
    "2": { "element": "FIRE", "accumulation_multiplier": 35.0, "damage_multiplier": 1.0 }
  }
}
```

`stages` поддерживает объект и массив. Номера объекта должны идти подряд с 1: при пропуске стадии парсер оставляет только непрерывную последовательность от 1. Без стадий задайте корневой `accumulation_multiplier`; для стадий задавайте `accumulation_multiplier` внутри каждой стадии. Парсер использует defaults `base_element=PHYSICAL`, корневой `accumulation_multiplier=1`, crit/frequency=0; у стадий defaults — PHYSICAL/1/1. В object-формате `base_element`, `crit_chance` и `crit_damage` поддерживаются также внутри `stages`; вложенные crit-значения используются только если оба корневых значения равны 0. Записывайте общие поля в корне. Встроенные элементы пишите в верхнем регистре, особенно `stages[].element`.

Пример брони: `{"item":"minecraft:leather_helmet","resistances":{"ELECTRIC":0.02,"ICE":0.01}}`. Сопротивления кусочков брони складываются. Теги существ используют `{"replace":false,"values":["minecraft:blaze"]}`: сопротивление даёт `+0.5`, слабость `-0.5`. У custom element имя каталога тега берётся из `element_id` path (без namespace/internal registry key). `ElementResistanceManager` также имеет уровень `IMMUNE=1.0` для программной регистрации; в основной формуле итог ограничивается 0.99. Списки встроенных мобов проверяйте по JSON тегов, а не только таблице README.

Пример пользовательского элемента:

```json
{
  "element_id": "yourmod:blue_fire",
  "override_damage_types": ["yourmod:blue_fire_damage"],
  "color": "0x4488FF",
  "element_translation_key": "element.yourmod.blue_fire",
  "resonance_translation_key": "resonance.yourmod.blue_fire",
  "base_element": "FIRE",
  "can_resonance_accumulation": true,
  "resonance_dmg_multiplier": 1.5,
  "resonance_effect": {
    "effect": "abloom:burn",
    "config": { "duration": 240, "amplifier": 0 }
  },
  "resonance_display_effect": "abloom:fire_resonance"
}
```

- Обязателен `element_id`. Цвет принимает десятичное число или строку `0xRRGGBB`, default — белый. `can_resonance_accumulation` по умолчанию `true`.
- `base_element` используется в атрибутах custom-элемента и как default для резонансного множителя. Без явного `resonance_dmg_multiplier` используется множитель встроенного base element либо `1.0`, если подходящего встроенного base нет. Явное значение имеет приоритет.
- Если задан `resonance_effect`, обязательны существующий ID эффекта и `config` с `duration > 0`, `amplifier >= 0`. JSON не создаёт новый `MobEffect`; его должен зарегистрировать соответствующий мод. `can_resonance_accumulation=false` не запрещает набирать очки: флаг проверяется при применении custom threshold/shattered resonance. Для threshold points всё равно сбрасываются.
- `override_damage_types` сопоставляет namespaced ID входящего damage type с элементом. Сгенерированный ID самого custom-элемента — `<namespace>:<path>_dmg`; описание custom-элемента само не создаёт запись Minecraft damage type.
- Иконка выбирается среди уже зарегистрированных эффектов: built-in auto-generated resonance effect; у custom — явный `resonance_display_effect`, затем auto-generated `<namespace>:<path>_resonance`, затем эффект из `resonance_effect`, иначе цветной квадрат. Новые `MobEffect` динамически не регистрируются.
- Для собственных текстов используйте translation keys и добавляйте их в ресурсы языка своего мода. Установленный датапак проверяйте в каталоге мира `datapacks/`, через `/reload` и сообщения providers в логах.

## Клиент и сеть

- Авторитетное боевое состояние находится на сервере. Сеть использует NeoForge `CustomPacketPayload`, `Type` и `StreamCodec`; обработчики применяют данные через `context.enqueueWork(...)`. `SyncAbloomDataMessage` синхронизирует активные JSON-определения custom elements/weapons/armor при reload и входе игрока; клиент регистрирует их в локальных реестрах в серверном порядке приоритета.
- `SpawnDamageNumberPacket`/`SpawnStatusTextPacket` отправляются отслеживающим игрокам, `SyncEntityEffectsMessage`/`SyncResonanceAccumulationMessage` — также самой сущности-игроку; данные отправляются и при начале tracking. Пустые списки/карты очищают клиентское состояние.
- Клиент читает `ClientEntityEffectsStorage` и `ClientResonanceAccumulationStorage`. Рендер проходит через `ClientEventHandler`, `EffectRenderUtil`, `ResonanceDisplayUtil`; числа и тексты — через `DamageNumbers` → `DamageNumbersHandler` → `DamageNumbersImpl`/`TextParticle`.
- `AbloomConfig` регистрирует CLIENT и SERVER spec; SERVER сейчас пуст. Клиентские настройки управляют масштабом, сдвигами, видимостью, миганием, дистанциями, числами и текстами. Значения по умолчанию: обе текстовые индикации включены, радиус чисел 48, дистанция иконок 64, собственные эффекты скрыты.
- На стороне сервера для текста используйте `ElementDamageHandler.spawnStatusText(...)` с `Component.translatable(...)`; клиентский `DamageNumbers.getHandler()` доступен после client setup.
- При изменении пакетов синхронно обновляйте кодек и обработчик. Сохраняйте проверки размеров входящих данных: до 256 эффектов/элементов, для snapshot датапаков — до 2048 ресурсов на группу, 16384 символов JSON на ресурс и ограничения суммарного объёма.

## Известные расхождения документации и особенности кода

Это ориентиры для анализа и проверки изменений, а не указание исправлять всю механику в несвязанной задаче.

1. HTML упоминает 16/20 эффектов и 14 персональных групп атрибутов. В текущих регистрациях 21 игровой эффект, 14 эффектов иконок и 13 персональных элементальных групп. `PRISMATIC_*` из HTML не объявлены.
2. Утверждение HTML «резонанс не может критовать» верно только для настроек по умолчанию. Есть независимые `RESONANCE_CRIT_CHANCE`/`RESONANCE_CRIT_DMG`; обычные crit-данные оружия на threshold hit не переносятся. В shattered helper крит резонанса уже считается внутри, а event-путь Windswept затем вызывает его ещё раз.
3. Direct `dealElementDamage(...)` берёт `RESIST_MOD` с атакующего, тогда как event-путь — с цели. Direct-путь не применяет buildup, стадии, Prism conversion и Windswept-ветку; Wetness применяется к сумме base + accumulation, а не только к accumulation. Для custom damage source direct-путь использует `abloom:physical_dmg`. Проверяйте оба пути отдельно при изменении общей формулы.
4. `can_resonance_accumulation=false` не блокирует обычное добавление очков; флаг проверяется только при применении custom threshold/shattered результата. При достигнутом threshold очки всё равно сбрасываются. `resetAllElementPoints(...)` перебирает только встроенные элементы, хотя attachment может содержать custom.
5. В object-формате weapon JSON `base_element`, `crit_chance` и `crit_damage` внутри `stages` распознаются как legacy metadata; `resonance_frequency` фактически читается только из корня и вложенное значение игнорируется. Для новых конфигураций задавайте общие поля в корне.
6. Параметр снарядов `allowOverride` описан как условие приоритета attachment, но реализация `registerProjectile(...)` безусловно добавляет тип в `OVERRIDE_ENTITY_TYPE_SET`. Не полагайтесь на запрет override при `false` без отдельной проверки; attachment незарегистрированного типа сам по себе также не делает его элементальным для getter реестра.
7. Для custom-атрибутов отсутствие персонального атрибута приводит к нулевому результату до применения глобального бонуса. Custom без зарегистрированного атрибута или подходящего `base_element` может не получить глобальный бонус.
8. `ElementalWeaponComponent.withElementAndAccum(...)` и `removeElement(...)` игнорируют возвращаемый `CustomData.update(...)`, в отличие от resistance-компонента. При работе с компонентами проверяйте фактическую запись/удаление NBT, а не только вызов helper.
9. Рендер резонанса находится в `ResonanceDisplayUtil`/`EffectRenderUtil`, damage/status отправляет `handler/ElementDamageDisplay`; `ElementDamageDisplayManager` из HTML отсутствует. Примеры `net.minecraftforge.*`, старые UUID-вызовы модификаторов и присваивание результата общего API переменной `ElementType` требуют адаптации к NeoForge 1.21.1 и `IElementalType`.
10. У встроенных элементов namespaced damage type принимается как `abloom:<element>_dmg`; для других namespace используйте custom ID/override. Короткий custom alias или unqualified damage ID может разрешиться неоднозначно, поэтому в интеграциях используйте полный namespace.

## Правила дальнейших изменений

- Сохраняйте публичные сигнатуры, registry IDs, ключи NBT, JSON-поля и имена переводов: это API для других модов и существующих датапаков.
- Перед расширением встроенного enum проверьте все switch, таблицы цветов, эффекты, атрибуты, damage types, теги, модели, переводы, кодеки и UI; для расширений через датапак используйте путь `IElementalType`/`CustomElementRegistry`.
- Баланс встроенных предметов меняйте в `src/main/resources/data/abloom/`, общую механику — в Java. При изменениях схемы согласуйте parser, registry, client sync, tooltip и `docs/index_dev.html`.
- Проверяйте null/пустые `ItemStack` и `Optional` на границах API. Используйте `ResourceLocation` с namespace; избегайте неоднозначных коротких custom IDs.
- В общих/серверных классах сохраняйте проверки стороны. Новые рендеры и обращения к `Minecraft` размещайте в клиентском пути.
- Сохраняйте очистку кешей при смерти, уходе сущности, logout и reload. Здесь много static/concurrent/weak maps, поэтому жизненный цикл данных является частью механики.
- При изменениях parser/registry/sync добавляйте или корректируйте JUnit-тесты в `src/test/java`; отдельно проверяйте серверный `/reload`, reconnect и приоритет datapack override над Java-значениями.
- В `init/` встречаются комментарии MCreator о регенерации, а Gradle source set назван `mcreator`; текущий `build.gradle` не объявляет генератор этих Java-файлов. Работайте с существующими исходниками, учитывая возможную внешнюю регенерацию.
