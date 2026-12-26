package com.auranite.abloom.datapack;

import static org.junit.jupiter.api.Assertions.*;

import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

class ElementIconsTest {
    private static final ResourceLocation ID = ResourceLocation.parse("yourmod:void");
    private static final ResourceLocation ICON = ResourceLocation.parse("yourmod:textures/element/void_main.png");
    private static final ResourceLocation SMALL = ResourceLocation.parse("yourmod:textures/element/void_small.png");
    private static final Path EXAMPLES = Path.of(System.getProperty("abloom.iconExamples", "examples/element-icons"));

    @AfterEach
    void clean() {
        CustomElementRegistry.clearAll();
    }

    @Test
    void builderResolvesOverridesThenPrimaryThenAutomaticThenBase() {
        var data = CustomElementData.builder().elementId(ID).baseElement("FIRE")
                .icon(ICON).tooltipIcon(SMALL).build();
        assertEquals(new ElementIconTextures(SMALL, ICON), ElementIconTextures.resolve(data, id -> true));
        assertEquals(new ElementIconTextures(ICON, ICON), ElementIconTextures.resolve(data, ICON::equals));
        var auto = ResourceLocation.parse("yourmod:textures/element/void.png");
        var base = ResourceLocation.parse("abloom:textures/element/fire.png");
        assertEquals(new ElementIconTextures(auto, auto), ElementIconTextures.resolve(data, Set.of(auto, base)::contains));
        assertEquals(new ElementIconTextures(base, base), ElementIconTextures.resolve(data, base::equals));
        assertEquals(new ElementIconTextures(null, null), ElementIconTextures.resolve(data, id -> false));
    }

    @Test
    void oldBuiltinReferencesResolveToMovedTextures() {
        var fire = ResourceLocation.parse("abloom:textures/element/fire.png");
        var old = ResourceLocation.parse("abloom:textures/mob_effect/fire_resonance.png");
        var data = CustomElementData.builder().elementId(ID).icon(old).build();
        assertEquals(new ElementIconTextures(fire, fire), ElementIconTextures.resolve(data, fire::equals));
        assertEquals(old, ElementIconTextures.resolve(data, Set.of(old, fire)::contains).tooltip());
        var legacy = CustomElementData.fromJson(JsonParser.parseString("""
                {"element_id":"yourmod:void", "resonance_display_effect":"abloom:fire_resonance"}
                """).getAsJsonObject());
        assertEquals(fire, ElementIconTextures.resolve(legacy, fire::equals).tooltip());
    }

