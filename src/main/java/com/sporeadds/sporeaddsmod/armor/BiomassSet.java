package com.sporeadds.sporeaddsmod.armor;

import com.sporeadds.sporeaddsmod.Powers.Poder12Variants;
import net.minecraft.world.entity.player.Player;

/** The four looks of the Kommandant's Biomass Armor, one per subclass ("mutated" is the plain Kommandant). */
public enum BiomassSet {
    MUTATED("mutated"),
    CAUSTIC("caustic"),
    ABYSSAL("abyssal"),
    GLUTTONOUS("gluttonous");

    private final String id;

    BiomassSet(String id) {
        this.id = id;
    }

    /** Used in item ids, model and texture file names and particle ids. */
    public String id() {
        return id;
    }

    public static BiomassSet of(Player player) {
        if (Poder12Variants.isCaustic(player)) {
            return CAUSTIC;
        }
        if (Poder12Variants.isAbyssal(player)) {
            return ABYSSAL;
        }
        if (Poder12Variants.isgluttonous(player)) {
            return GLUTTONOUS;
        }
        return MUTATED;
    }
}
