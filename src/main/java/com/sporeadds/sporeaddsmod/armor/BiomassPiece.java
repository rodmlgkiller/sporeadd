package com.sporeadds.sporeaddsmod.armor;

/**
 * Marks SporeAdds' Biomass Armor items. They extend Spore's upgraded infected exoskeleton, so they keep its defense,
 * glide, wall climbing, night vision, water breathing, jump boost, step, speed and swimming. They give no symbiosis, and
 * Spore's immunities (mycelium, madness) and its 25-block fall cushion check its own items, so only the cushion is added
 * back (see {@link BiomassArmorEvents}).
 */
public interface BiomassPiece {
    BiomassSet set();
}
