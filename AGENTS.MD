# Руководство по репозиторию Abloom API

Этот файл описывает текущий код и правила работы со всем репозиторием. Источники: `src/main/java`, `src/main/resources`, настройки Gradle и [документация разработчика](docs/index_dev.html). При расхождении примеров из HTML с реализацией ориентируйтесь на код; известные различия перечислены ниже.

## Назначение и окружение

- Abloom API — библиотечный мод с элементальным уроном, накоплением резонанса, эффектами, оружием с несколькими стадиями атаки, сопротивлениями и API интеграции.
- Minecraft **1.21.1**, NeoForge **21.1.215**, Java toolchain **21**, Gradle Wrapper **9.1.0**, плагин `net.neoforged.moddev` **2.0.107**. Используйте API `net.neoforged.*`; Forge-примеры из HTML требуют адаптации.
- Mod ID: `abloom`; основной пакет: `com.auranite.abloom`; точка входа: `AbloomMod` с `@Mod("abloom")`.
- Текущая версия: `1.0.0-beta.40+1.21.1-neoforge`; она указана отдельно в `build.gradle` и `src/main/resources/META-INF/neoforge.mods.toml`. При изменении версии обновляйте оба места.
- Лицензия: GPLv3. Мод рассчитан на клиент и сервер.
- Исходники компилируются в UTF-8. В Java встречаются английские и русские комментарии, отступы различаются между файлами; сохраняйте стиль изменяемого участка.

## Карта проекта

Пути Java в таблице указаны относительно `src/main/java/com/auranite/abloom/`.

| Путь | Ответственность |
| --- | --- |
| `AbloomMod.java` | Регистрация, setup, сетевые обработчики, reload, вход игрока, обновление тегов, очередь серверных задач |
| `handler/ElementDamageHandler.java` | Основной расчёт урона, стадии, критические удары, резонанс, Prism, Windswept, накопление и отправка чисел урона |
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

В репозитории есть `gradle/wrapper/gradle-wrapper.jar` и `.properties`, но отсутствуют `gradlew`/`gradlew.bat`. Wrapper можно запускать из корня напрямую; запуск с `--version` проверен:

```powershell
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --version
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain compileJava
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain runClient
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain runServer
```

- Компиляции нужен JDK 21; `settings.gradle` подключает Foojay resolver для toolchains. JVM запуска Gradle и Java toolchain проекта могут различаться.
- Артефакты сборки: `build/libs/`; локальное игровое окружение: `run/`. Не редактируйте результаты сборки и кеши вместо исходников.
- `src/test` пуст; зависимости JUnit, отдельная настройка GameTest, линтер и formatter в Gradle не объявлены. Успешный `build` сам по себе не подтверждает боевые механики.
- Для Java-изменений выполняйте подходящую компиляцию/сборку. Для изменений только документации достаточно проверки ссылок, примеров и `git diff --check`.
- Механики проверяйте в игре: обычный удар, достижение 100 очков, сопротивление/слабость и броня, стадии с паузой между ударами, обычный/мультикрит, DoT, Windswept, Prism и пользовательский элемент. Для изменений данных отдельно проверяйте `/reload`, удаление override и вход клиента на сервер.
- При изменениях общих классов проверяйте выделенный сервер: успешный запуск клиента не выявляет все обращения к клиентским классам на сервере.

## Инициализация, reload и состояние

1. Конструктор `AbloomMod` регистрирует DeferredRegister, конфиги, listeners и сетевые payloads. Клиентский обработчик рендера подключается с проверкой стороны.
2. `FMLCommonSetupEvent.enqueueWork` загружает ресурсы установленных модов строго в порядке **custom elements → weapons → armor**. Для каждого мода providers ищут `data/<modid>/<directory>/` в его ресурсах.
3. Через `AddReloadListenerEvent` подключается `AbloomDataReloadListener`. При серверной загрузке ресурсов и `/reload` он обновляет те же три группы в том же порядке из активного `ResourceManager`.
4. Listener сохраняет `SyncAbloomDataMessage` с активными JSON и рассылает его игрокам. Входящий игрок получает snapshot через `PlayerLoggedInEvent`; на клиенте он применяется в том же порядке загрузки.
5. `TagsUpdatedEvent` и загрузка серверного мира вызывают `ElementResistanceRegistry.init(...)`: кеш сопротивлений из тегов очищается и заполняется заново, Java-регистрации сохраняются.

