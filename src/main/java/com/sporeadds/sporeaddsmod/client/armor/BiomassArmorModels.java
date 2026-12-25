package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.armor.BiomassSet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** The armor models, built the first time they are worn and again after a resource reload. Render thread only. */
final class BiomassArmorModels {
    private static final Map<BiomassSet, Optional<BiomassModelData>> DATA = new EnumMap<>(BiomassSet.class);
    private static final Map<BiomassSet, Map<EquipmentSlot, BiomassArmorModel>> MODELS = new EnumMap<>(BiomassSet.class);

    private BiomassArmorModels() {
    }

    /** null if the set's model file is missing or broken. */
    static BiomassModelData data(BiomassSet set) {
        return DATA.computeIfAbsent(set, s -> BiomassModelData.load(Minecraft.getInstance().getResourceManager(), s)).orElse(null);
    }

    static BiomassArmorModel get(BiomassSet set, EquipmentSlot slot) {
        BiomassModelData data = data(set);
        if (data == null) {
            return null;
        }
        return MODELS.computeIfAbsent(set, s -> new EnumMap<>(EquipmentSlot.class))
                .computeIfAbsent(slot, s -> BiomassArmorModel.create(data, s));
    }

    static void clear() {
        DATA.clear();
        MODELS.clear();
    }
}
