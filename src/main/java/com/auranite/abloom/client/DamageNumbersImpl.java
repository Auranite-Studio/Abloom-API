package com.auranite.abloom.client;

import com.auranite.abloom.config.AbloomConfig;
import com.auranite.abloom.handler.DamageNumbersHandler;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DamageNumbersImpl implements DamageNumbersHandler {
    private final Deque<TextParticle> particles = new ArrayDeque<>();
    private final Map<String, Integer> damageColors = new HashMap<>();
    // Track vertical offset per entity for status texts to prevent overlapping
    static final Map<Integer, Double> statusTextOffsets = new ConcurrentHashMap<>();
    private static final double STATUS_TEXT_VERTICAL_SPACING = 0.3;

    public DamageNumbersImpl() {
        initDefaultColors();
    }

    private void initDefaultColors() {
        for (var type : com.auranite.abloom.util.ElementType.values()) {
            damageColors.put(type.name(), com.auranite.abloom.handler.ElementDamageHandler.getDamageColor(type) & 0xFFFFFF);
        }
    }

    void clearParticles() {
        particles.clear();
        statusTextOffsets.clear();
        TextParticle.clearVisible();
    }

    private static boolean visible(Minecraft client, Entity entity) {
        return entity != null && client.player != null && client.level == entity.level()
                && entity.distanceToSqr(client.player) <= AbloomConfig.getDamageNumberSpawnRadiusSq();
    }

    private void show(Minecraft client, Entity entity, float amount, String suffix, Color color,
            boolean prismatic, boolean broken, @Nullable IElementalType type) {
        int limit = switch (client.options.particles().get()) {
            case ALL -> 256;
            case DECREASED -> 64;
            case MINIMAL -> 16;
        };
        while (particles.size() >= limit) particles.removeFirst().remove();
        var particle = createDamageParticle(client.level, entity, client.gameRenderer.getMainCamera());
        String text = String.format("%.1f", amount);
        if (text.endsWith(".0")) text = text.substring(0, text.length() - 2);
        particle.setText(text + suffix);
        if (type != null && AbloomConfig.areDamageIconsEnabled()) particle.setIcon(ElementIcons.damage(type));
        particle.setColor(color);
        particle.setPrismatic(prismatic);
        particle.setBreak(broken);
        particles.addLast(particle);
        client.particleEngine.add(particle);
    }

    private static TextParticle createDamageParticle(
            ClientLevel world, Entity entity, Camera camera) {
        RandomSource random = world.random;
        Vec3 sideways = new Vec3(camera.getLeftVector());
        double sideOffset = (random.nextDouble() - 0.5) * 0.6;
        double sideSpeed =
                (0.06 + random.nextDouble() * 0.08) * (random.nextBoolean() ? 1.0 : -1.0);
        double upwardSpeed = 0.3 + random.nextDouble() * 0.1;

        Vec3 position =
                entity.position()
                        .add(0.0, entity.getBbHeight() + 0.25 + random.nextDouble() * 0.2, 0.0)
                        .add(sideways.scale(sideOffset));
        Vec3 velocity =
                entity.getDeltaMovement()
                        .multiply(0.25, 0.0, 0.25)
                        .add(sideways.scale(sideSpeed))
                        .add(0.0, upwardSpeed, 0.0)
                        .scale(0.60);

        TextParticle particle = new TextParticle(world, position, Vec3.ZERO);
        // Apply the chosen velocity after Particle's constructor randomizes and normalizes it.
        particle.setParticleSpeed(velocity.x, velocity.y, velocity.z);
        return particle;
    }

    @Override
    public void onEntityHealthChange(
            @NotNull LivingEntity entity, float oldHealth, float newHealth) {
        var client = Minecraft.getInstance();
        float damage = oldHealth - newHealth;
        if (damage <= 0 || !AbloomConfig.areDamageNumbersEnabled() || !visible(client, entity)) return;
        var color = Color.lerp(new Color(1f, 0.67f, 0f, 1f), new Color(1f, 0f, 0f, 1f),
                Math.clamp((damage - 2f) / 6f, 0f, 1f));
        show(client, entity, damage, "", color, false, false, null);
    }

    @Override
    public void spawnDamageNumber(
            int entityId,
            float damage,
            @Nullable IElementalType elementType,
            int color,
            boolean isCrit,
            boolean hasBreak,
            boolean isMultiCrit,
            float resistancePercent) {
        var client = Minecraft.getInstance();
        if (client.level == null || !AbloomConfig.areDamageNumbersEnabled()) return;
        var entity = client.level.getEntity(entityId);
        if (!visible(client, entity) || !entity.isAlive()) return;
        boolean pale = resistancePercent >= 50f;
        boolean prismatic = !pale && (color == -1 || elementType == com.auranite.abloom.util.ElementType.PRISMATIC);
        var white = new Color(0xFFFFFFFF);
        var tint = prismatic ? white : new Color(0xFF000000 | color);
        if (pale) tint = Color.lerp(tint, white, 0.65f);
        show(client, entity, damage, isMultiCrit ? "!!!" : isCrit ? "!!" : "", tint, prismatic, hasBreak, elementType);
    }

    @Override
    public void spawnStatusText(int entityId, @NotNull Component textComponent, int color) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel world = client.level;
        if (world == null || !AbloomConfig.areStatusTextsEnabled()) return;
        Entity entity = world.getEntity(entityId);
        if (!visible(client, entity) || !entity.isAlive()) return;

        // Calculate vertical offset to prevent overlapping status texts
        double yOffset = DamageNumbersImpl.statusTextOffsets.getOrDefault(entityId, 0.0);
        DamageNumbersImpl.statusTextOffsets.merge(
                entityId, STATUS_TEXT_VERTICAL_SPACING, Double::sum);

        // Create status text particle with offset position
        StatusTextParticle particle =
                new StatusTextParticle(
                        world,
                        entity.position()
                                .add(0.0F, entity.getBbHeight() + 1.2F + (float) yOffset, 0.0F),
                        entity.getDeltaMovement(),
                        yOffset);

        particle.setText(textComponent.getString());
        particle.setColor(new Color(0xFF000000 | color));
        particle.setStatusText(true);
        particle.setTargetEntityId(entityId);

        client.particleEngine.add(particle);
    }

    public int getDamageColor(@Nullable IElementalType type) {
        if (type == null) return 0xFFFFFF;
        if (type.name().equals("PRISMATIC")) return -1;

        // Check custom element registry first
        int customColor = com.auranite.abloom.registries.CustomElementRegistry.getColor(type);
        if (customColor != 0xFFFFFF || type.isCustom()) {
            return customColor;
        }

        return damageColors.getOrDefault(type.name(), 0xFFFFFF);
    }

    public void setDamageColor(IElementalType type, int color) {
        damageColors.put(type.name(), color);
    }

    public Map<String, Integer> getAllDamageColors() {
        return new HashMap<>(damageColors);
    }

    /** Particle for status texts with shimmer effect */
    public static class StatusTextParticle extends TextParticle {
        private boolean isStatusText = false;
        private int ticksAlive = 0;
        private double floatPhase = 0.0;
        private int originalColor = 0xFFFFFF;
        private int targetEntityId = -1;
        private double verticalOffset = 0.0;
        private static final double STATUS_FLOAT_SPEED = 0.15;
        private static final double STATUS_FLOAT_AMPLITUDE = 0.02;

        public StatusTextParticle(ClientLevel world, Vec3 pos, Vec3 velocity) {
            super(world, pos, velocity);
            this.lifetime = 50;
            this.friction = 1.0F;
        }

        public StatusTextParticle(
                ClientLevel world, Vec3 pos, Vec3 velocity, double verticalOffset) {
            this(world, pos, velocity);
            this.verticalOffset = verticalOffset;
        }

        public void setStatusText(boolean status) {
            this.isStatusText = status;
            if (status) {
                this.originalColor =
                        new Color(this.rCol, this.gCol, this.bCol, this.alpha).getValue();
            }
        }

        public void setVerticalOffset(double offset) {
            this.verticalOffset = offset;
        }

        @Override
        public void tick() {
            // Don't call super.tick() - we control position manually
            // Update xo/yo/zo for smooth interpolation
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.ticksAlive++;

            if (this.ticksAlive >= this.lifetime) {
                // Reset vertical offset for this entity when particle expires
                if (targetEntityId >= 0) {
                    DamageNumbersImpl.statusTextOffsets.remove(targetEntityId);
                }
                this.remove();
                return;
            }

            if (this.isStatusText && this.level != null && this.targetEntityId >= 0) {
                this.floatPhase += STATUS_FLOAT_SPEED;

                // Follow the target entity
                Entity target = this.level.getEntity(this.targetEntityId);
                if (target != null && target.isAlive()) {
                    double targetY = target.getY() + target.getBbHeight() + 1.2 + verticalOffset;
                    double targetX = target.getX();
                    double targetZ = target.getZ();

                    // Smoothly interpolate towards target position
                    double dx = targetX - this.x;
                    double dy = targetY - this.y;
                    double dz = targetZ - this.z;
                    this.x += dx * 0.5;
                    this.y += dy * 0.5;
                    this.z += dz * 0.5;

                    // Add gentle bobbing motion (old implementation)
                    this.y += Math.sin(this.floatPhase) * STATUS_FLOAT_AMPLITUDE;
                }
            }
        }

        public void setTargetEntityId(int entityId) {
            this.targetEntityId = entityId;
        }

        @Override
        public void render(
                com.mojang.blaze3d.vertex.VertexConsumer vertexConsumer,
                net.minecraft.client.Camera camera,
                float tickDelta) {
            if (this.isStatusText && this.originalColor != 0) {
                // Old formula: pulse = (Math.sin(floatPhase * 2) + 1) / 2
                float pulse = (float) (Math.sin(this.floatPhase * 2) + 1) / 2;
                int r = (this.originalColor >> 16) & 0xFF;
                int g = (this.originalColor >> 8) & 0xFF;
                int b = this.originalColor & 0xFF;
                // Old formula: shimmer = color + (255 - color) * pulse * 0.5
                int shimmerR = (int) (r + (255 - r) * pulse * 0.5);
                int shimmerG = (int) (g + (255 - g) * pulse * 0.5);
                int shimmerB = (int) (b + (255 - b) * pulse * 0.5);
                this.rCol = shimmerR / 255.0F;
                this.gCol = shimmerG / 255.0F;
                this.bCol = shimmerB / 255.0F;
            }
            super.render(vertexConsumer, camera, tickDelta);
        }
    }
}
