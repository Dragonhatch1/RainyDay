package com.rainyday;

import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

/**
 * One hailstone. Players' games only.
 *
 * Kept cheap on purpose: it never checks for collisions with blocks. It's spawned over a column whose ground
 * height is already known (see HailEffects), so it just falls straight down to that height, bounces once or twice
 * and fades. Landing in water, or falling far below the player, ends it with no bounce.
 *
 * While falling fast it's drawn as a short upright streak (like rain); once it slows down it's drawn as a small
 * pellet facing the camera, so stones resting on the ground are visible from above too.
 */
public class HailParticle extends EntityFX {

    /** Pellet texture, registered on the block texture sheet by HailEffects. */
    static IIcon icon;

    private static final double GRAVITY = 0.05; // blocks per tick, per tick
    private static final double MAX_FALL = 1.1; // blocks per tick (about 22 m/s)
    private static final double BOUNCE = 0.3; // share of falling speed kept on each bounce
    private static final int MAX_BOUNCES = 2;
    /** Falling faster than this (blocks per tick) draws as a streak instead of a pellet. */
    private static final double STREAK_SPEED = 0.25;
    /** Streak length per block-per-tick of speed. */
    private static final float STREAK_LENGTH = 0.1f;
    /**
     * Hailstone size: each stone's width (in blocks) is picked between these two. 0.06 = about 1 pixel of a block
     * texture. Was 0.07-0.12.
     */
    private static final float SIZE_MIN = 0.035f, SIZE_MAX = 0.06f;

    /** Where the stone stops falling: the ground, or the height where it vanishes. */
    private final double groundY;
    /** Ends at groundY with no bounce. */
    private final boolean vanishes;
    private int bounces = 0;
    private boolean landed = false;
    private int landedAge = 0;
    private int restTicks;
    private final float halfWidth;

    public HailParticle(World world, double x, double y, double z, double groundY, boolean vanishes) {
        super(world, x, y, z);
        this.groundY = groundY;
        this.vanishes = vanishes;
        this.motionX = 0;
        this.motionY = -(0.7 + rand.nextDouble() * 0.3);
        this.motionZ = 0;
        this.halfWidth = (SIZE_MIN + rand.nextFloat() * (SIZE_MAX - SIZE_MIN)) / 2;
        this.restTicks = 10 + rand.nextInt(15);
        // Long enough to reach the ground from its start height, plus bouncing and resting.
        this.particleMaxAge = (int) Math.ceil((y - groundY) / 0.8) + 30 + restTicks;
        this.particleGravity = 0f;
        float shade = 0.9f + rand.nextFloat() * 0.1f;
        setRBGColorF(shade * 0.95f, shade * 0.97f, shade);
        this.particleAlpha = 0.9f;
        this.noClip = true;
        if (icon != null) setParticleIcon(icon);
    }

    /** Block texture sheet, so the pellet texture comes from RainyDay's assets. */
    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) {
            setDead();
            return;
        }

        if (landed) {
            // Resting on the ground: fade out over the rest time.
            float left = 1f - (particleAge - landedAge) / (float) restTicks;
            particleAlpha = 0.9f * Math.max(0f, left);
            if (left <= 0f) setDead();
            return;
        }

        motionY = Math.max(motionY - GRAVITY, -MAX_FALL);
        posX += motionX;
        posY += motionY;
        posZ += motionZ;

        if (motionY < 0 && posY <= groundY) {
            posY = groundY;
            if (vanishes) {
                setDead(); // plop, or out of sight
            } else if (bounces >= MAX_BOUNCES || -motionY < 0.12) {
                landed = true;
                landedAge = particleAge;
                motionX = motionY = motionZ = 0;
            } else {
                bounces++;
                motionY = -motionY * BOUNCE;
                motionX = (rand.nextDouble() - 0.5) * 0.08;
                motionZ = (rand.nextDouble() - 0.5) * 0.08;
            }
        }
    }

    @Override
    public void renderParticle(Tessellator t, float partial, float rotX, float rotXZ, float rotZ, float rotYZ,
        float rotXY) {
        if (icon == null) return;
        float x = (float) (prevPosX + (posX - prevPosX) * partial - interpPosX);
        float y = (float) (prevPosY + (posY - prevPosY) * partial - interpPosY);
        float z = (float) (prevPosZ + (posZ - prevPosZ) * partial - interpPosZ);
        float u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        float w = halfWidth;
        t.setColorRGBA_F(particleRed, particleGreen, particleBlue, particleAlpha);

        if (-motionY > STREAK_SPEED) {
            // Falling: an upright streak, turned to face the camera sideways. Its bottom is the stone.
            float h = 2 * w + (float) -motionY * STREAK_LENGTH;
            t.addVertexWithUV(x - rotX * w, y, z - rotZ * w, u1, v1);
            t.addVertexWithUV(x - rotX * w, y + h, z - rotZ * w, u1, v0);
            t.addVertexWithUV(x + rotX * w, y + h, z + rotZ * w, u0, v0);
            t.addVertexWithUV(x + rotX * w, y, z + rotZ * w, u0, v1);
        } else {
            // Bouncing or resting: a small pellet facing the camera (vanilla's particle shape), sat on the ground.
            y += w;
            t.addVertexWithUV(x - rotX * w - rotYZ * w, y - rotXZ * w, z - rotZ * w - rotXY * w, u1, v1);
            t.addVertexWithUV(x - rotX * w + rotYZ * w, y + rotXZ * w, z - rotZ * w + rotXY * w, u1, v0);
            t.addVertexWithUV(x + rotX * w + rotYZ * w, y + rotXZ * w, z + rotZ * w + rotXY * w, u0, v0);
            t.addVertexWithUV(x + rotX * w - rotYZ * w, y - rotXZ * w, z + rotZ * w - rotXY * w, u0, v1);
        }
    }
}
