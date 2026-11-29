package com.rainyday;

import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Hail hurts players who have nothing on their head. Runs on the server, once a second, while hail is active.
 *
 * A player can be hit when:
 * - their helmet slot is empty (any helmet, or anything else worn on the head, protects);
 * - they're standing under open sky where rain falls (vanilla's own rain check: any roof or tree overhead
 * protects, and so does a desert or a snowy biome);
 * - the world isn't on Peaceful and they aren't in Creative.
 *
 * Each second such a player has a 1-in-Config.hailDamageSeconds chance of a hit (so one hit every 5 seconds on
 * average), scaled by rain strength so it eases in and out with the weather. Damage ignores armor, since it's the
 * missing helmet that matters, and can kill: "<player> was pelted to death by hail".
 */
public final class HailDamage {

    /** Death message key: death.attack.rainyday.hail in the lang file. */
    public static final DamageSource HAIL = new DamageSource("rainyday.hail").setDamageBypassesArmor();

    private static final int CHECK_TICKS = 20; // once a second

    private HailDamage() {}

    static void tick(World world, Random rand) {
        if (Config.hailDamage <= 0f) return;
        if (world.getTotalWorldTime() % CHECK_TICKS != 0) return;
        if (world.difficultySetting == EnumDifficulty.PEACEFUL) return;

        float chance = (CHECK_TICKS / 20f) / Config.hailDamageSeconds * world.getRainStrength(1f);
        for (Object o : world.playerEntities) {
            EntityPlayer player = (EntityPlayer) o;
            if (player.capabilities.disableDamage || player.isDead) continue; // Creative, or already dead
            if (player.getEquipmentInSlot(4) != null) continue; // something on their head
            if (!underOpenSky(world, player)) continue;
            if (rand.nextFloat() < chance) player.attackEntityFrom(HAIL, Config.hailDamage);
        }
    }

    /** Vanilla's rain check at the player's head: raining here, nothing overhead, not a desert or snowy biome. */
    private static boolean underOpenSky(World world, EntityPlayer player) {
        int x = MathHelper.floor_double(player.posX);
        int z = MathHelper.floor_double(player.posZ);
        int head = MathHelper.floor_double(player.boundingBox.maxY);
        return world.canLightningStrikeAt(x, head, z);
    }
}