Сервер и клиент интегрированного мира используют общие static-реестры. В reload listener есть проверка `SidedThreadGroups.SERVER`, чтобы клиентская перезагрузка ресурсов не очищала серверные данные. Сохраняйте эту границу и порядок загрузки.

Оружие и броня хранят данные датапаков отдельно от Java-регистраций; при чтении значение датапака имеет приоритет. `clearDatapackRegistrations()` и `clearDatapackElements()` предназначены для reload; полные `clear()`/`clearAll()` удаляют также регистрации из кода. Загрузчик оружия сначала восстанавливает JSON из ресурсов модов, затем накладывает активные overrides.

Очки резонанса хранятся на `LivingEntity` в attachment `ELEMENT_ACCUMULATOR` как `Map<IElementalType, Integer>`. Элемент снаряда хранится в `PROJECTILE_ELEMENT`; эти attachments объявлены без сериализации на диск. Тип Prism атакующего записывается в persistent data под ключом `Abloom_AttackerPrismType`.

## Типы элементов и резонанс

Используйте `IElementalType` в новом общем API. Его реализуют enum `ElementType` и record `ElementType.CustomElementType`. Пользовательский тип нельзя приводить к enum или включать в enum-switch без проверки `isCustom()`.

- `IElementalType.byName(...)` и `byDamageTypeId(...)` возвращают `Optional` и поддерживают оба вида элементов; `ElementType.safeValueOf(...)`/`IElementalType.fromName(...)` работают только со встроенными.
- Для custom-элемента предпочитайте полное имя, например `IElementalType.byName("yourmod:void")`. Внутренний ключ строится `ElementType.customTypeKey(...)` и включает namespace; короткий alias возвращает пустой результат при неоднозначности.
- `CustomElementType.equals/hashCode` используют имя, чтобы ключи оставались сопоставимы после reload. Не сравнивайте пользовательские типы через `==`.
- Встроенные damage types имеют ID `abloom:<element>_dmg`, например `abloom:fire_dmg`. Отображаемые цвета определены в `ElementDamageHandler.initDamageColors()`; цвета custom-элементов берутся из их данных.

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

Одна секунда соответствует 20 тикам. Для обычной обработки неактивное накопление элемента сбрасывается через 300 тиков без урона этим элементом; проверка выполняется раз в 20 серверных тиков. `setThreshold(...)` оставлен в API, но бросает `UnsupportedOperationException`: порог является compile-time константой, также используемой клиентским отображением.

Особые взаимодействия обычных атак:

- `WETNESS` повышает накопление на `50% × (amplifier + 1)`.
- `WINDSWEPT` позволяет следующему урону другого элемента вызвать shattered resonance без обычного накопления, с cooldown 100 тиков и половинной длительностью эффекта.
- `LIGHT` увеличивает Dispersion до трёх уровней (`amplifier` 0–2); каждый даёт `+0.15 INCOMING_DMG`. Атакующий получает `reflection_buff` на 900 тиков с `+0.10` buildup за уровень. Повторное применение обновляет длительности.
- Чистый `PRISMATIC` игнорирует сопротивления и не накапливает резонанс. При ударе по цели с активным резонансом атакующий получает Prism и конверсию в этот элемент. Конвертированный урон также не накапливает резонанс. Тип сохраняется для последующих целей; удар по цели с резонансом обновляет длительность Prism и при необходимости меняет тип. Проверяются также custom-эффекты; custom с `base_element: "PRISMATIC"` использует ту же механику.

## Обработка урона и интеграции

Обычный путь: `LivingDamageEvent.Pre` → `processDamageWithPriority(...)` → callbacks с приоритетом `> 0` → `doProcessLivingHurt(...)` → callbacks с приоритетом `<= 0` → `event.setNewDamage(...)`.

