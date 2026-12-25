package com.auranite.abloom.mixins;

import com.auranite.abloom.client.ElementIcons;
import com.auranite.abloom.util.ElementType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draw the custom PNG at the reserved glyph after translation, wrapping and bidi reordering. */
@Mixin(ClientTextTooltip.class)
abstract class ClientTextTooltipMixin {
    @Shadow @Final private FormattedCharSequence text;
    @Unique private static final ResourceLocation abloom$font = ResourceLocation.parse("abloom:elements");

    @Inject(method = "renderText", at = @At("HEAD"))
    private void abloom$drawIcons(Font font, int x, int y, Matrix4f pose,
            MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
        int[] position = {0};
        text.accept((index, style, codepoint) -> {
            int before = position[0]++;
            if (codepoint == 0xE00E && abloom$font.equals(style.getFont()) && style.getInsertion() != null) {
                var type = ElementType.getCustomTypeByName(style.getInsertion()).orElse(null);
                var texture = ElementIcons.tooltip(type);
                if (texture != null) {
                    int[] remaining = {before};
                    FormattedCharSequence prefix = sink -> text.accept((i, s, c) ->
                            remaining[0]-- > 0 && sink.accept(i, s, c));
                    ElementIcons.draw(texture, pose, buffers, x + font.width(prefix), y, 8, 255);
                }
            }
            return true;
        });
    }
}
