package com.ehekufa.blockstaff.registry;

import com.ehekufa.blockstaff.BlockStaffMod;
import com.ehekufa.blockstaff.entity.StaffBlockProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BlockStaffMod.MOD_ID);

    public static final RegistryObject<EntityType<StaffBlockProjectile>> STAFF_BLOCK_PROJECTILE =
            ENTITY_TYPES.register("staff_block_projectile",
                    () -> EntityType.Builder.<StaffBlockProjectile>of(StaffBlockProjectile::new, MobCategory.MISC)
                            .sized(0.4F, 0.4F)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build("staff_block_projectile"));

    private ModEntities() {
    }

    public static void register(IEventBus bus) {
        ENTITY_TYPES.register(bus);
    }
}
