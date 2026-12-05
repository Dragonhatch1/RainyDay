package com.rainyday;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Thunder on players' games: plays RainyDay's own thunder sounds, and fades thunder when the player is underground.
 *
 * Sounds: every minecraft:ambient.weather.thunder (lightning and RainyDay's distant thunder) is swapped for
 * rainyday:thunder (the files in sounds/thunder/, listed in RainyDay's sounds.json), keeping its volume, pitch and
 * position. A mod can't safely change vanilla's sound list itself: a minecraft/sounds.json inside a mod hides
 * vanilla's whole sound list, so every other sound in the game goes missing.
 *
 *
 * Covers vanilla lightning thunder and RainyDay's distant thunder (both play ambient.weather.thunder), and the
 * explosion crack (random.explode) every lightning strike also plays where it hits. Other explosions (TNT,
 * creepers, ghasts) aren't touched: an explosion is only faded when a lightning bolt is right where it plays.
 * "Underground" is how far the player's head is below the highest block above them (the same height rain stops
 * at), so it works under mountains, in mines and at any Y level, and open ravines still hear the full storm.
 *
 * Thunder is normal down to FADE_START blocks deep (houses, basements, shallow caves; RainyDay's thunder still
 * gets its 40% indoor volume there), then fades evenly down to MIN_VOLUME at FADE_END blocks deep, and stays
 * there however deep you go.
 *
 * Lightning's sounds are played louder than 1 (thunder at 10,000, the crack at 2), which Minecraft uses to mean
 * "carries further", not "louder"; turning that number down would only shorten their range. So a faded lightning
 * sound is replayed at the same spot with no distance drop-off, at the loudness the player would have heard
 * (worked out from their distance, the way Minecraft does it) times the fade.
 */
public class ThunderFade {

    /** Blocks below the surface where thunder starts to fade. Tune by hand. */
    private static final float FADE_START = 8f;
    /** Blocks below the surface where thunder reaches its quietest. Tune by hand. */
    private static final float FADE_END = 70f;
    /** Quietest thunder gets, however deep: 0.15 = 15% volume. Tune by hand. */
    private static final float MIN_VOLUME = 0f;

    private static final ResourceLocation THUNDER = new ResourceLocation("minecraft", "ambient.weather.thunder");
    private static final ResourceLocation EXPLODE = new ResourceLocation("minecraft", "random.explode");
    private static final ResourceLocation OUR_THUNDER = new ResourceLocation(RainyDay.MODID, "thunder");

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlaySound(PlaySoundEvent17 event) {
        if (event.result == null) return;
        ResourceLocation name = event.sound.getPositionedSoundLocation();
        boolean thunder = THUNDER.equals(name);
        if (!thunder && !(EXPLODE.equals(name) && isLightningAt(event.sound))) return;

        ISound sound = event.result;
        ResourceLocation plays = sound.getPositionedSoundLocation();
        // Our thunder files instead of vanilla's (unless another mod already swapped it, or ours is missing).
        if (thunder && THUNDER.equals(plays)
            && Minecraft.getMinecraft()
                .getSoundHandler()
                .getSound(OUR_THUNDER) != null)
            plays = OUR_THUNDER;

        float fade = fadeHere();
        if (fade >= 1f) {
            // Above ground or shallow: full volume, only the sound file may change.
            if (plays != sound.getPositionedSoundLocation()) {
                event.result = new FadedSound(sound, plays, sound.getVolume(), sound.getAttenuationType());
            }
            return;
        }

        if (sound.getVolume() > 1f) {
            // Lightning (thunder or crack): same loudness the player would hear from here, times the fade.
            event.result = new FadedSound(sound, plays, heardLoudness(sound) * fade, ISound.AttenuationType.NONE);
        } else {
            // Ordinary sound (RainyDay's distant thunder): same sound, quieter.
            event.result = new FadedSound(sound, plays, sound.getVolume() * fade, sound.getAttenuationType());
        }
    }

    /** True if a lightning bolt is where this sound plays (the crack every strike makes). */
    private static boolean isLightningAt(ISound sound) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) return false;
        for (Object o : mc.theWorld.weatherEffects) {
            if (!(o instanceof EntityLightningBolt)) continue;
            Entity bolt = (Entity) o;
            double dx = bolt.posX - sound.getXPosF(), dy = bolt.posY - sound.getYPosF(),
                dz = bolt.posZ - sound.getZPosF();
            if (dx * dx + dy * dy + dz * dz < 4.0) return true; // within 2 blocks
        }
        return false;
    }

    /**
     * How loud a sound louder than 1 is to the player, 0-1, the way Minecraft works it out: full loudness, dropping
     * evenly to nothing at 16 blocks x its volume (so 32 blocks for the crack, practically never for thunder).
     */
    private static float heardLoudness(ISound sound) {
        if (sound.getAttenuationType() == ISound.AttenuationType.NONE) return 1f;
        EntityLivingBase viewer = Minecraft.getMinecraft().renderViewEntity;
        if (viewer == null) return 1f;
        double dx = viewer.posX - sound.getXPosF(), dy = viewer.posY - sound.getYPosF(),
            dz = viewer.posZ - sound.getZPosF();
        double range = 16.0 * sound.getVolume();
        return (float) Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dy * dy + dz * dz) / range);
    }

    /** 1 = full volume, down to MIN_VOLUME deep down, depending on how far the player's head is below the surface. */
    private static float fadeHere() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase viewer = mc.renderViewEntity;
        if (mc.theWorld == null || viewer == null) return 1f;
        int x = MathHelper.floor_double(viewer.posX), z = MathHelper.floor_double(viewer.posZ);
        // In 1.7.10 the client player's posY is at eye level; other view entities' posY is at their feet.
        double head = viewer == mc.thePlayer ? viewer.posY : viewer.posY + viewer.getEyeHeight();
        float depth = (float) (mc.theWorld.getPrecipitationHeight(x, z) - head);
        if (depth <= FADE_START) return 1f;
        float t = MathHelper.clamp_float((depth - FADE_START) / (FADE_END - FADE_START), 0f, 1f);
        return 1f - t * (1f - MIN_VOLUME);
    }

    /** A copy of a sound with a different sound event, volume and distance falloff. */
    private static class FadedSound extends PositionedSound {

        FadedSound(ISound from, ResourceLocation plays, float volume, ISound.AttenuationType attenuation) {
            super(plays);
            this.volume = volume;
            this.field_147663_c = from.getPitch(); // pitch
            this.xPosF = from.getXPosF();
            this.yPosF = from.getYPosF();
            this.zPosF = from.getZPosF();
            this.repeat = from.canRepeat();
            this.field_147665_h = from.getRepeatDelay(); // repeat delay
            this.field_147666_i = attenuation;
        }
    }
}