- NeoForge-listener имеет `EventPriority.LOW`. Числа callback API — отдельная система: `HIGHEST=300`, `HIGH=200`, `NORMAL=0`, `LOW=-100`, `LOWEST=-300`.
- Регистрируйте callback через `DamageModificationManager.registerModifier(...)`; сортировка идёт по убыванию, при равенстве сохраняется FIFO. `@DamagePriority` — устаревшая метаинформация, она не управляет исполнением.
- В callback `baseDamage` — исходный урон, `currentDamage` — накопленный результат предыдущих изменений. Используйте актуальное значение, чтобы сохранять изменения других модов.
- `IS_PROCESSING_DAMAGE` — `ThreadLocal`-защита от повторного элементального расчёта при вложенном `hurt(...)`. Сохраняйте восстановление прежнего значения в `finally`; следующий независимый DoT должен обрабатываться самостоятельно.

Элемент источника определяется по снаряду, custom override типа урона, стадиям/компоненту/регистрации оружия и затем damage type/ванильному соответствию. Неизвестный ванильный тип получает `PHYSICAL`. После выбора стадии проверяются зачарования основной и второй руки: `ENCHANTMENT_ELEMENT_MAP` переопределяет элемент, сохраняя прогрессию стадий. Встроенные соответствия: `minecraft:fire_aspect` и `minecraft:flame` → `FIRE`; другие моды могут дополнять публичную concurrent map.

Для обычного event-пути расчёт можно описать так, с учётом промежуточных ограничений в коде:

```text
R = clamp(tagResistance + target.elementResistMod + target.allResistMod
          + armorResistance - attacker.elementResShred - attacker.allResShred, -0.99, 0.99)
B = attacker.elementDmgBonus + attacker.dmgBonus
D = currentDamage × stageDamageMultiplier × (1 - R)
    × (1 + target.incomingDmg) × (1 + B)
resonanceMultiplier = baseElementMultiplier + totalResonanceFrequency × 0.01
effectiveAccum = weaponOrProjectileAccum × (1 + attacker.buildup)
                 × (1 + 0.5 × (wetnessAmplifier + 1))  [последний множитель только при Wetness]
points = round(round((int)baseAccumulation + effectiveAccum) × max(0.001, 1 - R))
```

`baseAccumulation` по умолчанию 0. Сопротивление уменьшает и урон, и накопление; сумма сопротивлений брони отдельно ограничивается `[-0.99, 0.99]`. Для каждого слота складываются сопротивление `ItemStack` и значение актуального `ArmorResistanceRegistry`. `ElementResistanceManager.calculateReducedDamage(...)` и `calculateAccumulationPoints(...)` учитывают только базовый уровень сопротивления, а не всю эту формулу.

На пороговом ударе применяется множитель резонанса и отдельный расчёт его крита; на обычном — обычный крит. Для обычного крита складываются значения атрибутов сущности, реестра оружия и компонента `ItemStack`: итоговый шанс ограничивается `[0, 2]`, критический бонус `[0, 10]`. Крит даёт `damage × (1 + critDamage)`, а избыток шанса над 1 даёт вероятность удвоить этот результат. При 150% шанса гарантирован крит и с вероятностью 50% — мультикрит; в числах урона используются `!!`/`!!!`.

Отдельный публичный путь `dealElementDamage(...)` вызывает `processDealElementDamage(...)` и затем `hurt(...)` под защитой от повторного расчёта. Он используется эффектами DoT и отличается от event-пути; не считайте их взаимозаменяемыми. `applyElementalDamageInstant(...)` вызывает тот же внутренний путь.

Основной API: `dealElementDamage`, `addElementPoints`, `getElementPoints`, `resetElementPoints`, `resetAllElementPoints`, `getAccumulationProgress`, `triggerShatteredResonanceExplosion`. `addElementPoints(...)` добавляет очки с базовым сопротивлением и синхронизирует их, но сам не запускает пороговый эффект. Сохраняйте имеющиеся перегрузки с `ElementType`: они обеспечивают совместимость уже скомпилированных интеграций, тогда как новый API принимает `IElementalType`.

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
- Прогрессия хранится по паре **атакующий–цель**, а не в `ItemStack`. Cooldown сброса равен `(1 / attackSpeed + 1.5) × 20` тиков, fallback attack speed — 1.6. Реальную прогрессию ведёт `ElementDamageHandler`; `getCurrentStage(...)` реестра просто возвращает первую стадию.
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

