package com.rainyday;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.client.event.TextureStitchEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Falling hail, on players' games only, while the server says the hail profile is active.
 *
 * Works like vanilla rain: every tick it picks random columns around the player and drops hailstones onto the
 * top block of each column (the same height map vanilla rain stops at). Stones over your roof land on the roof
 * out of sight; stones over the yard fall past your windows and bounce on the grass. Hail falls wherever vanilla
 * would draw rain (not in deserts, and not where it would snow).
 *
 * More stones fall near the player than at the edge, which still looks dense from a distance but needs fewer.
 * Amount follows the rain strength (so it fades in and out with the weather) and the player's particle setting.
 */
public final class HailEffects {

    /** How far from the player hail falls, in blocks. Tune by hand. */
    private static final int RADIUS = 16;
    /** New hailstones per tick at full strength. Halved on 'Decreased' particles, a fifth on 'Minimal'. */
    private static final int PER_TICK = 40;
    /**
     * Stones vanish this many blocks below the player if they haven't landed. They're too small to see from there,
     * and falling all the way from a high tower would keep thousands alive at once. Tune by hand.
     */
    private static final double MAX_BELOW = 24;

    private HailEffects() {}

    /** Registers the pellet texture on the block texture sheet. Forge's event bus. */
    public static class Textures {

        @SubscribeEvent
        public void onStitch(TextureStitchEvent.Pre event) {
            if (event.map.getTextureType() == 0) HailParticle.icon = event.map.registerIcon("rainyday:hail");
        }
    }

    /** Spawns hailstones each tick. FML's event bus. */
    public static class Spawner {

        private final Random rand = new Random();
        private float carry = 0f; // fractional stones carried to the next tick

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getMinecraft();
            WorldClient world = mc.theWorld;
            EntityLivingBase viewer = mc.renderViewEntity;
            if (world == null || viewer == null || mc.isGamePaused()) return;
            if (HailParticle.icon == null) return;
            if (!Config.HAIL.equals(ClientRainState.profile())) return;

            float strength = world.getRainStrength(1f);
            if (strength <= 0f) return;
            int setting = mc.gameSettings.particleSetting; // 0 All, 1 Decreased, 2 Minimal
            float amount = PER_TICK * strength * (setting == 0 ? 1f : setting == 1 ? 0.5f : 0.2f) + carry;
            int count = (int) amount;
            carry = amount - count;

            int radius = RADIUS;
            double px = viewer.posX, py = viewer.posY, pz = viewer.posZ;
            for (int i = 0; i < count; i++) {
                // Random direction; distance biased toward the player (more stones close by, fewer at the edge).
                double angle = rand.nextDouble() * Math.PI * 2;
                double dist = radius * Math.pow(rand.nextDouble(), 0.75);
                double x = px + Math.cos(angle) * dist, z = pz + Math.sin(angle) * dist;
                spawnAt(world, x, z, py, radius);
            }
        }

        private void spawnAt(WorldClient world, double x, double z, double viewerY, int radius) {
            int bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z);
            int top = world.getPrecipitationHeight(bx, bz); // first air block above the column's top block
            if (top <= 0) return; // chunk not loaded
            if (top > viewerY + radius) return; // ground far above the player (e.g. they're in a cave)

            BiomeGenBase biome = world.getBiomeGenForCoords(bx, bz);
            if (!biome.canSpawnLightningBolt() || biome.getFloatTemperature(bx, top, bz) < 0.15f) return;

            Block under = world.getBlock(bx, top - 1, bz);
            Material material = under.getMaterial();
            if (material == Material.lava || material == Material.air) return;
            boolean water = material.isLiquid();
            double ground = water ? top - 1 + 0.88 : top - 1 + under.getBlockBoundsMaxY();

            // Start above the ground or just below the player, whichever is higher, so stones fall through view.
            double startY = Math.max(ground, viewerY - 6) + 10 + rand.nextDouble() * 14;
            double cutoff = viewerY - MAX_BELOW;
            boolean vanishes = water || ground < cutoff;
            Minecraft.getMinecraft().effectRenderer
                .addEffect(new HailParticle(world, x, startY, z, Math.max(ground + 0.02, cutoff), vanishes));
        }
    }
}
