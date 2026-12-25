**1.0 BETA 45**

* Added ElementalCombatListener.modifyResonanceCritical to adjust critical chance and bonus before all resonance rolls, including standalone shattered explosions. Existing listeners retain their previous behavior.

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

