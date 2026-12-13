package com.auranite.abloom.client;

import com.auranite.abloom.config.AbloomConfig;
import com.auranite.abloom.handler.DamageNumbersHandler;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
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
        damageColors.put("FIRE", 0xFF5500);
        damageColors.put("PHYSICAL", 0xC0C0C0);
        damageColors.put("WIND", 0x00FFFF);
        damageColors.put("WATER", 0x0080FF);
        damageColors.put("EARTH", 0x8B4513);
        damageColors.put("ICE", 0x00BFFF);
        damageColors.put("ELECTRIC", 0xFF19FF);
        damageColors.put("ENERGY", 0xFFFF00);
        damageColors.put("NATURAL", 0x32CD32);
        damageColors.put("QUANTUM", 0x9400D3);
        damageColors.put("ETHER", 0x24B3A7);
        damageColors.put("LIGHT", 0xFFF1A5);
        damageColors.put("SHADOW", 0x4B0082);
        damageColors.put("PRISMATIC", 0xFFFFFF);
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
        if (!AbloomConfig.areDamageNumbersEnabled()) {
            return;
        }

        float damage = oldHealth - newHealth;
        if (damage <= 0.0F) {
            return;
        }

        Minecraft client = Minecraft.getInstance();

        // Skip if entity is player and player damage is not shown
        if (entity == client.player && !AbloomConfig.areDamageNumbersEnabled()) {
            return;
        }

        ClientLevel world = client.level;
        if (world == null || world != entity.level()) {
            return;
        }

        // Check distance from config
        if (entity.distanceToSqr(client.player) > AbloomConfig.getDamageNumberSpawnRadiusSq()) {
            return;
        }

        // Get particle limit based on settings
        int particleLimit;
        switch ((ParticleStatus) client.options.particles().get()) {
            case ALL -> particleLimit = 256;
            case DECREASED -> particleLimit = 64;
            case MINIMAL -> particleLimit = 16;
            default -> particleLimit = 64;
        }

        // Remove old particles if limit exceeded
        while (this.particles.size() >= particleLimit) {
            TextParticle particle = this.particles.poll();
            if (particle != null) {
                particle.remove();
            }
        }

        TextParticle particle =
                createDamageParticle(world, entity, client.gameRenderer.getMainCamera());

        // Format damage text
        String text = String.format("%.1f", damage);
        if (text.endsWith(".0")) {
            text = text.substring(0, text.length() - 2);
        }
        particle.setText(text);

        // Set color based on damage amount
        if (damage >= 16.0F) {
            particle.setColor(new Color(1.0F, 0.0F, 0.0F, 1.0F));
        } else if (damage >= 8.0F) {
            Color md = new Color(1.0F, 0.0F, 0.0F, 1.0F);
            Color lg = new Color(1.0F, 0.0F, 0.0F, 1.0F);
            particle.setColor(Color.lerp(md, lg, (damage - 8.0F) / 8.0F));
        } else if (damage >= 2.0F) {
            Color sm = new Color(1.0F, 0.67F, 0.0F, 1.0F);
            Color md = new Color(1.0F, 0.0F, 0.0F, 1.0F);
            particle.setColor(Color.lerp(sm, md, (damage - 2.0F) / 6.0F));
        } else {
            particle.setColor(new Color(1.0F, 0.67F, 0.0F, 1.0F));
        }

        this.particles.add(particle);
        client.particleEngine.add(particle);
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
        if (!AbloomConfig.areDamageNumbersEnabled()) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        ClientLevel world = client.level;
        if (world == null) {
            return;
        }

        Entity entity = world.getEntity(entityId);
        if (entity == null || !entity.isAlive()) {
            return;
        }

        // Check distance from config
        if (entity.distanceToSqr(client.player) > AbloomConfig.getDamageNumberSpawnRadiusSq()) {
            return;
        }

        // Get particle limit
        int particleLimit;
        switch ((ParticleStatus) client.options.particles().get()) {
            case ALL -> particleLimit = 256;
            case DECREASED -> particleLimit = 64;
            case MINIMAL -> particleLimit = 16;
            default -> particleLimit = 64;
        }

        // Remove old particles if limit exceeded
        while (this.particles.size() >= particleLimit) {
            TextParticle particle = this.particles.poll();
            if (particle != null) {
                particle.remove();
            }
        }

        TextParticle particle =
                createDamageParticle(world, entity, client.gameRenderer.getMainCamera());

        // Format damage text
        String text = String.format("%.1f", damage);
        if (text.endsWith(".0")) {
            text = text.substring(0, text.length() - 2);
        }
        if (isMultiCrit) {
            text += "!!!";
        } else if (isCrit) {
            text += "!!";
        }
        particle.setText(text);

        // Set color based on resistance: pale (desaturated) if resistance >= 50%
        if (resistancePercent >= 50.0f) {
            // Pale/desaturated version of the element color
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;
            float pale = 0.35f;
            particle.setColor(
                    new Color(
                            r / 255.0F * pale + 0.65f * 1.0F,
                            g / 255.0F * pale + 0.65f * 1.0F,
                            b / 255.0F * pale + 0.65f * 1.0F,
                            1.0F));
        } else if (color == -1 || (elementType != null && elementType.name().equals("PRISMATIC"))) {
            // Prismatic - rainbow effect handled in particle render
            particle.setColor(new Color(1.0F, 1.0F, 1.0F, 1.0F));
            particle.setPrismatic(true);
        } else {
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;
            particle.setColor(new Color(r / 255.0F, g / 255.0F, b / 255.0F, 1.0F));
        }

        // Set break shimmer from packet flag
        if (hasBreak) {
            particle.setBreak(true);
        }

        this.particles.add(particle);
        client.particleEngine.add(particle);
    }

    @Override
    public void spawnStatusText(int entityId, @NotNull Component textComponent, int color) {
        if (!AbloomConfig.areStatusTextsEnabled()) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        ClientLevel world = client.level;
        if (world == null) {
            return;
        }

        Entity entity = world.getEntity(entityId);
        if (entity == null || !entity.isAlive()) {
            return;
        }

        // Check distance from config
        if (entity.distanceToSqr(client.player) > AbloomConfig.getDamageNumberSpawnRadiusSq()) {
            return;
        }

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
        particle.setColor(
                new Color(
                        ((color >> 16) & 0xFF) / 255.0F,
                        ((color >> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F,
                        1.0F));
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
        private double spawnX, spawnY, spawnZ;
        private double verticalOffset = 0.0;
        private static final double STATUS_FLOAT_SPEED = 0.15;
        private static final double STATUS_FLOAT_AMPLITUDE = 0.02;

        public StatusTextParticle(ClientLevel world, Vec3 pos, Vec3 velocity) {
            super(world, pos, velocity);
            this.lifetime = 50;
            this.friction = 1.0F;
            this.spawnX = pos.x;
            this.spawnY = pos.y;
            this.spawnZ = pos.z;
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
