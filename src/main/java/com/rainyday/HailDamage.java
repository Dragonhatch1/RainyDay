package com.rainyday;

import java.util.Random;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Hail hurts every creature that's out in it unprotected: players, horses, animals, monsters and villagers.
 * Runs on the server, once a second, while hail is active.
 *
 * Protection: horses need horse armor (any kind); everything else needs something in its helmet slot (any
 * helmet, or anything else worn on the head, like a zombie's pumpkin). A hailstone that hits a helmet costs the
 * helmet 1 durability instead of hurting the wearer (Unbreaking helps, as usual), and a worn-out helmet breaks,
 * leaving the wearer exposed. Head items without durability (pumpkins, mob heads) protect and never wear.
 * Horse armor has no durability in 1.7.10, so it never wears either.
 *
 * A creature can be hit when:
 * - it's under open sky where rain falls (vanilla's own rain check at its head: any roof, tree or overhang
 * protects, and so does being underwater, in a desert or in a snowy biome);
 * - the world isn't on Peaceful, and for players, they aren't in Creative.
 *
 * Each second, each such creature has a 1-in-AVERAGE_SECONDS chance of a hit (one hit every 3 seconds on
 * average), scaled by rain strength so it eases in and out with the weather. Helmets take hits just as often.
 * Damage to an unprotected creature is Config.hailDamage
 * (1 heart by default), ignores armor (it's the missing helmet that matters) and can kill:
 * "<name> was pelted to death by hail".
 */
public final class HailDamage {

    /** Average seconds between hits on an unprotected creature under open sky. Tune by hand. */
    private static final float AVERAGE_SECONDS = 3f;

    /** Death message key: death.attack.rainyday.hail in the lang file. */
    public static final DamageSource HAIL = new DamageSource("rainyday.hail").setDamageBypassesArmor();

    private static final int CHECK_TICKS = 20; // once a second

    private HailDamage() {}

    static void tick(World world, Random rand) {
        if (Config.hailDamage <= 0f) return;
        if (world.getTotalWorldTime() % CHECK_TICKS != 0) return;
        if (world.difficultySetting == EnumDifficulty.PEACEFUL) return;

        float chance = (CHECK_TICKS / 20f) / AVERAGE_SECONDS * world.getRainStrength(1f);
        // Copy: a creature killed here can leave the list while we're going through it.
        Object[] entities = world.loadedEntityList.toArray();
        for (Object o : entities) {
            if (!(o instanceof EntityLivingBase)) continue; // items, arrows, minecarts...
            EntityLivingBase living = (EntityLivingBase) o;
            if (living.isDead || living.getHealth() <= 0f) continue;
            if (living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.disableDamage) continue;
            if (living instanceof EntityHorse && ((EntityHorse) living).func_110241_cb() != 0) continue; // armored
            if (!underOpenSky(world, living)) continue;
            if (rand.nextFloat() >= chance) continue;

            ItemStack helmet = living instanceof EntityHorse ? null : living.getEquipmentInSlot(4);
            if (helmet == null) living.attackEntityFrom(HAIL, Config.hailDamage);
            else if (helmet.isItemStackDamageable()) wearHelmet(living, helmet);
            // else: a pumpkin or other head item without durability takes the hit and never wears
        }
    }

    /** The helmet takes the hit: 1 durability (Unbreaking can save it). If it wears out, it breaks. */
    private static void wearHelmet(EntityLivingBase wearer, ItemStack helmet) {
        helmet.damageItem(1, wearer); // vanilla wear: Unbreaking, plus the break sound and particles
        if (helmet.stackSize <= 0) wearer.setCurrentItemOrArmor(4, null); // broken: the slot is empty now
    }

    /** Vanilla's rain check at the creature's head: raining here, nothing overhead, not a desert or snowy biome. */
    private static boolean underOpenSky(World world, EntityLivingBase living) {
        int x = MathHelper.floor_double(living.posX);
        int z = MathHelper.floor_double(living.posZ);
        int head = MathHelper.floor_double(living.boundingBox.maxY);
        return world.canLightningStrikeAt(x, head, z);
    }
}
