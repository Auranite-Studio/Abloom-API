**1.0 BETA 46**
* Fixed some resonance effects icons

**1.0 BETA 45**

* Added green up arrows for elemental weaknesses and red down arrows for resistances on resonance icons above mobs. These markers reflect entity type tags.
* Added an option to show element icons beside damage numbers. The client setting `enableDamageIcons` is off by default.
* Added PNG icons for custom elements. Set `icon` or place a PNG at `assets/<namespace>/textures/element/<path>.png`. Use `tooltip_icon` to override the icon shared by tooltips and resonance indicators. Elements without their own icons can use their base element's texture.
* Updated status effect icons and added the missing Resonance Gain texture. Removed the `*_resonance` effects used only to display icons.
* Moved built-in element icons from `assets/abloom/textures/mob_effect/<element>_resonance.png` to `assets/abloom/textures/element/<element>.png`. Update resource pack overrides to the new paths. Existing custom element definitions can still reference the old paths.
* Replaced `abloom:resonance_crit_chance` and `abloom:resonance_crit_dmg` with `ElementalCombatListener.modifyResonanceCritical`. Chance and bonus start at zero for each resonance roll, including forced and standalone shattered resonance. Each listener receives the previous listener's values.
* Added opt-in damage bonus, resistance and resistance shred attributes for custom elements bundled with mods. Set `register_attributes` to `true` and omit `base_element` to create them at startup. World datapacks cannot register attributes.
* Added `DamageModificationManager.unregisterModifier` so mods can remove their own damage callbacks without affecting other integrations.
* Fixed cancelled and fully absorbed hits changing resonance buildup, triggering effects or granting Prism. Damage numbers now show the final damage dealt.
* Fixed multi-stage weapons ignoring `override_damage_types`. Each stage keeps its damage multiplier and accumulation points when the element changes.
* Fixed unregistered projectiles losing the element inherited from the shooter's weapon at launch. When several registered projectile classes match, the most specific one now determines the element and buildup.
* Fixed server startup sometimes skipping world datapack definitions until `/reload`. Custom elements, weapons and armor now load before the first player joins.
* Fixed `AbloomMod.queueServerWork` dropping tasks with zero delay. They now run on the next server tick. Pending tasks are cleared when the server stops.
* Fixed stale effect icons, resonance indicators and floating text persisting across worlds or server connections.
* Added a [sample datapack and resource pack](examples/element-icons/README.md) for custom element icons, expanded combat and reload tests, and updated the English and Russian documentation.

**1.0 BETA 44**

* Added an `ElementalCombatListener.onCriticalRoll` overload so other mods can distinguish critical hits from double critical hits. Existing listeners remain compatible.
* Fixed missing resonance frequency bonuses for vanilla swords, axes, the mace, and the trident by moving shared weapon stats out of `stages` in their JSON files.

**1.0 BETA 43**

* Added pixel-art icons for all elemental damage types to weapon tooltips, including attack-stage entries.
* Reworked all elemental resonance icons in a more vanilla-style pixel-art design.
* Fixed damage numbers, floating status text, and effect icons rendering at the wrong level or behind world rendering.
* Fixed elemental weapon information appearing in tooltips for items without elemental weapon data.

**1.0 BETA 42**

* Added `ElementalCombatListener` so other mods can adjust hit damage and resonance effects, force shattered resonance, and react to critical rolls and resonance triggers.
* Fixed distant clouds obscuring damage numbers and floating status text.
* Fixed player attributes adding critical hit and resonance stats to ordinary item tooltips.

**1.0 BETA 41**

* Slowed down damage numbers and smoothed out their movement and fade. Overlapping numbers are now easier to read.
* Fixed Windswept triggering two resonance critical rolls on a single hit.
* Fixed direct elemental damage using the attacker's resistance instead of the target's. Direct hits now apply buildup and resonance effects only when the target takes damage.
* Fixed zero damage becoming positive after damage modifiers were applied.
* Fixed Prism retaining its stored element after the effect ended.
* Fixed custom elements gaining resonance when `can_resonance_accumulation` was disabled. Resetting all resonance now clears custom elements and their timers too.
* Fixed global damage and resistance modifiers being ignored for custom elements without matching attributes. Direct hits now use the custom damage type when registered.
* Fixed elemental weapon properties failing to save or clear on individual item stacks.
* Fixed `bypassKnockback` for direct damage and `allowOverride` for projectile registrations.
* Added server-side GameTests for combat mechanics and datapack reloads. Updated the English and Russian documentation.

**Earlier changes**

* Added attack stages for vanilla swords, axes, and the mace, configurable damage per stage, and stage details in tooltips. Rebalanced the trident.
* Disabled vanilla critical hits while falling. Added separate resonance critical chance and damage attributes.
* Added global attributes for outgoing damage, incoming damage, resistance, and resistance reduction.
* Reworked prismatic damage: the attacker's Prism effect preserves elemental conversion between targets.
* Reworked light resonance: Dispersion now stacks up to three levels, and the new Reflection effect increases resonance buildup. Removed Fluorescence.
* Rebalanced Burn, Freeze, Shock, Overload, and Eclipse.
* Added datapack reloading through `/reload` and synchronization of custom elements, weapons, and armor data with clients.
* Fixed attack stages for enchanted weapons, armor resistance calculations, and custom element ID conflicts.
* Refactored damage processing, added automated tests, and updated the Russian and English documentation.

**1.0 BETA 27:**

* Fixed the display of information in tooltips

