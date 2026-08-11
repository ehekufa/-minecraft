package com.ehekufa.blockstaff;

import com.ehekufa.blockstaff.registry.ModCreativeTabs;
import com.ehekufa.blockstaff.registry.ModEntities;
import com.ehekufa.blockstaff.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * Block Staff — посох, который хранит один стак блоков и стреляет ими,
 * как снежком. Снаряд летит ровно 10 блоков и ставит блок в мире.
 */
@Mod(BlockStaffMod.MOD_ID)
public class BlockStaffMod {

    public static final String MOD_ID = "blockstaff";

    public BlockStaffMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModItems.register(modBus);
        ModEntities.register(modBus);
        ModCreativeTabs.register(modBus);
    }
}
