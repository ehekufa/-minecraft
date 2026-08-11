package com.ehekufa.blockstaff.client;

import com.ehekufa.blockstaff.BlockStaffMod;
import com.ehekufa.blockstaff.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Регистрирует рендер снаряда. ThrownItemRenderer — ровно то, чем рисуется
 * ванильный снежок, поэтому анимация полёта идентична снежку.
 */
@Mod.EventBusSubscriber(modid = BlockStaffMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.STAFF_BLOCK_PROJECTILE.get(), ThrownItemRenderer::new);
    }
}
