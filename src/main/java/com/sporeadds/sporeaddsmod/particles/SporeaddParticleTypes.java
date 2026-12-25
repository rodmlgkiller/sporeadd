package com.sporeadds.sporeaddsmod.particles;

import com.sporeadds.sporeaddsmod.armor.BiomassSet;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleType;

public class SporeaddParticleTypes {
    public static final DeferredRegister<ParticleType<?>> REGISTRY =
            DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, "sporeadd");

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HORIZONTAL =
            REGISTRY.register("horizontal", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VERTICAL =
            REGISTRY.register("vertical", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, ParticleType<GoreParticleData>> GORE =
            REGISTRY.register("gore", () -> new GoreParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ELECTRICITY =
            REGISTRY.register("electricity", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GAS =
            REGISTRY.register("gas", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GAS_SMALL =
            REGISTRY.register("gas_small", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RAIN =
            REGISTRY.register("rain", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RAIN_SPLASH =
            REGISTRY.register("rain_splash", () -> new SimpleParticleType(false));

    /** Fragments that break off the Biomass Armor, one kind per armor set. */
    public static final Map<BiomassSet, DeferredHolder<ParticleType<?>, SimpleParticleType>> ARMOR_SHARD = armorParticles("armor_shard_");
    /** Drops that fall off the Biomass Armor, one kind per armor set. */
    public static final Map<BiomassSet, DeferredHolder<ParticleType<?>, SimpleParticleType>> ARMOR_DRIP = armorParticles("armor_drip_");

    private static Map<BiomassSet, DeferredHolder<ParticleType<?>, SimpleParticleType>> armorParticles(String prefix) {
        Map<BiomassSet, DeferredHolder<ParticleType<?>, SimpleParticleType>> types = new EnumMap<>(BiomassSet.class);
        for (BiomassSet set : BiomassSet.values()) {
            types.put(set, REGISTRY.register(prefix + set.id(), () -> new SimpleParticleType(false)));
        }
        return types;
    }
}