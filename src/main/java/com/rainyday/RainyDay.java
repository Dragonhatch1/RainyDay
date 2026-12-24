package com.rainyday;

import net.minecraft.block.Block;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * RainyDay: it always rains, and the weather randomly switches between configurable rain profiles
 * (drizzle, steady rain, heavy rain, thunderstorm, ...).
 *
 * The weather runs on the server and is synced to players by vanilla. Because RainyDay adds a block (the Weather
 * TV), players need it installed to join, so Forge's default "same mod on both sides" check applies.
 */
@Mod(
    modid = RainyDay.MODID,
    name = "RainyDay",
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "after:gregtech")
public class RainyDay {

    public static final String MODID = "rainyday";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(clientSide = "com.rainyday.ClientProxy", serverSide = "com.rainyday.CommonProxy")
    public static CommonProxy proxy;

    public static Block weatherTV;
    public static Block flatTVBlack, flatTVSilver;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        Network.init();

        weatherTV = new BlockWeatherTV();
        GameRegistry.registerBlock(weatherTV, "weather_tv");
        flatTVBlack = new BlockFlatTV("black");
        GameRegistry.registerBlock(flatTVBlack, "flat_tv_black");
        flatTVSilver = new BlockFlatTV("silver");
        GameRegistry.registerBlock(flatTVSilver, "flat_tv_silver");
        GameRegistry.registerTileEntity(TileFlatTV.class, "rainyday.flat_tv");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // TickEvents are fired on the FML bus, not MinecraftForge.EVENT_BUS.
        FMLCommonHandler.instance()
            .bus()
            .register(new WeatherHandler());
        // Tells players' games the current profile when they join, respawn or change dimension.
        FMLCommonHandler.instance()
            .bus()
            .register(new Network.PlayerSync());
        proxy.init(); // players' games: rain sound swapping

        LOG.info("Perma Rain: {}", Config.permaRain ? "on (dry profiles skipped)" : "off");
        for (RainProfile p : Config.profiles) LOG.info("Rain profile: {}", p);
        if (Config.thundering != null) {
            LOG.info(
                "Thundering profile: {} (from {} at {}%, forward to {})",
                Config.thundering,
                Config.thunderingFrom,
                Math.round(Config.thunderingChance * 100),
                Config.thunderingForward);
        }
        if (Config.hail != null) {
            LOG.info(
                "Hail profile: {} (from {} at {}%, then {})",
                Config.hail,
                Config.hailFrom,
                Math.round(Config.hailChance * 100),
                Config.activeChain()
                    .get(0).name);
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // TV recipes: the GregTech one if GT5u is installed, otherwise the vanilla one. Done in postInit so
        // every mod's items and ore dictionary names exist by now.
        Recipes.register();
    }
}
