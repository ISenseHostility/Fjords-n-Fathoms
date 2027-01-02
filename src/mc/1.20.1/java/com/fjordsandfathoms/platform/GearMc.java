package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.item.GearKind;
import com.fjordsandfathoms.item.GearSet;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/** Creates tools and armor. This copy is for 1.20.1. */
public final class GearMc {
    private GearMc() {
    }

    public static Item create(GearSet set, GearKind kind, String name) {
        Item.Properties properties = Mc.itemProperties(name);
        ToolTier material = new ToolTier(set);
        return switch (kind) {
            case SWORD -> new SwordItem(material, (int) kind.damage(), kind.speed(), properties);
            case SPEAR -> throw new IllegalArgumentException("There are no spears in 1.20.1");
            case PICKAXE -> new PickaxeItem(material, (int) kind.damage(), kind.speed(), properties) {
            };
            case AXE -> new AxeItem(material, kind.damage(), kind.speed(), properties) {
            };
            case SHOVEL -> new ShovelItem(material, kind.damage(), kind.speed(), properties);
            case HOE -> new HoeItem(material, (int) kind.damage(), kind.speed(), properties) {
            };
            case HELMET, CHESTPLATE, LEGGINGS, BOOTS -> new ArmorItem(new Plates(set), ArmorItem.Type.valueOf(kind.name()), properties) {
                @Override
                public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
                    lines.addAll(Mc.explanation(set.key()));
                }
            };
        };
    }

    private static Ingredient repairs(GearSet set) {
        return Ingredient.of(TagKey.create(Registries.ITEM, Mc.id(set.key() + "_materials")));
    }

    private record ToolTier(GearSet set) implements Tier {
        @Override
        public int getUses() {
            return GearKind.TOOL_DURABILITY;
        }

        @Override
        public float getSpeed() {
            return GearKind.MINING_SPEED;
        }

        @Override
        public float getAttackDamageBonus() {
            return GearKind.DAMAGE_BONUS;
        }

        /** The level of diamond. */
        @Override
        public int getLevel() {
            return 3;
        }

        @Override
        public int getEnchantmentValue() {
            return GearKind.ENCHANTMENT_VALUE;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return repairs(set);
        }
    }

    /** Apart from the tools, because both have methods with the same names, which Fabric cannot tell apart. */
    private record Plates(GearSet set) implements ArmorMaterial {
        @Override
        public int getEnchantmentValue() {
            return GearKind.ENCHANTMENT_VALUE;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return repairs(set);
        }

        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            return GearKind.valueOf(type.name()).durability();
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return GearKind.valueOf(type.name()).defense();
        }

        @Override
        public SoundEvent getEquipSound() {
            return set == GearSet.HORNSILVER ? SoundEvents.ARMOR_EQUIP_CHAIN : SoundEvents.ARMOR_EQUIP_DIAMOND;
        }

        /** Fabric always looks for armor textures in the minecraft namespace here, so the name carries the mod id. */
        @Override
        public String getName() {
            return FjordsAndFathoms.ID + "_" + set.key();
        }

        @Override
        public float getToughness() {
            return GearKind.TOUGHNESS;
        }

        @Override
        public float getKnockbackResistance() {
            return 0;
        }
    }
}
