package com.sporeadds.sporeaddsmod.util;

import com.Harbinger.Spore.Sentities.Projectile.FleshBomb;
import net.minecraft.nbt.CompoundTag;

/**
 * Spore 2.2.1 gives each bomb type a fixed explosion radius (FleshBomb.BombType) and dropped the per-bomb one,
 * which SporeAdds' bomb menu sets (the radius column of bomb_summoning_menu). It is kept on the bomb's own data,
 * and FleshBombRadiusMixin makes Spore's explosion read it. Spore's own bombs keep their type's radius.
 */
public final class BombRadius {
    private static final String KEY = "SporeAddsBombRadius";

    private BombRadius() {
    }

    public static void set(FleshBomb bomb, int radius) {
        bomb.getPersistentData().putInt(KEY, radius);
    }

    public static int of(FleshBomb bomb) {
        CompoundTag data = bomb.getPersistentData();
        return data.contains(KEY) ? data.getInt(KEY) : bomb.getVariant().getExplosion();
    }
}
