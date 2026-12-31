package com.fjordsandfathoms.item;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.platform.Mc;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What the two armor sets do for whoever wears them. */
public final class GearPerks {
    /** Share of fall damage that each piece of hornsilver takes away. */
    private static final double SOFTER_FALL = 0.15;
    private static final int INTERVAL = 20;

    private GearPerks() {
    }

    public static int fallDamage(LivingEntity entity, int damage) {
        int worn = damage > 0 ? GearSet.HORNSILVER.worn(entity) : 0;
        return worn == 0 ? damage : (int) Math.ceil(damage * (1 - SOFTER_FALL * worn));
    }

    /** A full set of hornsilver holds on to any wall that its wearer pushes against. */
    public static boolean climbs(LivingEntity entity) {
        return entity instanceof Player player && player.horizontalCollision && !player.onGround() && !player.isInWater()
                && !player.isSpectator() && !player.getAbilities().flying && GearSet.HORNSILVER.worn(player) == GearSet.FULL;
    }

    /** Whether someone under water gets through this tick without using any air. A full set of fathomite makes a breath last five times as long. */
    public static boolean holdsBreath(LivingEntity entity) {
        int worn = GearSet.FATHOMITE.worn(entity);
        return worn > 0 && entity.getRandom().nextInt(worn + 1) > 0;
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if ((server.getTickCount() + player.getId()) % INTERVAL != 0 || !player.isAlive()) {
                continue;
            }
            boolean diving = player.isUnderWater();
            if (diving && GearSet.FATHOMITE.worn(player) == GearSet.FULL) {
                Mc.helpDiver(player);
            } else {
                Mc.leaveDiver(player);
            }
            if (!diving) {
                Inventory inventory = player.getInventory();
                for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (stack.getItem() == Content.airBladder) {
                        AirBladderItem.refill(stack);
                    }
                }
            }
        }
    }
}
