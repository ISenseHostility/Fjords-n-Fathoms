package com.fjordsandfathoms.item;

import com.fjordsandfathoms.Content;
import java.util.Locale;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The two gear sets. They are equally strong, and each helps in the place that its material comes from. */
public enum GearSet {
    /** From the peaks. Softens falls, and a full set climbs bare rock. */
    HORNSILVER,
    /** From the sea floor. Makes a breath last longer, and a full set swims and sees well under water. */
    FATHOMITE;

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final GearKind[] ARMOR_KINDS = {GearKind.HELMET, GearKind.CHESTPLATE, GearKind.LEGGINGS, GearKind.BOOTS};
    public static final int FULL = ARMOR.length;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** How many pieces of this set someone wears, 0 to 4. */
    public int worn(LivingEntity entity) {
        int count = 0;
        for (int i = 0; i < ARMOR.length; i++) {
            if (entity.getItemBySlot(ARMOR[i]).getItem() == Content.gear(this, ARMOR_KINDS[i])) {
                count++;
            }
        }
        return count;
    }
}
