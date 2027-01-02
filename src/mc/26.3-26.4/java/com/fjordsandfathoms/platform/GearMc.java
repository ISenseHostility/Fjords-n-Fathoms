package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.item.GearKind;
import com.fjordsandfathoms.item.GearSet;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** Creates tools and armor. This copy is for 26.3 and later. */
public final class GearMc {
    private GearMc() {
    }

    public static Item create(GearSet set, GearKind kind, String name) {
        Item.Properties properties = Mc.itemProperties(name);
        TagKey<Item> repair = TagKey.create(Registries.ITEM, Mc.id(set.key() + "_materials"));
        if (kind.isArmor()) {
            Mc.explain(properties, set.key());
            return new Item(properties.humanoidArmor(armor(set, repair), ArmorType.valueOf(kind.name())).durability(kind.durability()));
        }
        ToolMaterial material = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, GearKind.TOOL_DURABILITY, GearKind.MINING_SPEED,
                GearKind.DAMAGE_BONUS, GearKind.ENCHANTMENT_VALUE, repair);
        return switch (kind) {
            case SWORD -> new Item(properties.sword(material, kind.damage(), kind.speed()));
            case SPEAR -> Mc.spear(material, properties);
            case PICKAXE -> new Item(properties.pickaxe(material, kind.damage(), kind.speed()));
            case AXE -> new Item(properties.axe(material, kind.damage(), kind.speed()));
            case SHOVEL -> new Item(properties.shovel(material, kind.damage(), kind.speed()));
            default -> new Item(properties.hoe(material, kind.damage(), kind.speed()));
        };
    }

    private static ArmorMaterial armor(GearSet set, TagKey<Item> repair) {
        Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
        for (GearKind kind : GearKind.values()) {
            if (kind.isArmor()) {
                defense.put(ArmorType.valueOf(kind.name()), kind.defense());
            }
        }
        // The first number would set the durability, but every piece sets its own.
        return new ArmorMaterial(1, defense, GearKind.ENCHANTMENT_VALUE,
                set == GearSet.HORNSILVER ? SoundEvents.ARMOR_EQUIP_CHAIN : SoundEvents.ARMOR_EQUIP_DIAMOND,
                GearKind.TOUGHNESS, 0, repair, ResourceKey.create(EquipmentAssets.ROOT_ID, Mc.id(set.key())));
    }
}
