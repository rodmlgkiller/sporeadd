package com.sporeadds.sporeaddsmod.Powers;

import net.minecraft.core.Holder;

import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import net.neoforged.neoforge.event.tick.ServerTickEvent;

import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import net.neoforged.fml.common.EventBusSubscriber;

import net.minecraft.core.registries.BuiltInRegistries;

import com.Harbinger.Spore.Sentities.Utility.ScentEntity;
import com.Harbinger.Spore.Sitems.PCI;
import com.sporeadds.sporeaddsmod.PlayerData.PlayerDataProvider;
import com.sporeadds.sporeaddsmod.armor.BiomassArmor;
import com.sporeadds.sporeaddsmod.armor.BiomassArmorFx;
import com.sporeadds.sporeaddsmod.armor.BiomassPiece;
import com.sporeadds.sporeaddsmod.armor.BiomassSet;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.sporeadds.sporeaddsmod.config.KommandantAdvancedConfig;
import com.sporeadds.sporeaddsmod.effects.effects;
import com.sporeadds.sporeaddsmod.level.PlayerLevelProvider;
import com.sporeadds.sporeaddsmod.spore.PlayerSporeProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = "sporeadd", bus = EventBusSubscriber.Bus.GAME)
public class Poder12 {
    // Biomass cost, PCI numbers, Armor HP and damage rules are configurable (power_12_biomass_armor in the config).

    private static final ResourceLocation ARMOR_HP_KBRES_UUID = ResourceLocation.fromNamespaceAndPath("sporeadd", "poder12_armor_hp_kbres_uuid");
    private static final Map<UUID, Integer> PREVIOUS_ARMOR_HP = new HashMap<>();
    private static final Map<UUID, Long> SCENT_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Boolean> gluttonous_HELM_BROKEN = new HashMap<>();
    private static final Map<UUID, Long> gluttonous_HELM_RESTORE_TIMERS = new HashMap<>();
    private static final Map<UUID, Boolean> gluttonous_CRITICAL_TRIGGERED = new HashMap<>();
    /** Break stage the worn pieces were last drawn at, to know when to play the crack or the regrowth. */
    private static final Map<UUID, Integer> LAST_STAGE = new HashMap<>();

    private static ItemStack getDamageableWeapon(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        Entity directEntity = event.getSource().getDirectEntity();

        if (!(attacker instanceof LivingEntity livingAttacker)) {
            return ItemStack.EMPTY;
        }

        if (attacker != directEntity) {
            return ItemStack.EMPTY;
        }

        ItemStack weapon = livingAttacker.getMainHandItem();
        if (weapon.isEmpty() || !weapon.isDamageableItem()) {
            return ItemStack.EMPTY;
        }

        return weapon;
    }

    private static boolean shouldSuppressRedParticles(ServerPlayer player, LivingIncomingDamageEvent event) {
        if (!Poder12Variants.isCaustic(player)) return false;
        return !getDamageableWeapon(event).isEmpty();
    }

    /**
     * Takes off the armor the player is wearing before the power puts its own pieces on. The old pieces are thrown on
     * the ground (default) or moved to the inventory, see equipment.previous_armor_mode in the config. Leftover power
     * pieces just fall apart.
     */
    private static void dropArmorSlots(ServerPlayer player) {
        for (EquipmentSlot slot : BiomassArmor.SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!BiomassArmor.isWornPowerPiece(stack)) {
                Poder12Variants.storeOrRemember(player, stack, slot);
            }
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    /**
     * Removes the power's armor when the Armor HP runs out. Only the power's own pieces go: anything else the player
     * wears (a helmet put on while the gluttonous one was off, say) stays. With equip_armor_pieces on, the armor set
     * aside in REMEMBER mode goes back on.
     */
    private static void clearPowerArmorSlots(ServerPlayer player) {
        BiomassArmor.removeFrom(player);
        if (Poder12Variants.equipsArmorPieces()) {
            Poder12Variants.restoreRememberedArmor(player);
        }
    }

    private static void equipPowerArmor(ServerPlayer player, int armorHp) {
        BiomassSet set = BiomassSet.of(player);
        int stage = BiomassArmor.stageFor(armorHp, Poder12Variants.getMaxArmor(player), 0);

        for (EquipmentSlot slot : BiomassArmor.SLOTS) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!worn.isEmpty() && !BiomassArmor.isWornPowerPiece(worn)) {
                // Put on after the last activation: set aside like any other armor, never overwritten.
                Poder12Variants.storeOrRemember(player, worn, slot);
            }
            player.setItemSlot(slot, BiomassArmor.create(player.level().registryAccess(), set, slot, stage));
        }
        LAST_STAGE.put(player.getUUID(), stage);

