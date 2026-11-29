package com.rainyday;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Fades thunder when the player is underground. Players' games only.
 *
 * Covers both vanilla lightning thunder and RainyDay's distant thunder (both play ambient.weather.thunder).
 * "Underground" is how far the player's head is below the highest block above them (the same height rain stops
 * at), so it works under mountains, in mines and at any Y level, and open ravines still hear the full storm.
 *
 * Thunder is normal down to FADE_START blocks deep (houses, basements, shallow caves; RainyDay's thunder still
 * gets its 40% indoor volume there), then fades evenly down to MIN_VOLUME (15%) at FADE_END blocks deep, and
 * stays there however deep you go, so you can always tell a storm is going on.
 *
 * Vanilla lightning thunder is played at volume 10,000, which Minecraft uses to mean "full loudness everywhere";
 * turning that number down would only shorten its range, not make it quieter. So a faded lightning crack is
 * replayed at the same spot as an ordinary sound that doesn't drop off with distance, at the faded loudness.
 */
public class ThunderFade {

    /** Blocks below the surface where thunder starts to fade. Tune by hand. */
    private static final float FADE_START = 8f;
    /** Blocks below the surface where thunder reaches its quietest. Tune by hand. */
    private static final float FADE_END = 48f;
    /** Quietest thunder gets, however deep: 0.15 = 15% volume. Tune by hand. */
    private static final float MIN_VOLUME = 0.05f;

    private static final ResourceLocation THUNDER = new ResourceLocation("minecraft", "ambient.weather.thunder");

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlaySound(PlaySoundEvent17 event) {
        if (event.result == null || !THUNDER.equals(event.sound.getPositionedSoundLocation())) return;

        float fade = fadeHere();
        if (fade >= 1f) return; // above ground or shallow: untouched

        ISound sound = event.result;
        if (sound.getVolume() > 1f) {
            // Lightning: "loud everywhere" becomes 'fade' loudness everywhere.
            event.result = new FadedSound(sound, fade, ISound.AttenuationType.NONE);
        } else {
            // Ordinary sound (RainyDay's distant thunder): same sound, quieter.
            event.result = new FadedSound(sound, sound.getVolume() * fade, sound.getAttenuationType());
        }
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

    /** A copy of a sound with a different volume and distance falloff. */
    private static class FadedSound extends PositionedSound {

        FadedSound(ISound from, float volume, ISound.AttenuationType attenuation) {
            super(from.getPositionedSoundLocation());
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
