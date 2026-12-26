package com.sporeadds.mixin;

import com.Harbinger.Spore.Sentities.Projectile.FleshBomb;
import com.sporeadds.sporeaddsmod.util.BombRadius;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Both impact methods read the radius from the bomb's type: give them this bomb's own (see BombRadius). */
@Mixin(FleshBomb.class)
public abstract class FleshBombRadiusMixin {
    @Redirect(
            method = {"onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;)V",
                      "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V"},
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, remap = false,
                    target = "Lcom/Harbinger/Spore/Sentities/Projectile/FleshBomb$BombType;explosion:I")
    )
    private int sporeadds$ownRadius(FleshBomb.BombType type) {
        return BombRadius.of((FleshBomb) (Object) this);
    }
}