        player.inventoryMenu.broadcastChanges();
        player.getInventory().setChanged();
    }

    /**
     * Keeps the worn power pieces in step: their look follows the Armor HP (cracking as it falls, growing back as it
     * returns) and their set follows the subclass. Old Spore pieces from before this armor become the new ones.
     */
    private static void syncArmorPieces(ServerPlayer player, int armorHp) {
        UUID id = player.getUUID();
        BiomassSet set = BiomassSet.of(player);
        Integer last = LAST_STAGE.get(id);
        boolean wearing = false;
        boolean rebuild = false;
        for (EquipmentSlot slot : BiomassArmor.SLOTS) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!BiomassArmor.isWornPowerPiece(worn)) {
                continue;
            }
            wearing = true;
            if (last == null) {
                last = BiomassArmor.stageOf(worn); // after a relog: no burst for the stage it already had
            }
            rebuild |= !(worn.getItem() instanceof BiomassPiece piece && piece.set() == set);
        }
        if (!wearing) {
            LAST_STAGE.remove(id);
            return;
        }

        int stage = BiomassArmor.stageFor(armorHp, Poder12Variants.getMaxArmor(player), last);
        boolean changed = false;
        for (EquipmentSlot slot : BiomassArmor.SLOTS) {
            ItemStack worn = player.getItemBySlot(slot);
            if (BiomassArmor.isWornPowerPiece(worn)) {
                if (worn.getItem() instanceof BiomassPiece piece && piece.set() == set) {
                    changed |= BiomassArmor.stageOf(worn) != stage;
                    BiomassArmor.setStage(worn, stage);
                    continue;
                }
            } else if (!rebuild || !worn.isEmpty()
                    || (slot == EquipmentSlot.HEAD && set == BiomassSet.GLUTTONOUS
                    && Poder12Variants.isgluttonousHelmetBroken(player, gluttonous_HELM_BROKEN))) {
                continue;
            }
            // Another set (a class change) or old pieces: build this one anew, filling a gap the old armor had.
            player.setItemSlot(slot, BiomassArmor.create(player.level().registryAccess(), set, slot, stage));
            changed = true;
        }

        if (stage > last) {
            BiomassArmorFx.stageBreak(player, set, stage);
        } else if (stage < last) {
            BiomassArmorFx.regrow(player, set);
        }
        LAST_STAGE.put(id, stage);
        if (changed) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    /** The helmet is gone but the rest of the power's armor is on: it broke before a restart forgot it. */
    private static boolean helmetLost(ServerPlayer player) {
        return !BiomassArmor.isWornPowerPiece(player.getItemBySlot(EquipmentSlot.HEAD))
                && BiomassArmor.isWornPowerPiece(player.getItemBySlot(EquipmentSlot.CHEST))
                && BiomassArmor.isWornPowerPiece(player.getItemBySlot(EquipmentSlot.LEGS))
                && BiomassArmor.isWornPowerPiece(player.getItemBySlot(EquipmentSlot.FEET));
    }

    private static void removeKnockbackBonus(ServerPlayer player) {
        var attr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (attr != null) {
            attr.removeModifier(ARMOR_HP_KBRES_UUID);
        }
    }

    private static void forget(UUID playerId) {
        PREVIOUS_ARMOR_HP.remove(playerId);
        LAST_STAGE.remove(playerId);
        gluttonous_HELM_BROKEN.remove(playerId);
        gluttonous_HELM_RESTORE_TIMERS.remove(playerId);
        gluttonous_CRITICAL_TRIGGERED.remove(playerId);
    }

    /** Dying takes the power's armor apart: it never drops, and its Armor HP goes with it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        BiomassArmor.removeFrom(player);
        PlayerDataProvider.PLAYER_DATA.get(player).ifPresent(data -> {
            if (data.getArmorHp() > 0) {
                data.setArmorHpAndSync(0, player);
            }
        });
        removeKnockbackBonus(player);
        forget(player.getUUID());
    }

    /** With keepInventory, armor set aside in REMEMBER mode goes back on: the power's armor is gone. */
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player
                && Poder12Variants.equipsArmorPieces()) {
            Poder12Variants.restoreRememberedArmor(player);
        }
    }

    public static void activate(ServerPlayer player) {
        PlayerSporeProvider.PLAYER_CAP.get(player).ifPresent(spore -> {
            int currentSpore = spore.getSpore();
            int sporeCost = KommandantAdvancedConfig.ARMOR_BIOMASS_COST.get();
            if (currentSpore < sporeCost) {
                player.sendSystemMessage(Component.literal("§4Not enough biomass"));
                return;
            }

            spore.subSpore(sporeCost);

            PlayerDataProvider.PLAYER_DATA.get(player).ifPresent(data -> {
                // equip_armor_pieces off = the power never touches the player's own armor.
                boolean equipPieces = Poder12Variants.equipsArmorPieces();
                if (equipPieces && data.getArmorHp() == 0) {
                    dropArmorSlots(player);
                }

                int maxArmor = Poder12Variants.getEffectiveArmorCap(player);
                data.setArmorHp(maxArmor);
                data.setArmorHpAndSync(maxArmor, player);
                PREVIOUS_ARMOR_HP.put(player.getUUID(), maxArmor);

                var attr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                if (attr != null) {
                    attr.removeModifier(ARMOR_HP_KBRES_UUID);
                    double knockbackResistance = KommandantAdvancedConfig.ARMOR_KNOCKBACK_RESISTANCE.get();
                    if (data.getArmorHp() > 0 && knockbackResistance > 0.0D) {
                        attr.addPermanentModifier(
                                new AttributeModifier(
                                        ARMOR_HP_KBRES_UUID,
                                        knockbackResistance,
                                        AttributeModifier.Operation.ADD_VALUE
                                )
                        );
                    }
                }

                if (equipPieces) {
                    equipPowerArmor(player, maxArmor);
                }

                if (Poder12Variants.isgluttonous(player) && maxArmor <= Poder12Variants.gluttonousHelmBreakThreshold()) {
                    Poder12Variants.breakgluttonousHelmet(player, gluttonous_HELM_BROKEN, gluttonous_HELM_RESTORE_TIMERS, true);
                } else {
                    Poder12Variants.setgluttonousHelmetBroken(player, gluttonous_HELM_BROKEN, false);
                    gluttonous_HELM_RESTORE_TIMERS.remove(player.getUUID());
                }

                ServerLevel serverLevel = (ServerLevel) player.level();
                BiomassArmorFx.activation(player, BiomassSet.of(player));

                serverLevel.playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("spore", "calamity_damage")),
                        SoundSource.PLAYERS,
                        1.0F, 0.01F
                );
            });
        });
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        MobEffectInstance effectInstance = event.getEffectInstance();
        if (effectInstance == null) return;
        if (effectInstance.getEffect() != MobEffects.HEAL) return;

        PlayerDataProvider.PLAYER_DATA.get(player).ifPresent(data -> {
            if (data.getArmorHp() <= 0) return;

            int amplifier = Math.max(0, effectInstance.getAmplifier());
            int durationTicks = Math.max(1, effectInstance.getDuration());

            int instantHealBase = 4 * (amplifier + 1);
            int armorRepair = instantHealBase * 5;
            armorRepair += Math.max(0, durationTicks / 20);

            int currentArmor = data.getArmorHp();
            int maxArmor = Poder12Variants.getEffectiveArmorCap(player);
            int newArmor = Math.min(maxArmor, currentArmor + armorRepair);

            if (newArmor != currentArmor) {
                data.setArmorHpAndSync(newArmor, player);
                PREVIOUS_ARMOR_HP.put(player.getUUID(), newArmor);
            }

            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        });
    }

    @SubscribeEvent
    public static void onPlayerDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().equals(player.level().damageSources().starve())) return;
        // El daño que ignora invulnerabilidad (/kill, vacío, castigo del Proto...) no lo absorbe la armadura.
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        PlayerDataProvider.PLAYER_DATA.get(player).ifPresent(data -> {
            int armorHp = data.getArmorHp();
            if (armorHp <= 0) return;

            if (event.getSource().getEntity() instanceof Player attacker) {
                ItemStack weapon = attacker.getMainHandItem();

                if (weapon.getItem() instanceof PCI pci
                        && pci.getCharge(weapon) > 0
                        && !attacker.getCooldowns().isOnCooldown(pci)) {

                    int charge = pci.getCharge(weapon);
                    int pciDamagePerCharge = KommandantAdvancedConfig.ARMOR_PCI_DAMAGE_PER_CHARGE.get();
                    int maxAllowedArmorDamage = Math.max(1,
                            (int) Math.floor(Poder12Variants.getMaxArmor(player) * KommandantAdvancedConfig.ARMOR_PCI_MAX_FRACTION.get()));

                    int chargesToUse = (int) Math.floor((float) maxAllowedArmorDamage / pciDamagePerCharge);
                    if (chargesToUse <= 0) {
                        chargesToUse = 1;
                    }

                    chargesToUse = Math.min(chargesToUse, charge);

                    int armorDamage = chargesToUse * pciDamagePerCharge;
                    armorDamage = Math.min(armorDamage, maxAllowedArmorDamage);
                    armorDamage = Math.min(armorDamage, armorHp);

                    if (armorDamage > 0) {
                        int newArmorHp = Math.max(0, armorHp - armorDamage);
                        data.setArmorHpAndSync(newArmorHp, player);

                        pci.setCharge(weapon, charge - chargesToUse);
                        player.setTicksFrozen(KommandantAdvancedConfig.ARMOR_PCI_FREEZE_TICKS.get());
                        attacker.getCooldowns().addCooldown(pci, Math.max(KommandantAdvancedConfig.ARMOR_PCI_MIN_COOLDOWN.get(),
                                chargesToUse * KommandantAdvancedConfig.ARMOR_PCI_COOLDOWN_PER_CHARGE.get()));
                        pci.playSound(attacker);

                        event.setAmount(0.0F);
                        event.setCanceled(true);

                        boolean suppressRed = shouldSuppressRedParticles(player, event);
                        if (!suppressRed) {
                            BiomassArmorFx.impact(player, BiomassSet.of(player));
                        }
                        return;
                    }
                }
            }

            float dmg = event.getAmount();

            if (player.hasEffect(effects.EXQUISITE_CUISINE)) {
                dmg *= KommandantAdvancedConfig.ARMOR_CUISINE_MULTIPLIER.get().floatValue();
            }

            if (Poder12Variants.isgluttonous(player)
                    && Poder12Variants.isgluttonousHelmetBroken(player, gluttonous_HELM_BROKEN)) {
                dmg *= Poder12Variants.gluttonousBrokenHelmDamageMultiplier();
            }

            // Optional (off by default): the hit is first reduced by the player's own armor points and toughness.
            if (KommandantAdvancedConfig.ARMOR_VANILLA_REDUCTION.get()) {
                dmg = Poder12Variants.applyVanillaArmor(player, event.getSource(), dmg);
            }

            float resistancePerLevel = KommandantAdvancedConfig.ARMOR_RESISTANCE_PER_LEVEL.get().floatValue();
            MobEffectInstance resistanceEffect = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (resistanceEffect != null) {
                float reductionPercentage = Math.min((resistanceEffect.getAmplifier() + 1) * resistancePerLevel, 1.0F);
                dmg = dmg * (1.0F - reductionPercentage);
            }

            // Optional extra reduction on every hit (0 by default = none).
            float extraReduction = KommandantAdvancedConfig.ARMOR_DAMAGE_REDUCTION.get().floatValue();
            if (extraReduction > 0.0F) {
                dmg = dmg * (1.0F - extraReduction);
            }

            int dmgInt = Math.max(KommandantAdvancedConfig.ARMOR_MIN_DAMAGE.get(), Math.round(dmg));

            if (resistanceEffect != null && (resistanceEffect.getAmplifier() + 1) * resistancePerLevel >= 1.0F) {
                dmgInt = 0;
            }

            int newArmorHp = Math.max(0, armorHp - dmgInt);
            data.setArmorHpAndSync(newArmorHp, player);

            event.setAmount(0);
            event.setCanceled(true);

            if (dmgInt > 0) {
                ServerLevel serverLevel = (ServerLevel) player.level();

                boolean isSelfGenericActivation =
                        event.getSource().equals(player.level().damageSources().generic()) && dmgInt == 1;
                boolean suppressRed = shouldSuppressRedParticles(player, event);

                if (!isSelfGenericActivation) {
                    BiomassArmorFx.hit(player, BiomassSet.of(player), dmgInt, suppressRed);
                }

                if (!isSelfGenericActivation && !suppressRed) {
                    serverLevel.playSound(
                            null,
                            player.getX(), player.getY(), player.getZ(),
                            BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("spore", "calamity_damage")),
                            SoundSource.PLAYERS,
                            1.0F, 0.01F
                    );
                }

                if (dmgInt > 20
                        && Poder12Variants.isgluttonous(player)
                        && !event.getSource().equals(player.level().damageSources().fall())) {
                    boolean isPhase3 = newArmorHp < KommandantAdvancedConfig.GLUTTONOUS_LOW_HP.get();
                    long currentTime = serverLevel.getGameTime();
                    long lastTrigger = SCENT_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
                    long cooldownTicks = isPhase3
                            ? KommandantAdvancedConfig.GLUTTONOUS_SCENT_COOLDOWN_LOW.get()
                            : KommandantAdvancedConfig.GLUTTONOUS_SCENT_COOLDOWN.get();

                    if (currentTime - lastTrigger >= cooldownTicks) {
                        SCENT_COOLDOWNS.put(player.getUUID(), currentTime);
                        NeoForge.EVENT_BUS.register(new ScentSpawnTask(player, serverLevel, isPhase3));

                        serverLevel.playSound(
                                null,
                                player.getX(), player.getY(), player.getZ(),
                                BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("spore", "evolve_hurt")),
                                SoundSource.PLAYERS,
                                1.0F, 1.0F
                        );
                    }
                }
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        PlayerDataProvider.PLAYER_DATA.get(serverPlayer).ifPresent(data -> {
            int currentHp = data.getArmorHp();
            UUID playerId = serverPlayer.getUUID();
            int previousHp = PREVIOUS_ARMOR_HP.getOrDefault(playerId, 0);

            if (previousHp > 0 && currentHp <= 0) {
                ServerLevel serverLevel = (ServerLevel) serverPlayer.level();

                serverLevel.playSound(
                        null,
                        serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                        BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("spore", "hyper_damage")),
                        SoundSource.PLAYERS,
                        10.0F, 0.1F
                );

                serverLevel.playSound(
                        null,
                        serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                        BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("minecraft", "entity.item.break")),
                        SoundSource.PLAYERS,
                        1.0F, 0.7F
                );

                BiomassArmorFx.collapse(serverPlayer, BiomassSet.of(serverPlayer));

                clearPowerArmorSlots(serverPlayer);

                serverPlayer.inventoryMenu.broadcastChanges();
                serverPlayer.getInventory().setChanged();

                removeKnockbackBonus(serverPlayer);
                forget(playerId);

                if (Poder12Variants.isgluttonous(serverPlayer)) {
                    PlayerLevelProvider.PLAYER_LVL.get(serverPlayer).ifPresent(levelData -> {
                        int currentLevel = levelData.getLevel();
                        if (currentLevel > 0) {
                            levelData.setLevel(currentLevel - 1);
                            serverPlayer.sendSystemMessage(
                                    Component.translatable("message.sporeadd.power13.grow_weaker")
                                            .withStyle(ChatFormatting.RED)
                            );
                        }
                    });
                }

                serverPlayer.sendSystemMessage(
                        Component.translatable("message.sporeadd.general.armor_collapsed")
                                .withStyle(ChatFormatting.DARK_RED)
                );
            }

            PREVIOUS_ARMOR_HP.put(playerId, currentHp);

            if (currentHp > 0) {
                if (Poder12Variants.isAbyssal(serverPlayer)) {
                    Poder12Variants.applyAbyssalPassive(serverPlayer);
                }

                boolean isgluttonous = Poder12Variants.isgluttonous(serverPlayer);
                boolean equipPieces = Poder12Variants.equipsArmorPieces();
                if (equipPieces) {
                    if (isgluttonous && !Poder12Variants.isgluttonousHelmetBroken(serverPlayer, gluttonous_HELM_BROKEN)
                            && helmetLost(serverPlayer)) {
                        gluttonous_HELM_BROKEN.put(playerId, true);
                        if (currentHp <= Poder12Variants.gluttonousHelmBreakThreshold()) {
                            gluttonous_CRITICAL_TRIGGERED.put(playerId, true);
                        }
                    }
                    syncArmorPieces(serverPlayer, currentHp);
                }

                if (isgluttonous) {
                    Poder12Variants.tickgluttonousHelmetBurst(serverPlayer);

                    boolean atCritical = currentHp <= Poder12Variants.gluttonousHelmBreakThreshold();
                    boolean triggered = gluttonous_CRITICAL_TRIGGERED.getOrDefault(playerId, false);

                    if (atCritical && !triggered) {
                        gluttonous_CRITICAL_TRIGGERED.put(playerId, true);

                        Poder12Variants.breakgluttonousHelmet(serverPlayer, gluttonous_HELM_BROKEN, gluttonous_HELM_RESTORE_TIMERS, true);

                        Holder<MobEffect> famined = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("sporeadd", "famined")).orElse(null);
                        boolean canTriggerPower13 = famined == null || !serverPlayer.hasEffect(famined);

                        if (canTriggerPower13) {
                            PlayerLevelProvider.PLAYER_LVL.get(serverPlayer).ifPresent(levelData -> {
                                // Needs the nuke unlocked (configurable unlock level of ability 13, default 9).
                                if (com.sporeadds.sporeaddsmod.config.KommandantPowersConfig.isUnlocked(levelData.getLevel(), 13)) {
                                    Poder13Variants.activategluttonous((ServerLevel) serverPlayer.level(), serverPlayer);
                                }
                            });
                        }
                    } else if (!atCritical) {
                        gluttonous_CRITICAL_TRIGGERED.remove(playerId);
                    }

                    if (currentHp >= Poder12Variants.gluttonousHelmBreakThreshold() + 1) {
                        if (Poder12Variants.isgluttonousHelmetBroken(serverPlayer, gluttonous_HELM_BROKEN)) {
                            gluttonous_HELM_RESTORE_TIMERS.putIfAbsent(
                                    playerId,
                                    serverPlayer.level().getGameTime() + Poder12Variants.gluttonousHelmRestoreDelayTicks()
                            );

                            Long restoreAt = gluttonous_HELM_RESTORE_TIMERS.get(playerId);
                            if (restoreAt != null && serverPlayer.level().getGameTime() >= restoreAt) {
                                Poder12Variants.restoregluttonousHelmet(serverPlayer, gluttonous_HELM_BROKEN, gluttonous_HELM_RESTORE_TIMERS,
                                        BiomassArmor.stageFor(currentHp, Poder12Variants.getMaxArmor(serverPlayer), 0));
                            }
                        }
                    } else {
                        gluttonous_HELM_RESTORE_TIMERS.remove(playerId);
                    }

                    Poder12Variants.applygluttonousPassives(serverPlayer, currentHp);
                } else {
                    gluttonous_HELM_BROKEN.remove(playerId);
                    gluttonous_HELM_RESTORE_TIMERS.remove(playerId);
                    gluttonous_CRITICAL_TRIGGERED.remove(playerId);
                }

                if (serverPlayer.tickCount % 20 == 0) {
                    Holder<MobEffect> starvation = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("spore", "starvation")).orElse(null);
                    boolean hasStarvation = starvation != null && serverPlayer.hasEffect(starvation);

                    int healAmount = Poder12Variants.getVariantHealPerSecond(serverPlayer, currentHp, hasStarvation);

                    MobEffectInstance regenEffect = serverPlayer.getEffect(MobEffects.REGENERATION);
                    if (regenEffect != null) {
                        healAmount += (regenEffect.getAmplifier() + 1) * KommandantAdvancedConfig.ARMOR_REGEN_EFFECT_BONUS.get();
                    }

                    if (healAmount > 0) {
                        int maxArmor = Poder12Variants.getEffectiveArmorCap(serverPlayer);
                        int newArmor = Math.min(maxArmor, currentHp + healAmount);
                        if (newArmor != currentHp) {
                            data.setArmorHpAndSync(newArmor, serverPlayer);
                            PREVIOUS_ARMOR_HP.put(playerId, newArmor);
                        }
                    }
                }
            }
        });
    }

    private static class ScentSpawnTask {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final boolean isOvercharged;
        private int ticksElapsed = 0;
        private static final int MAX_TICKS = 60;

        public ScentSpawnTask(ServerPlayer player, ServerLevel level, boolean isOvercharged) {
            this.player = player;
            this.level = level;
            this.isOvercharged = isOvercharged;
        }

        @SubscribeEvent
        public void onServerTick(ServerTickEvent.Post event) {
            if (!player.isAlive()) {
                NeoForge.EVENT_BUS.unregister(this);
                return;
            }

            ticksElapsed++;

            ResourceLocation particleId = isOvercharged
                    ? ResourceLocation.fromNamespaceAndPath("spore", "blood_particle")
                    : ResourceLocation.fromNamespaceAndPath("spore", "spore_particle");
            ParticleOptions particle = (ParticleOptions) BuiltInRegistries.PARTICLE_TYPE.get(particleId);

            if (particle != null) {
                AABB box = player.getBoundingBox();
                for (int i = 0; i < 5; i++) {
                    double px = box.minX + level.random.nextDouble() * (box.maxX - box.minX);
                    double py = box.minY + level.random.nextDouble() * (box.maxY - box.minY);
                    double pz = box.minZ + level.random.nextDouble() * (box.maxZ - box.minZ);
                    level.sendParticles(particle, px, py, pz, 1, 0, 0.05D, 0, 0.0D);
                }
            }

            if (ticksElapsed >= MAX_TICKS) {
                EntityType<?> scentType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "scent"));
                if (scentType != null) {
                    Entity scent = scentType.create(level);
                    if (scent instanceof ScentEntity scentEntity) {
                        scentEntity.setPos(player.getX(), player.getY(), player.getZ());
                        if (isOvercharged) {
                            scentEntity.setOvercharged(true);
                        }
                        level.addFreshEntity(scentEntity);
                    }
                }
                NeoForge.EVENT_BUS.unregister(this);
            }
        }
    }
}