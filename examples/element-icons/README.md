# Иконки элементов Abloom API для Minecraft 1.21.1

## Установка примера

1. Положите папку `datapack` или ZIP с её содержимым в `<мир>/datapacks/`. Выполните `/reload`.
2. Положите папку `resourcepack` или ZIP с её содержимым в `resourcepacks/` и включите пакет в настройках клиента. Файл `pack.mcmeta` должен находиться в корне каждого пакета. Для обновления текстур нажмите F3 + T.
3. Для проверки возьмите палку, огненный стержень и элитры. У палки три стадии по 25 очков. В описании указана сумма за всю серию. Стержень даёт 25 базовых очков Пустоты за удар. На элитрах видны все три сопротивления.
4. Чтобы видеть значки у чисел урона, в разделе `["Damage Display Settings"]` файла `config/abloom-client.toml` включите `enableDamageIcons = true`. Сами числа урона тоже должны быть включены.

На сервере нужен датапак. Каждый клиент получает JSON с путями к текстурам. PNG и переводы должны быть в ресурсах мода или в активном ресурс-паке клиента.

## Примеры

| Элемент | Где задана иконка |
| --- | --- |
| [Пустота](datapack/data/yourmod/elemental_types/void.json) | `icon` для чисел урона, `tooltip_icon` для подсказок и резонанса над существами. Можно оставить только `icon` для всех трёх мест. |
| [Иней](datapack/data/yourmod/elemental_types/frost.json) | Автопоиск по ID находит [frost.png](resourcepack/assets/yourmod/textures/element/frost.png). |
| [Искра](datapack/data/yourmod/elemental_types/ember.json) | Без собственного PNG использует иконку базового элемента FIRE из `abloom:textures/element/fire.png`. |

Чтобы взять встроенную иконку без наследования атрибутов, добавьте в JSON элемента `"icon": "abloom:textures/element/fire.png"`. Старые JSON со ссылками на встроенные иконки продолжают работать. Если ваш ресурс-пак заменяет огненную иконку, перенесите `assets/abloom/textures/mob_effect/fire_resonance.png` в `assets/abloom/textures/element/fire.png`. Для остальных встроенных элементов используйте тот же принцип.

Текстуры для демонстрации взяты из ресурсов Abloom API. Можно заменить их своими квадратными PNG с прозрачным фоном. Дополнительный шрифт для кастомных элементов создавать не требуется.

Для модов те же пути задаются в Java через `CustomElementData.builder()` методами `.icon(ResourceLocation)` и `.tooltipIcon(ResourceLocation)`.

Пример меняет свойства [палки](datapack/data/yourmod/elemental_weapons/stick.json), [огненного стержня](datapack/data/yourmod/elemental_weapons/blaze_rod.json) и [элитр](datapack/data/yourmod/armor_resistances/elytra.json) только при включённом датапаке.
