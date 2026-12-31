package com.fjordsandfathoms.forge;

import com.fjordsandfathoms.FjordsAndFathoms;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(FjordsAndFathoms.ID)
public final class FjordsForge {
    public FjordsForge(FMLJavaModLoadingContext context) {
        FjordsAndFathoms.init(new ForgePlatform());
        RegisterEvent.getBus(context.getModBusGroup()).addListener(ForgeContent::register);
    }
}
