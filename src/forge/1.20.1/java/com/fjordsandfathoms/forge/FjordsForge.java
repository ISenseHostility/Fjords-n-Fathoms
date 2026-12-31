package com.fjordsandfathoms.forge;

import com.fjordsandfathoms.FjordsAndFathoms;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(FjordsAndFathoms.ID)
public final class FjordsForge {
    /** Takes no parameters because NeoForge 1.20.1, which also runs this jar, cannot pass any. */
    public FjordsForge() {
        FjordsAndFathoms.init(new ForgePlatform());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ForgeContent::register);
    }
}
