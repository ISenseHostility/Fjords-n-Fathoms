package com.fjordsandfathoms.item;

import java.util.Locale;

/** The pieces of a gear set. The numbers are those of diamond, except that everything lasts half as long. */
public enum GearKind {
    SWORD(3, -2.4F),
    /** Only where the base game has spears too, from 26.1 on. What else makes a spear is in Mc. */
    SPEAR(0, 1 / 1.05F - 4),
    PICKAXE(1, -2.8F),
    AXE(5, -3.0F),
    SHOVEL(1.5F, -3.0F),
    HOE(-3F, 0F),
    HELMET(181, 3),
    CHESTPLATE(264, 8),
    LEGGINGS(247, 6),
    BOOTS(214, 3);

    public static final int TOOL_DURABILITY = 780;
    public static final float MINING_SPEED = 8;
    public static final float DAMAGE_BONUS = 3;
    public static final int ENCHANTMENT_VALUE = 10;
    public static final float TOUGHNESS = 2;

    private final float damage;
    private final float speed;
    private final int durability;
    private final int defense;

    /** A tool. */
    GearKind(float damage, float speed) {
        this.damage = damage;
        this.speed = speed;
        this.durability = TOOL_DURABILITY;
        this.defense = 0;
    }

    /** A piece of armor. */
    GearKind(int durability, int defense) {
        this.damage = 0;
        this.speed = 0;
        this.durability = durability;
        this.defense = defense;
    }

    public boolean isArmor() {
        return defense > 0;
    }

    /** Attack damage on top of what the material adds. */
    public float damage() {
        return damage;
    }

    public float speed() {
        return speed;
    }

    public int durability() {
        return durability;
    }

    public int defense() {
        return defense;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