`stages` поддерживает объект и массив. Номера объекта должны идти подряд с 1: стадии после разрыва отбрасываются парсером. Без стадий задайте корневой `accumulation_multiplier`. Парсер использует defaults `base_element=PHYSICAL`, `accumulation_multiplier=1`, crit/frequency=0; у стадий defaults — PHYSICAL/1/1. Хотя некоторые поля нормализуются, записывайте встроенные элементы в верхнем регистре, особенно `stages[].element`.

Пример брони: `{"item":"minecraft:leather_helmet","resistances":{"ELECTRIC":0.02,"ICE":0.01}}`. Сопротивления кусочков брони складываются. Теги существ используют `{"replace":false,"values":["minecraft:blaze"]}`: сопротивление даёт `+0.5`, слабость `-0.5`. `ElementResistanceManager` также имеет уровень `IMMUNE=1.0` для программной регистрации; в основной формуле итог ограничивается 0.99. Списки встроенных мобов проверяйте по JSON тегов, а не только таблице README.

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
- `base_element` направляет поиск атрибутов на базовый элемент. Без явного `resonance_dmg_multiplier` используется множитель встроенного base element либо `1.0`, если подходящего встроенного base нет. Явное значение имеет приоритет.
- Если задан `resonance_effect`, обязательны существующий ID эффекта и `config` с `duration > 0`, `amplifier >= 0`. JSON не создаёт новый `MobEffect`; его должен зарегистрировать соответствующий мод.
- `override_damage_types` сопоставляет существующие входящие damage type ID с элементом. Сгенерированный ID самого custom-элемента — `<namespace>:<path>_dmg`; описание custom-элемента само не создаёт запись Minecraft damage type.
- Иконка выбирается через явный `resonance_display_effect`, затем существующий `<namespace>:<path>_resonance`, затем эффект резонанса, затем цветной квадрат. Это поиск уже зарегистрированных эффектов, а не динамическая регистрация.
- Для собственных текстов используйте translation keys и добавляйте их в ресурсы языка своего мода. Установленный датапак проверяйте в каталоге мира `datapacks/`, через `/reload` и сообщения providers в логах.

## Клиент и сеть

- Авторитетное боевое состояние находится на сервере. Сеть использует NeoForge `CustomPacketPayload`, `Type` и `StreamCodec`; обработчики применяют данные через `context.enqueueWork(...)`.
- `SpawnDamageNumberPacket`/`SpawnStatusTextPacket` отправляются отслеживающим игрокам, `SyncEntityEffectsMessage`/`SyncResonanceAccumulationMessage` — также самой сущности-игроку; данные отправляются и при начале tracking. Пустые списки/карты очищают клиентское состояние.
- Клиент читает `ClientEntityEffectsStorage` и `ClientResonanceAccumulationStorage`. Рендер проходит через `ClientEventHandler`, `EffectRenderUtil`, `ResonanceDisplayUtil`; числа и тексты — через `DamageNumbers` → `DamageNumbersHandler` → `DamageNumbersImpl`/`TextParticle`.
- `AbloomConfig` регистрирует CLIENT и SERVER spec; SERVER сейчас пуст. Клиентские настройки управляют масштабом, сдвигами, видимостью, миганием, дистанциями, числами и текстами. Значения по умолчанию: обе текстовые индикации включены, радиус чисел 48, дистанция иконок 64, собственные эффекты скрыты.
- На стороне сервера для текста используйте `ElementDamageHandler.spawnStatusText(...)` с `Component.translatable(...)`; клиентский `DamageNumbers.getHandler()` доступен после client setup.
- При изменении пакетов синхронно обновляйте кодек и обработчик. Сохраняйте проверки размеров входящих данных: до 256 эффектов/элементов, для snapshot датапаков — до 2048 ресурсов на группу, 16384 символов JSON на ресурс и ограничения суммарного объёма.

## Известные расхождения документации и особенности кода

