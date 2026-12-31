package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.item.GearKind;
import com.fjordsandfathoms.item.GearSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/** Creates tools and armor. This copy is for 1.21.1. */
public final class GearMc {
    private static final Map<GearSet, Holder<ArmorMaterial>> ARMOR = new EnumMap<>(GearSet.class);

    private GearMc() {
    }

    public static Item create(GearSet set, GearKind kind, String name) {
        Item.Properties properties = Mc.itemProperties(name);
        if (kind.isArmor()) {
            Mc.explain(properties, set.key());
            return new ArmorItem(ARMOR.computeIfAbsent(set, GearMc::armor), ArmorItem.Type.valueOf(kind.name()), properties.durability(kind.durability()));
        }
        Tier tier = new Material(set);
        if (kind == GearKind.SWORD) {
            return new SwordItem(tier, properties.attributes(SwordItem.createAttributes(tier, (int) kind.damage(), kind.speed())));
        }
        properties.attributes(DiggerItem.createAttributes(tier, kind.damage(), kind.speed()));
        return switch (kind) {
            case PICKAXE -> new PickaxeItem(tier, properties);
            case AXE -> new AxeItem(tier, properties);
            case SHOVEL -> new ShovelItem(tier, properties);
            default -> new HoeItem(tier, properties);
        };
    }

    private static Ingredient repair(GearSet set) {
        return Ingredient.of(TagKey.create(Registries.ITEM, Mc.id(set.key() + "_materials")));
    }

    private static Holder<ArmorMaterial> armor(GearSet set) {
        Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        for (GearKind kind : GearKind.values()) {
            if (kind.isArmor()) {
                defense.put(ArmorItem.Type.valueOf(kind.name()), kind.defense());
            }
        }
        return Holder.direct(new ArmorMaterial(defense, GearKind.ENCHANTMENT_VALUE,
                set == GearSet.HORNSILVER ? SoundEvents.ARMOR_EQUIP_CHAIN : SoundEvents.ARMOR_EQUIP_DIAMOND,
                () -> repair(set), List.of(new ArmorMaterial.Layer(Mc.id(set.key()))), GearKind.TOUGHNESS, 0));
    }

    private record Material(GearSet set) implements Tier {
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

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return GearKind.ENCHANTMENT_VALUE;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return repair(set);
        }
    }
}
