package com.sporeadds.sporeaddsmod.armor;

import com.sporeadds.sporeaddsmod.particles.SporeaddParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** What flies off the Biomass Armor: fragments and drops of its own kind, and its sounds. Server side. */
public final class BiomassArmorFx {
    private BiomassArmorFx() {
    }

    private static DustParticleOptions dust(BiomassSet set, float size) {
        int rgb = switch (set) {
            case MUTATED -> 0xCC1212;
            case CAUSTIC -> 0x3FD41A;
            case ABYSSAL -> 0x1F8FD6;
            case GLUTTONOUS -> 0xC8761A;
        };
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size);
    }

    private static ParticleOptions shard(BiomassSet set) {
        return SporeaddParticleTypes.ARMOR_SHARD.get(set).get();
    }

    private static ParticleOptions drip(BiomassSet set) {
        return SporeaddParticleTypes.ARMOR_DRIP.get(set).get();
    }

    /** Extra matter of each kind: gore for the mutated and gluttonous flesh, spray for caustic and abyssal. */
    private static ParticleOptions matter(BiomassSet set) {
        return switch (set) {
            case CAUSTIC -> ParticleTypes.ITEM_SLIME;
            case ABYSSAL -> ParticleTypes.SPLASH;
            case MUTATED, GLUTTONOUS -> {
                var spore = BuiltInRegistries.PARTICLE_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "blood_particle"));
                yield spore instanceof ParticleOptions options ? options : ParticleTypes.DAMAGE_INDICATOR;
            }
        };
    }

    private static SoundEvent crack(BiomassSet set) {
        return switch (set) {
            case MUTATED -> SoundEvents.BONE_BLOCK_BREAK;
            case CAUSTIC -> SoundEvents.SLIME_BLOCK_BREAK;
            case ABYSSAL -> SoundEvents.CORAL_BLOCK_BREAK;
            case GLUTTONOUS -> SoundEvents.HONEY_BLOCK_BREAK;
        };
    }

    private static void send(ServerPlayer player, ParticleOptions particle, int count, double height, double width, double tall, double speed) {
        ((ServerLevel) player.level()).sendParticles(particle, player.getX(), player.getY() + height, player.getZ(), count, width, tall, width, speed);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY() + 1.0D, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /**
     * A hit on the Armor HP: fragments in proportion to it. A caustic weapon hit ({@code quiet}) already has its own acid
     * spray, so it only chips fragments off.
     */
    public static void hit(ServerPlayer player, BiomassSet set, int damage, boolean quiet) {
        send(player, shard(set), Mth.clamp(5 + damage / 3, 5, 28), 1.1D, 0.28D, 0.35D, 0.16D);
        if (!quiet) {
            send(player, dust(set, 0.8F), 45, 1.1D, 0.3D, 0.45D, 0.0D);
            send(player, drip(set), 6, 1.0D, 0.3D, 0.35D, 0.04D);
            send(player, matter(set), 8, 1.1D, 0.25D, 0.3D, 0.08D);
        }
    }

    /** A PCI injection into the armor: it tears. */
    public static void impact(ServerPlayer player, BiomassSet set) {
        send(player, dust(set, 2.0F), 60, 1.6D, 0.35D, 0.4D, 0.0D);
        send(player, shard(set), 30, 1.3D, 0.3D, 0.4D, 0.25D);
        send(player, matter(set), 16, 1.3D, 0.3D, 0.4D, 0.12D);
    }

    /** The armor drops to a worse break stage: a burst of the pieces that came off. */
    public static void stageBreak(ServerPlayer player, BiomassSet set, int stage) {
        send(player, shard(set), 14 + 12 * stage, 1.1D, 0.3D, 0.55D, 0.2D);
        send(player, drip(set), 8 + 4 * stage, 1.0D, 0.3D, 0.5D, 0.05D);
        send(player, matter(set), 6 * stage, 1.0D, 0.3D, 0.45D, 0.1D);
        sound(player, crack(set), 1.0F, 0.75F - 0.07F * stage);
    }

    /** The armor grows back a stage. */
    public static void regrow(ServerPlayer player, BiomassSet set) {
        send(player, dust(set, 0.7F), 30, 1.0D, 0.35D, 0.55D, 0.0D);
        send(player, drip(set), 12, 1.1D, 0.3D, 0.5D, 0.02D);
        sound(player, SoundEvents.SLIME_BLOCK_PLACE, 0.7F, 0.65F);
    }

    /** The Armor HP ran out: the whole armor falls apart. */
    public static void collapse(ServerPlayer player, BiomassSet set) {
        send(player, shard(set), 110, 1.0D, 0.35D, 0.6D, 0.3D);
        send(player, drip(set), 40, 1.0D, 0.4D, 0.6D, 0.1D);
        send(player, matter(set), 40, 1.0D, 0.4D, 0.55D, 0.2D);
        send(player, dust(set, 1.2F), 80, 1.0D, 0.6D, 0.8D, 0.0D);
        send(player, ParticleTypes.SMOKE, 60, 1.0D, 0.55D, 0.7D, 0.01D);
        sound(player, crack(set), 1.4F, 0.5F);
    }

    /** The power (re)forms the armor. */
    public static void activation(ServerPlayer player, BiomassSet set) {
        send(player, dust(set, 0.6F), 70, 1.2D, 0.45D, 0.8D, 0.0D);
        send(player, drip(set), 24, 1.4D, 0.35D, 0.6D, 0.02D);
    }

    /** The gluttonous helmet bursting off. */
    public static void helmetBreak(ServerPlayer player) {
        send(player, shard(BiomassSet.GLUTTONOUS), 40, 1.6D, 0.2D, 0.15D, 0.22D);
        send(player, dust(BiomassSet.GLUTTONOUS, 2.0F), 20, 1.6D, 0.25D, 0.18D, 0.0D);
        send(player, matter(BiomassSet.GLUTTONOUS), 18, 1.6D, 0.2D, 0.15D, 0.1D);
        send(player, drip(BiomassSet.GLUTTONOUS), 14, 1.55D, 0.22D, 0.15D, 0.05D);
    }
}
