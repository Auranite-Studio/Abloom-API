package com.auranite.abloom.handler;

import com.auranite.abloom.component.ElementalWeaponComponent;
import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.datapack.DatapackJsonResources;
import com.auranite.abloom.datapack.ElementalWeaponProvider;
import com.auranite.abloom.util.DamageModificationManager;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.registries.ElementalProjectileRegistry;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.ElementResistanceManager.Resistance;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonParser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

@GameTestHolder("minecraft")
@PrefixGameTestTemplate(false)
public class CombatGameTests {
    private static final String ROOM = "bastion/treasure/extensions/empty";

    @GameTest(template = ROOM)
    public static void resonanceUsesOnlyGameplayEffects(GameTestHelper test) {
        for (var type : ElementType.values()) {
            var id = ResourceLocation.fromNamespaceAndPath("abloom",
                    type.name().toLowerCase(java.util.Locale.ROOT) + "_resonance");
            test.assertTrue(!BuiltInRegistries.MOB_EFFECT.containsKey(id), "Unexpected display effect " + id);
            var effect = BuiltinResonance.effectFor(type);
            test.assertValueEqual(BuiltinResonance.typeFor(effect), type, "Gameplay effect mapping");
        }
        test.succeed();
    }

    @GameTest(template = ROOM, batch = "reload", timeoutTicks = 600)
    public static void reloadOverrides(GameTestHelper test) throws IOException {
        var server = test.getLevel().getServer();
        // The first world load must publish data even if no player ever runs /reload.
        var initial = SyncAbloomDataMessage.getActive();
        var resources = server.getResourceManager();
        test.assertTrue(!initial.weapons().isEmpty() && !initial.armor().isEmpty(), "Missing startup snapshot");
        test.assertValueEqual(initial.weapons().size(),
                DatapackJsonResources.read(resources, "elemental_weapons").size(), "Initial weapon snapshot");
        test.assertValueEqual(initial.armor().size(),
                DatapackJsonResources.read(resources, "armor_resistances").size(), "Initial armor snapshot");
        var repo = server.getPackRepository();
        var original = List.copyOf(repo.getSelectedIds());
        var pack = Files.createTempDirectory(Files.createDirectories(
                server.getWorldPath(LevelResource.DATAPACK_DIR)), "abloom_test_");
        var meta = pack.resolve("pack.mcmeta");
        var data = pack.resolve("data/abloom/elemental_weapons");
        var json = data.resolve("fire_stick.json");
        var elements = data.resolveSibling("elemental_types");
        var elementJson = elements.resolve("icon_test.json");
        var tag = data.resolveSibling("tags/entity_type/element_resistance/icon_test/weakness.json");
        var element = ResourceLocation.parse("abloomtest:icon_test");
        var texture = ResourceLocation.parse("abloomtest:textures/element/test.png");
        var item = ResourceLocation.parse("abloom:fire_stick");
        try {
            ElementalWeaponProvider.loadFromJsonResources(java.util.Map.of(item, JsonParser.parseString("""
                    {"item":"abloom:fire_stick","base_element":"missing:unknown"}
                    """)));
            test.assertValueEqual(ElementalWeaponRegistry.getWeaponDataById(item).type(),
                    ElementType.FIRE, "Invalid override must retain the bundled weapon");
            Files.createDirectories(data);
            Files.createDirectories(elements);
            Files.createDirectories(tag.getParent());
            Files.writeString(tag, """
                    {"values":["minecraft:cow"]}
                    """);
            Files.writeString(elementJson, """
                    {"element_id":"abloomtest:icon_test","register_attributes":true,"tooltip_icon":"abloomtest:textures/element/test.png"}
                    """);
            Files.writeString(meta, """
                    {"pack":{"pack_format":48,"description":"Abloom reload test"}}
                    """);
            Files.writeString(json, """
                    {"item":"abloom:fire_stick","base_element":"ICE","accumulation_multiplier":17}
                    """);
            repo.reload();
            var selected = new ArrayList<>(original);
            selected.add("file/" + pack.getFileName());
            server.reloadResources(selected).join();
            var custom = IElementalType.byName("abloomtest:icon_test").orElseThrow();
            test.assertTrue(!BuiltInRegistries.ATTRIBUTE.containsKey(element.withSuffix("_resist_mod")),
                    "A world datapack cannot register attributes on reload");
            test.assertValueEqual(ElementResistanceManager.getTagResistance(EntityType.COW, custom),
                    Resistance.WEAKNESS, "Custom element weakness after reload");
            test.assertValueEqual(ElementResistanceManager.getTagResistance(EntityType.SNOW_GOLEM, ElementType.ICE),
                    Resistance.HALF_RESIST, "Bundled ice resistance");
            Files.delete(tag);
            server.reloadResources(selected).join();
            test.assertValueEqual(ElementResistanceManager.getTagResistance(EntityType.COW, custom),
                    Resistance.ZERO, "Removed weakness must not remain cached");
            test.assertValueEqual(CustomElementRegistry.byElementId(element).orElseThrow().tooltipIcon(),
                    texture, "Dedicated server keeps the texture ID without loading client assets");
            test.assertTrue(SyncAbloomDataMessage.getActive().customElements().stream()
                    .anyMatch(resource -> resource.json().contains(texture.toString())), "Login snapshot includes the icon");
            test.assertValueEqual(ElementalWeaponRegistry.getWeaponDataById(item).type(),
                    ElementType.ICE, "Override installed");
            test.assertTrue(SyncAbloomDataMessage.getActive().weapons().stream()
                    .anyMatch(resource -> resource.json().contains("fire_stick")
                            && resource.json().contains("ICE")), "Snapshot includes override");
        } finally {
            server.reloadResources(original).join();
            for (var path = tag; !path.equals(data.getParent()); path = path.getParent()) {
                Files.deleteIfExists(path);
            }
            Files.deleteIfExists(elementJson);
            Files.deleteIfExists(elements);
            Files.deleteIfExists(json);
            Files.deleteIfExists(data);
            Files.deleteIfExists(data.getParent());
            Files.deleteIfExists(pack.resolve("data"));
            Files.deleteIfExists(meta);
            Files.deleteIfExists(pack);
            repo.reload();
        }
        test.assertTrue(CustomElementRegistry.byElementId(element).isEmpty(), "Removed icon definition is gone");
        test.assertTrue(SyncAbloomDataMessage.getActive().customElements().stream()
                .noneMatch(resource -> resource.json().contains(texture.toString())), "No stale icons on reconnect");
        test.assertValueEqual(ElementalWeaponRegistry.getWeaponDataById(item).accumulationMultiplier(),
                50f, "Bundled accumulation restored");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void customElementAttributes(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        var attacker = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
        var registry = BuiltInRegistries.ATTRIBUTE;
        for (var suffix : List.of("_dmg_bonus", "_resist_mod", "_res_shred")) {
            test.assertTrue(!registry.containsKey(ResourceLocation.parse("abloom:test_ember" + suffix)),
                    "A base element takes precedence over register_attributes");
            test.assertTrue(!registry.containsKey(ResourceLocation.parse("abloom:test_plain" + suffix)),
                    "Registration must be opt-in");
        }
        var resist = registry.getHolder(ResourceLocation.parse("abloomtest:test_void_resist_mod")).orElseThrow();
        var shred = registry.getHolder(ResourceLocation.parse("abloomtest:test_void_res_shred")).orElseThrow();
        var bonus = registry.getHolder(ResourceLocation.parse("abloomtest:test_void_dmg_bonus")).orElseThrow();
        var type = IElementalType.byName("abloomtest:test_void").orElseThrow();
        var inherited = IElementalType.byName("abloom:test_ember").orElseThrow();
        target.getAttribute(AbloomModAttributes.FIRE_RESIST_MOD).setBaseValue(0.5);
        test.assertValueEqual(ElementDamageAttributes.getResistance(target, attacker, inherited, false),
                0.5f, "Inherited fire resistance");
        var effect = new MobEffect(MobEffectCategory.BENEFICIAL, 0x7755FF) {};
        effect.addAttributeModifier(DeferredHolder.create(Registries.ATTRIBUTE,
                ResourceLocation.parse("abloomtest:test_void_resist_mod")), ResourceLocation.parse("abloom:test_ward"),
                0.25, AttributeModifier.Operation.ADD_VALUE);
        effect.addAttributeModifiers(target.getAttributes(), 1);
        test.assertValueEqual(target.getAttributeValue(resist), 0.5, "Level II ward");
        attacker.getAttribute(shred).setBaseValue(0.25);
        attacker.getAttribute(bonus).setBaseValue(0.5);
        float health = target.getHealth();
        ElementDamageHandler.dealElementDamage(target, type, 4, 40, attacker);
        test.assertValueEqual(health - target.getHealth(), 4.5f, "Damage with custom attributes");
        test.assertValueEqual(ElementDamageHandler.getElementPoints(target, type), 30, "Resistance affects points");
        effect.removeAttributeModifiers(target.getAttributes());
        test.assertValueEqual(target.getAttributeValue(resist), 0.0, "Ward removed");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void customGauges(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        var enabled = CustomElementData.fromJson(JsonParser.parseString(
                """
                {"element_id":"abloomtest:blue"}
                """).getAsJsonObject());
        var disabled = CustomElementData.fromJson(JsonParser.parseString(
                """
                {"element_id":"abloomtest:grey","can_resonance_accumulation":false}
                """).getAsJsonObject());
        var original = List.copyOf(CustomElementRegistry.getAllElementData().values());
        CustomElementRegistry.replaceDatapackElements(List.of(enabled, disabled));
        try {
            var blue = IElementalType.byName("abloomtest:blue").orElseThrow();
            var grey = IElementalType.byName("abloomtest:grey").orElseThrow();
            target.getAttribute(AbloomModAttributes.ALL_RESIST_MOD).setBaseValue(0.5);
            float health = target.getHealth();
            ElementDamageHandler.dealElementDamage(target, grey, 2, 40);
            test.assertValueEqual(health - target.getHealth(), 1f, "Global resist without custom attribute");
            ElementDamageHandler.addElementPoints(target, grey, 20);
            test.assertValueEqual(ElementDamageHandler.getElementPoints(target, grey), 0, "Disabled gauge");
            ElementDamageHandler.addElementPoints(target, blue, 20);
            ElementDamageHandler.addElementPoints(target, ElementType.ICE, 20);
            test.assertValueEqual(ElementDamageHandler.getElementPoints(target, blue), 20, "Custom points");
            ElementDamageHandler.resetAllElementPoints(target);
            test.assertTrue(AbloomModAttachments.getAccumulator(target).isEmpty(), "Reset all gauges");
        } finally {
            CustomElementRegistry.replaceDatapackElements(original);
        }
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void thresholdAndZeroDamage(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        var attacker = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, ElementalWeaponComponent.withElementAndAccum(
                new ItemStack(Items.STICK), ElementType.FIRE, 50, 1, 1, 150));
        var source = attacker.damageSources().mobAttack(attacker);
        test.assertValueEqual(ElementDamageHandler.processDamageWithPriority(target, source, 1, 0),
                0f, "Zero damage from an earlier handler");
        test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.FIRE), 0, "No points");
        float health = target.getHealth();
        target.hurt(source, 1);
        test.assertValueEqual(health - target.getHealth(), 2f, "Normal crit");
        test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.FIRE), 50, "First hit");
        attacker.getAttribute(AbloomModAttributes.CRIT_CHANCE).setBaseValue(1);
        attacker.getAttribute(AbloomModAttributes.CRIT_DMG).setBaseValue(1);
        target.invulnerableTime = 0;
        target.hurt(source, 1);
        test.assertValueEqual(health - target.getHealth(), 5.5f, "Resonance ignores regular crit stats");
        test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.FIRE), 0, "Threshold reset");
        test.assertTrue(target.hasEffect(AbloomModEffects.BURN), "Missing Burn");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void windsweptCrit(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        var attacker = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
        attacker.setItemInHand(InteractionHand.MAIN_HAND,
                ElementalWeaponComponent.withElement(new ItemStack(Items.STICK), ElementType.FIRE));
        var listener = new ElementalCombatListener() {
            @Override
            public ResonanceCritical modifyResonanceCritical(LivingEntity victim, LivingEntity source,
                    IElementalType type, ResonanceCritical current) {
                if (victim != target || source != attacker || type != ElementType.FIRE) return current;
                test.assertValueEqual(current, new ResonanceCritical(0, 0), "Default resonance crit stats");
                return new ResonanceCritical(1, 1);
            }
        };
        target.addEffect(new MobEffectInstance(AbloomModEffects.WINDSWEPT, 300));
        float health = target.getHealth();
        ElementDamageHandler.registerCombatListener(listener);
        try {
            target.hurt(attacker.damageSources().mobAttack(attacker), 1);
        } finally {
            ElementDamageHandler.LISTENERS.remove(listener);
        }
        test.assertValueEqual(health - target.getHealth(), 4f, "Exactly one resonance crit");
        test.assertValueEqual(target.getEffect(AbloomModEffects.BURN).getDuration(), 120, "Half duration");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void directDamage(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        target.getAttribute(AbloomModAttributes.FIRE_RESIST_MOD).setBaseValue(0.5);
        target.setDeltaMovement(0.25, 0, 0.5);
        var velocity = target.getDeltaMovement();
        float health = target.getHealth();
        ElementDamageHandler.dealElementDamage(target, ElementType.FIRE, 4, 100, null, true);
        test.assertValueEqual(health - target.getHealth(), 2f, "Target resistance without attacker");
        test.assertValueEqual(target.getDeltaMovement(), velocity, "Keep movement");
        target.setInvulnerable(true);
        ElementDamageHandler.dealElementDamage(target, ElementType.FIRE, 4, 100, null, true);
        test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.FIRE), 50,
                "Rejected hit must preserve gauge");
        test.assertTrue(!target.hasEffect(AbloomModEffects.BURN), "Rejected hit applied Burn");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void prismLifetime(GameTestHelper test) {
        var attacker = test.spawn(EntityType.COW, 1, 1, 1);
        var target = test.spawn(EntityType.COW, 2, 1, 1);
        target.addEffect(new MobEffectInstance(AbloomModEffects.BURN, 240));
        PrismConversionHandler.convert(target, attacker, ElementType.PRISMATIC);
        PrismConversionHandler.convert(target, attacker, ElementType.PRISMATIC);
        ElementDamageHandler.addElementPoints(attacker, ElementType.ICE, 20);
        ElementDamageHandler.resetAllElementPoints(attacker);
        test.assertValueEqual(AbloomModAttachments.getAttackerPrismType(attacker), ElementType.FIRE,
                "Prism survives refresh and gauge reset");
        attacker.removeEffect(AbloomModEffects.PRISM);
        test.assertTrue(AbloomModAttachments.getAttackerPrismType(attacker) == null, "Prism expired");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void projectileOverride(GameTestHelper test) {
        var arrow = test.spawn(EntityType.ARROW, 1, 1, 1);
        AbloomModAttachments.setProjectileElement(arrow, ElementType.FIRE);
        for (boolean allowed : new boolean[] {true, false}) {
            ElementalProjectileRegistry.registerProjectile(EntityType.ARROW, ElementType.ICE, 0, allowed);
            test.assertValueEqual(ElementalProjectileRegistry.getElementForEntity(arrow).orElseThrow(),
                    allowed ? ElementType.FIRE : ElementType.ICE, "Projectile override");
        }
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void cancelledThreshold(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        var attacker = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, ElementalWeaponComponent.withElementAndAccum(
                new ItemStack(Items.STICK), ElementType.FIRE, 50));
        ElementDamageHandler.addElementPoints(target, ElementType.FIRE, 50);
        float health = target.getHealth();
        var source = attacker.damageSources().mobAttack(attacker);
        DamageModificationManager.DamageModifier cancel = (victim, src, base, damage) -> victim == target ? 0 : damage;
        DamageModificationManager.registerModifier(cancel);
        try {
            target.hurt(source, 1);
            test.assertValueEqual(target.getHealth(), health, "Cancelled damage");
            test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.FIRE), 50,
                    "Cancelled threshold must preserve points");
            test.assertTrue(!target.hasEffect(AbloomModEffects.BURN), "Cancelled hit applied Burn");
        } finally {
            DamageModificationManager.unregisterModifier(cancel);
        }
        target.invulnerableTime = 0;
        target.hurt(source, 1);
        test.assertTrue(target.hasEffect(AbloomModEffects.BURN), "Next accepted hit must resonate");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void absorbedDamage(GameTestHelper test) {
        var target = test.spawn(EntityType.COW, 1, 1, 1);
        target.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 200));
        float hp = target.getHealth();
        ElementDamageHandler.dealElementDamage(target, ElementType.FIRE, 1, 100);
        test.assertValueEqual(target.getHealth(), hp, "Absorption should block health damage");
        test.assertTrue(!target.hasEffect(AbloomModEffects.BURN), "Absorbed direct damage applied Burn");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void projectileInheritance(GameTestHelper test) {
        var projectile = test.spawn(EntityType.SPECTRAL_ARROW, 1, 2, 1);
        var shooter = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
        shooter.setItemInHand(InteractionHand.MAIN_HAND,
                ElementalWeaponComponent.withElement(new ItemStack(Items.STICK), ElementType.FIRE));
        test.assertTrue(ElementalProjectileRegistry.applyElementToProjectile(projectile, shooter), "Inherit element");
        shooter.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        test.assertValueEqual(ElementalProjectileRegistry.getElementForEntity(projectile).orElseThrow(),
                ElementType.FIRE, "Keep launch-time element");
        AbloomModAttachments.clearProjectileElement(projectile);
        AbloomModAttachments.clearProjectileElement(projectile);
        test.assertTrue(ElementalProjectileRegistry.getElementForEntity(projectile).isEmpty(), "Clear attachment");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void stagedOverride(GameTestHelper test) {
        var data = CustomElementData.fromJson(JsonParser.parseString("""
                {"element_id":"abloomtest:override","override_damage_types":["minecraft:mob_attack"]}
                """).getAsJsonObject());
        CustomElementRegistry.replaceDatapackElements(List.of(data));
        try {
            var custom = IElementalType.byName("abloomtest:override").orElseThrow();
            var target = test.spawn(EntityType.COW, 1, 1, 1);
            var attacker = test.spawn(EntityType.ZOMBIE, 2, 1, 1);
            attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            attacker.getAttribute(AbloomModAttributes.CRIT_CHANCE).setBaseValue(-1);
            var source = attacker.damageSources().mobAttack(attacker);
            float hp = target.getHealth();
            target.hurt(source, 1);
            target.invulnerableTime = 0;
            target.hurt(source, 1);
            test.assertTrue(Math.abs(hp - target.getHealth() - 0.7f) < 0.001f, "Retain both stage multipliers");
            test.assertValueEqual(ElementDamageHandler.getElementPoints(target, custom), 2, "Use custom override");
            test.assertValueEqual(ElementDamageHandler.getElementPoints(target, ElementType.PHYSICAL), 0,
                    "Stage element incorrectly replaced the override");
        } finally {
            CustomElementRegistry.clearDatapackElements();
        }
        test.succeed();
    }
}
