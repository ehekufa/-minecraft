package com.ehekufa.blockstaff.registry;

import com.ehekufa.blockstaff.BlockStaffMod;
import com.ehekufa.blockstaff.item.BlockStaffItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BlockStaffMod.MOD_ID);

    public static final RegistryObject<Item> BLOCK_STAFF = ITEMS.register(
            "block_staff",
            () -> new BlockStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    private ModItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