    @Test
    void builtinsUseTheSamePngAsEachTooltipGlyph() throws IOException {
        var assets = ElementIconsTest.class;
        try (var font = assets.getResourceAsStream("/assets/abloom/font/elements.json")) {
            assertNotNull(font);
            var providers = JsonParser.parseString(new String(font.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("providers");
            var seen = java.util.EnumSet.noneOf(ElementType.class);
            for (var provider : providers) {
                var bitmap = provider.getAsJsonObject();
                if (!bitmap.has("file")) continue;
                int glyph = bitmap.getAsJsonArray("chars").get(0).getAsString().codePointAt(0);
                var type = ElementType.values()[glyph - 0xE000];
                var png = ResourceLocation.parse(bitmap.get("file").getAsString()).withPrefix("textures/");
                assertEquals(png, ElementIconTextures.builtin(type));
                assertNotNull(assets.getResource("/assets/" + png.getNamespace() + "/" + png.getPath()));
                assertTrue(seen.add(type));
            }
            assertEquals(java.util.EnumSet.allOf(ElementType.class), seen);
        }
    }

    @Test
    void legacyIconsAreOnlyFallbacksAndNeverSplitTheTwoViews() {
        var json = JsonParser.parseString("""
                {"element_id":"yourmod:void", "tooltip_icon":"yourmod:textures/element/void_small.png",
                 "icon":"yourmod:textures/element/void_main.png", "resonance_icon":"yourmod:textures/old.png",
                 "resonance_display_effect":"yourmod:no_registered_effect", "base_element":"FIRE"}
                """).getAsJsonObject();
        var data = CustomElementData.fromJson(json);
        var legacy = ResourceLocation.parse("yourmod:textures/old.png");
        var display = ResourceLocation.parse("yourmod:textures/mob_effect/no_registered_effect.png");
        var base = ElementIconTextures.builtin(ElementType.FIRE);
        var available = new java.util.HashSet<>(Set.of(SMALL, ICON, legacy, display, base));
        for (var expected : java.util.List.of(SMALL, ICON, legacy, display, base)) {
            var textures = ElementIconTextures.resolve(data, available::contains);
            assertEquals(expected, textures.tooltip());
            assertEquals(expected, textures.resonance());
            available.remove(expected);
        }
    }

    @Test
    void validatesJsonAndBuilderTexturePaths() {
        for (String path : Set.of("bad path", "textures/void.png", "mod:foo.png", "mod:textures/a.jpg", "mod:textures/../b.png")) {
            var json = JsonParser.parseString("{\"element_id\":\"mod:test\"}").getAsJsonObject();
            json.addProperty("tooltip_icon", path);
            assertThrows(IllegalArgumentException.class, () -> CustomElementData.fromJson(json), path);
        }
        assertThrows(IllegalArgumentException.class, () -> CustomElementData.builder().elementId(ID)
                .icon(ResourceLocation.parse("mod:invalid")).build());
    }

    private static JsonElement example(String name) throws IOException {
        return JsonParser.parseString(Files.readString(EXAMPLES.resolve("datapack/data/yourmod/" + name + ".json")));
    }

    @Test
    void iconsSurviveNetworkSyncAndAreReplacedOnReload() throws IOException {
        var message = SyncAbloomDataMessage.fromJsonResources(Map.of(ID, example("elemental_types/void")), Map.of(), Map.of());
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (int login = 0; login < 2; login++) {
                SyncAbloomDataMessage.STREAM_CODEC.encode(buffer, message);
                var resource = SyncAbloomDataMessage.STREAM_CODEC.decode(buffer).customElements().getFirst();
                CustomElementProvider.loadFromJsonResources(Map.of(resource.id(), JsonParser.parseString(resource.json())));
                var type = IElementalType.byName(ID.toString()).orElseThrow();
                var data = CustomElementRegistry.getData(type).orElseThrow();
                assertEquals(new ElementIconTextures(SMALL, ICON), ElementIconTextures.resolve(data, ElementIconsTest::present));
                CustomElementProvider.loadFromJsonResources(Map.of(ID, JsonParser.parseString("{\"element_id\":\"yourmod:void\"}")));
                assertNull(CustomElementRegistry.getData(type).orElseThrow().icon());
            }
        } finally {
            buffer.release();
        }
    }

    private static boolean present(ResourceLocation texture) {
        return Files.isRegularFile(EXAMPLES.resolve("resourcepack/assets").resolve(texture.getNamespace()).resolve(texture.getPath()));
    }

    @Test
    void exampleStagesAndArmorUseTheSameElements() throws IOException {
        CustomElementProvider.loadFromJsonResources(Map.of(
                ID, example("elemental_types/void"),
                ResourceLocation.parse("yourmod:frost"), example("elemental_types/frost"),
                ResourceLocation.parse("yourmod:ember"), example("elemental_types/ember")));
        var frost = CustomElementRegistry.byElementName("yourmod:frost").orElseThrow();
        assertEquals("yourmod:textures/element/frost.png",
                ElementIconTextures.resolve(frost, ElementIconsTest::present).tooltip().toString());
        var weapon = ElementalWeaponData.fromJson(example("elemental_weapons/stick").getAsJsonObject());
        var armor = ArmorResistanceData.fromJson(example("armor_resistances/elytra").getAsJsonObject());
        assertEquals(3, weapon.getStages().size());
        assertEquals(3, armor.getResistances().size());
        for (var stage : weapon.getStages()) assertTrue(armor.getResistances().containsKey(stage.getStageElementType().orElseThrow()));
        assertEquals(weapon.getBaseElementType(), ElementalWeaponData.fromJson(
                example("elemental_weapons/blaze_rod").getAsJsonObject()).getBaseElementType());
    }
}
