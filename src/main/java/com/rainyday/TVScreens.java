package com.rainyday;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Which animation the Weather TVs show, on players' games only.
 *
 * Each screen shows the current profile's animation. When the profile changes, the screens show static for
 * STATIC_TICKS first, like changing channels. Where there's no weather (Nether, End, unmanaged dimensions) or
 * before the server has said which profile is on, they show static.
 *
 * Minecraft draws blocks once and keeps that picture until something in the chunk changes, so a TV wouldn't
 * switch screens on its own. BlockWeatherTV reports every TV screen it draws; when the screen should change,
 * this asks the game to redraw just those blocks. Nothing is done between changes.
 *
 * Flat TVs show the next profile and its presenter instead. They're drawn every frame, so they need no redrawing.
 */
public final class TVScreens {

    /** Screen name shown during channel changes and where there's no weather. */
    public static final String STATIC = "static";
    /** How long the static shows when the profile changes: 10 ticks = half a second. Tune by hand. */
    private static final int STATIC_TICKS = 10;

    /** TV screens drawn in the current world (chunk drawing can run on other threads, hence concurrent). */
    private static final Set<Pos> screens = ConcurrentHashMap.newKeySet();

    private static volatile String showing = STATIC;
    private static String profile = "";
    private static int staticLeft = 0;
    private static WorldClient world = null;

    /** Profiles there's a Flat TV picture for; any other shows static. */
    private static final Set<String> FLAT_PICTURES = new HashSet<>(
        Arrays.asList("clear", "drizzle", "steady", "heavy", "storm", "hail", "thundering"));
    private static String flatShowing = STATIC;
    private static String flatNow = "";
    private static int flatStaticLeft = 0;

    private TVScreens() {}

    /** The screen the TVs should show right now: a profile name, or STATIC. */
    public static String showing() {
        return showing;
    }

    /** The picture the Flat TVs show right now: "(profile)_(man or woman)", or STATIC. */
    public static String flatShowing() {
        return flatShowing;
    }

    /** Static for a moment when the weather, the forecast or the presenter changes, then the forecast. */
    private static void tickFlat(String current) {
        String forecast = ClientRainState.forecast(), now = current + "/" + forecast;
        if (!now.equals(flatNow)) {
            flatNow = now;
            flatStaticLeft = STATIC_TICKS;
            flatShowing = STATIC;
        } else if (flatStaticLeft > 0 && --flatStaticLeft == 0) {
            int end = forecast.lastIndexOf('_');
            flatShowing = end > 0 && FLAT_PICTURES.contains(forecast.substring(0, end)) ? forecast : STATIC;
        }
    }

    /** Called by BlockWeatherTV whenever it draws a TV screen. */
    static void seen(int x, int y, int z) {
        screens.add(new Pos(x, y, z));
    }

    /** Runs every client tick (FML's event bus). */
    public static class Ticker {

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            WorldClient now = Minecraft.getMinecraft().theWorld;
            if (now != world) { // new world or dimension: forget the old TVs
                world = now;
                screens.clear();
            }
            if (now == null) return;

            String current = ClientRainState.profile();
            tickFlat(current);
            if (!current.equals(profile)) { // the weather changed: static first
                profile = current;
                staticLeft = STATIC_TICKS;
                show(STATIC);
            } else if (staticLeft > 0 && --staticLeft == 0) {
                show(profile.isEmpty() ? STATIC : profile); // no profile = no weather here: stay on static
            }
        }
    }

    private static void show(String screen) {
        if (screen.equals(showing)) return;
        showing = screen;
        WorldClient w = world;
        if (w == null) return;
        for (Pos p : screens) {
            if (w.getBlock(p.x, p.y, p.z) == RainyDay.weatherTV)
                w.markBlockRangeForRenderUpdate(p.x, p.y, p.z, p.x, p.y, p.z);
            else screens.remove(p); // broken or replaced
        }
    }

    private static final class Pos {

        final int x, y, z;

        Pos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Pos)) return false;
            Pos p = (Pos) o;
            return p.x == x && p.y == y && p.z == z;
        }

        @Override
        public int hashCode() {
            return (x * 31 + y) * 31 + z;
        }
    }
}
