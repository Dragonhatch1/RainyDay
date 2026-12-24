package com.rainyday;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;

/** Only loaded on players' games (see @SidedProxy in RainyDay), so client-only classes are safe here. */
public class ClientProxy extends CommonProxy {

    @Override
    public void init() {
        // Sound event is on Forge's bus, disconnect event on FML's: one listener per bus.
        MinecraftForge.EVENT_BUS.register(new RainSoundHandler());
        // Thunder (vanilla lightning and RainyDay's distant thunder) fades out deep underground.
        MinecraftForge.EVENT_BUS.register(new ThunderFade());
        // Weather TV screens: show the current profile's animation, with static when it changes.
        FMLCommonHandler.instance()
            .bus()
            .register(new TVScreens.Ticker());
        FMLCommonHandler.instance()
            .bus()
            .register(new RainSoundHandler.Disconnect());

        // Flat TVs: the body is drawn with the chunk, the picture on joined ones every frame.
        BlockFlatTV.renderId = RenderingRegistry.getNextAvailableRenderId();
        RenderingRegistry.registerBlockHandler(new FlatTVRenderer.Body(BlockFlatTV.renderId));
        ClientRegistry.bindTileEntitySpecialRenderer(TileFlatTV.class, new FlatTVRenderer.Picture());

        // Weather icon on the HUD (Forge's bus) and the key that opens its placement screen (FML's bus).
        MinecraftForge.EVENT_BUS.register(new HudIcon());
        FMLCommonHandler.instance()
            .bus()
            .register(new HudKeyHandler());
        // Falling hail: pellet texture (Forge's bus) and the spawner that runs each tick (FML's bus).
        MinecraftForge.EVENT_BUS.register(new HailEffects.Textures());
        FMLCommonHandler.instance()
            .bus()
            .register(new HailEffects.Spawner());
        // Re-check which icon files exist after F3+T or a resource pack change.
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> HudIcon.clearCache());
    }
}