Это ориентиры для анализа и проверки изменений, а не указание исправлять всю механику в несвязанной задаче.

1. HTML упоминает 16/20 эффектов и 14 персональных групп атрибутов. В текущих регистрациях 21 игровой эффект, 14 эффектов иконок и 13 персональных элементальных групп. `PRISMATIC_*` из HTML не объявлены.
2. Утверждение HTML «резонанс не может критовать» верно только для настроек по умолчанию. В коде есть независимые `RESONANCE_CRIT_CHANCE`/`RESONANCE_CRIT_DMG`; обычные криты оружия на пороговый удар не переносятся. В shattered helper крит резонанса уже считается внутри, а event-путь затем вызывает его ещё раз — учитывайте это при разборе Windswept.
3. `processDealElementDamage(...)` берёт `RESIST_MOD` с атакующего, тогда как event-путь — с цели; прямой путь не применяет buildup, стадии, Prism-конверсию и Windswept-ветку event-пути. Для custom damage source он использует `abloom:physical_dmg`. Оба пути нужно проверять отдельно при изменении общей формулы.
4. `can_resonance_accumulation=false` проверяется при применении custom threshold/shattered эффекта; само добавление очков в общих ветках этим флагом не блокируется. `resetAllElementPoints(...)` перебирает только встроенные элементы, тогда как attachment может содержать и custom.
5. Legacy-формат weapon JSON разрешает `base_element`, `crit_chance`, `crit_damage` внутри `stages`. Однако `resonance_frequency` читается только из корня; вложенное значение пропускается как metadata. Такой вложенный ключ есть в части встроенных JSON; для новых конфигураций выносите общие поля в корень.
6. Параметр снарядов `allowOverride` описан как условие приоритета attachment, но реализация `registerProjectile(...)` безусловно добавляет тип в `OVERRIDE_ENTITY_TYPE_SET`. Не полагайтесь на запрет override при `false` без отдельной проверки; attachment незарегистрированного типа сам по себе также не делает его элементальным для getter реестра.
7. `getCustomElementAttributeValue(...)` возвращает 0, если персональный атрибут не зарегистрирован, до добавления глобального бонуса. Поэтому custom без собственного атрибута или подходящего `base_element` может не получить глобальный бонус.
8. `ElementalWeaponComponent.withElementAndAccum(...)` и `removeElement(...)` игнорируют возвращаемый `CustomData.update(...)`, в отличие от resistance-компонента. При работе с компонентами проверяйте фактическую запись/удаление NBT, а не только вызов helper.
9. `ElementDamageDisplayManager` из HTML отсутствует. Встречающиеся в примерах `net.minecraftforge.*`, старые UUID-вызовы модификаторов и присваивание результата общего API переменной `ElementType` требуют адаптации к NeoForge 1.21.1 и `IElementalType`.

## Правила дальнейших изменений

- Сохраняйте публичные сигнатуры, registry IDs, ключи NBT, JSON-поля и имена переводов: это API для других модов и существующих датапаков.
- Перед расширением встроенного enum проверьте все switch, таблицы цветов, эффекты, атрибуты, damage types, теги, модели, переводы, кодеки и UI; для расширений через датапак используйте путь `IElementalType`/`CustomElementRegistry`.
- Баланс встроенных предметов меняйте в `src/main/resources/data/abloom/`, общую механику — в Java. При изменениях схемы согласуйте parser, registry, client sync, tooltip и `docs/index_dev.html`.
- Проверяйте null/пустые `ItemStack` и `Optional` на границах API. Используйте `ResourceLocation` с namespace; избегайте неоднозначных коротких custom IDs.
- В общих/серверных классах сохраняйте проверки стороны. Новые рендеры и обращения к `Minecraft` размещайте в клиентском пути.
- Сохраняйте очистку кешей при смерти, уходе сущности, logout и reload. Здесь много static/concurrent/weak maps, поэтому жизненный цикл данных является частью механики.
- В `init/` встречаются комментарии MCreator о регенерации, а Gradle source set назван `mcreator`; текущий `build.gradle` не объявляет генератор этих Java-файлов. Работайте с существующими исходниками, учитывая возможную внешнюю регенерацию.
