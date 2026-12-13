package com.auranite.abloom.handler;

import com.auranite.abloom.component.ElementalWeaponComponent;
import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.registries.ElementalProjectileRegistry;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonParser;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

@GameTestHolder("minecraft")
@PrefixGameTestTemplate(false)
public class CombatGameTests {
    private static final String ROOM = "bastion/treasure/extensions/empty";

    @GameTest(template = ROOM, batch = "reload", timeoutTicks = 600)
    public static void reloadOverrides(GameTestHelper test) throws IOException {
        var server = test.getLevel().getServer();
        var repo = server.getPackRepository();
        var original = List.copyOf(repo.getSelectedIds());
        var pack = Files.createTempDirectory(Files.createDirectories(
                server.getWorldPath(LevelResource.DATAPACK_DIR)), "abloom_test_");
        var meta = pack.resolve("pack.mcmeta");
        var data = pack.resolve("data/abloom/elemental_weapons");
        var json = data.resolve("fire_stick.json");
        var item = ResourceLocation.parse("abloom:fire_stick");
        try {
            Files.createDirectories(data);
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
            test.assertValueEqual(ElementalWeaponRegistry.getWeaponDataById(item).type(),
                    ElementType.ICE, "Override installed");
            test.assertTrue(SyncAbloomDataMessage.getActive().weapons().stream()
                    .anyMatch(resource -> resource.json().contains("fire_stick")
                            && resource.json().contains("ICE")), "Snapshot includes override");
        } finally {
            server.reloadResources(original).join();
            Files.deleteIfExists(json);
            Files.deleteIfExists(data);
            Files.deleteIfExists(data.getParent());
            Files.deleteIfExists(pack.resolve("data"));
            Files.deleteIfExists(meta);
            Files.deleteIfExists(pack);
            repo.reload();
        }
        test.assertValueEqual(ElementalWeaponRegistry.getWeaponDataById(item).accumulationMultiplier(),
                50f, "Bundled accumulation restored");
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
            CustomElementRegistry.clearDatapackElements();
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
        target.invulnerableTime = 0;
        target.hurt(source, 1);
        test.assertValueEqual(health - target.getHealth(), 5.5f, "Fire resonance excludes weapon crit");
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
        attacker.getAttribute(AbloomModAttributes.RESONANCE_CRIT_CHANCE).setBaseValue(1);
        attacker.getAttribute(AbloomModAttributes.RESONANCE_CRIT_DMG).setBaseValue(1);
        target.addEffect(new MobEffectInstance(AbloomModEffects.WINDSWEPT, 300));
        float health = target.getHealth();
        target.hurt(attacker.damageSources().mobAttack(attacker), 1);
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
}
