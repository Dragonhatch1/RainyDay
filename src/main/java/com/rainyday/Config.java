package com.rainyday;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;

public class Config {

    /** Dimension IDs RainyDay controls. 0 = Overworld. */
    public static Set<Integer> dimensions = new HashSet<>();

    /**
     * Perma Rain: true = it always rains (dry profiles such as Clear, and Thundering, are skipped).
     * false = dry profiles are part of the chain, so there are clear spells too.
     */
    public static boolean permaRain = false;

    /** Print "Starting <profile>" to the console whenever a profile begins. */
    public static boolean debug = false;

    /** Ambient sounds are multiplied by this when the player is under a roof. */
    public static float indoorSoundVolume = 0.4f;

    // HUD weather icon (players' own setting, saved by the in-game placement screen).
    public static final String[] HUD_ANCHORS = { "top_left", "top_right", "bottom_left", "bottom_right" };
    /** Corner the offsets are measured from: the corner nearest the icon when it was last placed. */
    public static String hudAnchor = "top_left";
    /** Distance from that corner to the icon's nearest edges, in GUI pixels. */
    public static int hudX = 4, hudY = 4;
    /** Icon size: 1.0 = 16 GUI pixels (about an item icon). */
    public static float hudScale = 1.0f;
    public static final float HUD_SCALE_MIN = 0.5f, HUD_SCALE_MAX = 4.0f;

    /** Kept so the placement screen can save while the game runs. */
    private static Configuration config;

    /** In chain order: the order of the 'profiles' list. */
    public static List<RainProfile> profiles = new ArrayList<>();

    /** Name of the special hail profile. It isn't part of the chain; it can only develop from one profile. */
    public static final String HAIL = "hail";
    /** The hail profile, or null if hail is turned off. */
    public static RainProfile hail = null;
    /** Hail can develop when this chain profile ends... */
    public static String hailFrom = "storm";
    /**
     * ...with this chance (rolled before the normal back / stay / forward chances). Hail never repeats: when it
     * ends it goes to the start of the chain (Clear with Perma Rain off, Drizzle with it on).
     */
    public static float hailChance = 0.25f;

    /** Name of the special thundering profile: distant thunder with no rain. Develops from Clear. */
    public static final String THUNDERING = "thundering";
    /** The thundering profile, or null if it's turned off (or Perma Rain is on). */
    public static RainProfile thundering = null;
    /** Thundering can develop when this chain profile ends... */
    public static String thunderingFrom = "clear";
    /** ...with this chance (rolled before the normal back / stay / forward chances). */
    public static float thunderingChance = 0.25f;
    /** When thundering ends: back goes to 'thunderingFrom', stay repeats it, forward goes here. */
    public static String thunderingForward = "heavy";

    // Falling hail (each player's own setting: how much hail their game draws).
    public static boolean hailParticles = true;
    /** How far from the player hail falls, in blocks. */
    public static int hailRadius = 16;
    /** New hailstones per tick at full strength, before the particle setting (All / Decreased / Minimal). */
    public static int hailPerTick = 40;

    /**
     * Damage (in half-hearts) hail does to an unprotected creature: a player or mob without a helmet, or a horse
     * without horse armor. 0 = hail never hurts. How often it hits is fixed in HailDamage (every 3 s on average).
     */
    public static float hailDamage = 2f;

    /**
     * Weather chain: when a profile ends, the chance to go back one, stay (a fresh roll of the same profile) or
     * go forward one. The first profile can't go back (its share goes forward); the last one wraps forward to
     * the first. Normalised to add up to 1.
     */
    public static float chanceBack = 0.20f, chanceStay = 0.35f, chanceForward = 0.45f;

    /** Distant thunder: vanilla's thunder sound, quieter and deeper than a real strike. */
    private static final AmbientSound DISTANT_THUNDER = new AmbientSound(
        "ambient.weather.thunder",
        15f,
        40f,
        0.5f,
        0.5f,
        0.7f);

    // name, rain min/max, thunder min/max, minutes min/max, ambient sound, rain splash sound
    // The order here is the default order of the weather chain: clear -> drizzle -> steady -> heavy -> storm.
    // Rain splash sounds: event to play instead of vanilla rain, volume multiplier, share of splash sounds kept.
    private static final RainProfile[] DEFAULTS = {
        new RainProfile("clear", 0f, 0f, 0f, 0f, 15f, 40f, null, RainSound.VANILLA),
        new RainProfile(
            "drizzle",
            0.3f,
            0.5f,
            0.0f,
            0.0f,
            15f,
            40f,
            null,
            new RainSound("rainyday:rain.drizzle", 1.0f, 0.8f)),
        new RainProfile(
            "steady",
            0.8f,
            1.0f,
            0.2f,
            0.3f,
            15f,
            40f,
            DISTANT_THUNDER,
            new RainSound("rainyday:rain.steady", 1.0f, 0.8f)),
        new RainProfile(
            "heavy",
            1.0f,
            1.0f,
            0.5f,
            0.7f,
            15f,
            40f,
            DISTANT_THUNDER,
            new RainSound("rainyday:rain.heavy", 1.2f, 1.0f)),
        new RainProfile(
            "storm",
            1.0f,
            1.0f,
            1.0f,
            1.0f,
            15f,
            25f,
            DISTANT_THUNDER,
            new RainSound("rainyday:rain.storm", 1.4f, 1.0f)), };

    /** Hail: storm strength, its own rain sound slot. Not in the chain; see the 'profile_hail' section. */
    private static final RainProfile HAIL_DEFAULT = new RainProfile(
        HAIL,
        1.0f,
        1.0f,
        1.0f,
        1.0f,
        10f,
        15f,
        DISTANT_THUNDER,
        new RainSound("rainyday:rain.hail", 1.4f, 1.0f));

    /** Thundering: no rain, thunder 0.3-0.8, distant thunder like Heavy. Not in the chain. */
    private static final RainProfile THUNDERING_DEFAULT = new RainProfile(
        THUNDERING,
        0f,
        0f,
        0.3f,
        0.8f,
        15f,
        25f,
        DISTANT_THUNDER,
        RainSound.VANILLA);

    /** A profile with no rain (Clear, Thundering). Skipped while Perma Rain is on. */
    public static boolean isDry(RainProfile p) {
        return p.rainMax <= 0.2f;
    }

    /** Can this profile run right now? With Perma Rain on, dry profiles and Thundering can't. */
    public static boolean allowed(RainProfile p) {
        return p != null && !(permaRain && (isDry(p) || isThundering(p)));
    }

    /** The chain as it runs right now: the 'profiles' list, minus dry profiles while Perma Rain is on. */
    public static List<RainProfile> activeChain() {
        if (!permaRain) return profiles;
        List<RainProfile> active = new ArrayList<>();
        for (RainProfile p : profiles) if (!isDry(p)) active.add(p);
        return active.isEmpty() ? profiles : active;
    }

    public static void load(File file) {
        Configuration cfg = new Configuration(file);
        config = cfg;
        cfg.addCustomCategoryComment(
            "general",
            "RainyDay moves the weather through the profiles listed below as a chain, in the order of\n"
                + "'profiles'. When a profile ends it stays, goes back one or goes forward one (see the chance settings).\n"
                + "To add a profile, add its name to 'profiles' and restart: a section for it is created here.");

        // First launch of this version: older configs had no 'permaRain' and no Clear profile.
        boolean firstWithClear = !cfg.getCategory("general")
            .containsKey("permaRain");
        permaRain = cfg.getBoolean(
            "permaRain",
            "general",
            false,
            "Perma Rain. true = it always rains: profiles with no rain (like 'clear') and 'thundering' are skipped.\n"
                + "false = clear spells are part of the chain too.");

        chanceBack = cfg.getFloat(
            "chanceBack",
            "general",
            chanceBack,
            0f,
            1f,
            "When a profile ends: chance to go back to the previous profile in the chain. "
                + "The first profile can't go back; this share goes to 'forward' instead.");
        chanceStay = cfg.getFloat(
            "chanceStay",
            "general",
            chanceStay,
            0f,
            1f,
            "When a profile ends: chance to stay on it (a fresh roll of strengths and duration).");
        chanceForward = cfg.getFloat(
            "chanceForward",
            "general",
            chanceForward,
            0f,
            1f,
            "When a profile ends: chance to go forward to the next profile. The last profile wraps to the first. "
                + "The three chances are scaled to add up to 1 if they don't already.");
        float sum = chanceBack + chanceStay + chanceForward;
        if (sum <= 0f) {
            RainyDay.LOG.warn("chanceBack + chanceStay + chanceForward is 0; profiles will always stay.");
            chanceBack = 0f;
            chanceStay = 1f;
            chanceForward = 0f;
        } else {
            chanceBack /= sum;
            chanceStay /= sum;
            chanceForward /= sum;
        }

        debug = cfg.getBoolean(
            "debug",
            "general",
            false,
            "Print 'Starting <profile>' to the console (and log) each time a weather profile begins.");

        indoorSoundVolume = cfg.getFloat(
            "indoorSoundVolume",
            "general",
            indoorSoundVolume,
            0f,
            1f,
            "Profile sounds are multiplied by this when the player is under a roof (0 = silent indoors).");

        int[] dims = cfg
            .get(
                "general",
                "dimensions",
                new int[] { 0 },
                "Dimension IDs where it always rains. 0 = Overworld. Only list dimensions that have their own weather "
                    + "(most vanilla-style dimensions just copy the Overworld's weather).")
            .getIntList();
        dimensions.clear();
        for (int d : dims) dimensions.add(d);

        String[] defaultNames = new String[DEFAULTS.length];
        for (int i = 0; i < DEFAULTS.length; i++) defaultNames[i] = DEFAULTS[i].name;
        String[] names = cfg
            .get(
                "general",
                "profiles",
                defaultNames,
                "Names of the rain profiles to use, in chain order. The first can't go back; the last wraps forward "
                    + "to the first. A new world starts at the first.")
            .getStringList();

        if (firstWithClear && !contains(names, "clear")) {
            // One-time update for configs from before Clear existed: put it at the start of the chain.
            String[] withClear = new String[names.length + 1];
            withClear[0] = "clear";
            System.arraycopy(names, 0, withClear, 1, names.length);
            names = withClear;
            cfg.getCategory("general")
                .get("profiles")
                .set(names);
            RainyDay.LOG.info("Added 'clear' to the start of the profiles chain (one-time config update).");
        }

        profiles.clear();
        for (String name : names) {
            if (name.equals(HAIL) || name.equals(THUNDERING)) {
                RainyDay.LOG.warn("'{}' is a special profile and can't be in the 'profiles' chain; skipping it.", name);
                continue;
            }
            profiles.add(loadProfile(cfg, name, defaultFor(name)));
        }

        if (profiles.isEmpty()) {
            RainyDay.LOG.warn("No rain profiles listed; using plain steady rain.");
            profiles.add(new RainProfile("steady", 1f, 1f, 0f, 0f, 10f, 40f, null, RainSound.VANILLA));
        }

        loadHail(cfg);
        loadThundering(cfg);
        loadHud(cfg);

        // Perma Rain at the top of 'general'; the rest follow in their usual (alphabetical) order.
        List<String> order = new ArrayList<>();
        order.add("permaRain");
        cfg.setCategoryPropertyOrder("general", order);

        if (cfg.hasChanged()) cfg.save();
    }

    /** One profile's section: strengths, length and sounds. Used for chain profiles and for hail. */
    private static RainProfile loadProfile(Configuration cfg, String name, RainProfile d) {
        String cat = "profile_" + name;
        if (!name.equals(HAIL) && !name.equals(THUNDERING)) {
            cfg.addCustomCategoryComment(
                cat,
                "Rain profile '" + name
                    + "'. Each time it starts, rain and thunder strength are picked at random "
                    + "between their min and max. Set min = max for a fixed value.");
        }

        // Configs from an older version had single 'rain'/'thunder' values: use them as both min and max.
        float oldRain = takeOldValue(cfg, cat, "rain", -1f);
        float oldThunder = takeOldValue(cfg, cat, "thunder", -1f);
        float rainDefMin = oldRain >= 0 ? oldRain : d.rainMin, rainDefMax = oldRain >= 0 ? oldRain : d.rainMax;
        float thDefMin = oldThunder >= 0 ? oldThunder : d.thunderMin;
        float thDefMax = oldThunder >= 0 ? oldThunder : d.thunderMax;

        String rainHelp = "1 = normal vanilla rain, lower = fainter. Above 0.2 counts as rain; 0 = no rain "
            + "(a dry profile, skipped while Perma Rain is on).";
        float rainMin = cfg.getFloat("rainMin", cat, rainDefMin, 0f, 1f, "Lowest rain strength. " + rainHelp);
        float rainMax = cfg.getFloat("rainMax", cat, rainDefMax, 0f, 1f, "Highest rain strength.");
        String thunderHelp = "Darkens the sky. Lightning (and daytime mob spawning) only happens when "
            + "rain x thunder is above 0.9.";
        float thMin = cfg.getFloat("thunderMin", cat, thDefMin, 0f, 1f, "Lowest thunder strength. " + thunderHelp);
        float thMax = cfg.getFloat("thunderMax", cat, thDefMax, 0f, 1f, "Highest thunder strength.");
        float min = cfg.getFloat("minMinutes", cat, d.minMinutes, 0.05f, 100000f, "Shortest this profile lasts.");
        float max = cfg.getFloat("maxMinutes", cat, d.maxMinutes, 0.05f, 100000f, "Longest this profile lasts.");
        // 'weight' is no longer used (the chain replaced weighted random picks): drop it from old configs.
        if (cfg.getCategory(cat)
            .containsKey("weight")) {
            cfg.getCategory(cat)
                .remove("weight");
        }

        return new RainProfile(
            name,
            rainMin,
            rainMax,
            thMin,
            thMax,
            min,
            max,
            loadSound(cfg, cat, d),
            loadRainSound(cfg, cat, d));
    }

    /** The special hail profile: its own section, plus the rules for when it happens. */
    private static void loadHail(Configuration cfg) {
        String cat = "profile_" + HAIL;
        cfg.addCustomCategoryComment(
            cat,
            "Special profile 'hail'. It isn't part of the chain: when the 'developsFrom' profile ends, there's a\n"
                + "'chance' it turns into hail (rolled before the normal back / stay / forward chances). Hail never\n"
                + "repeats: when it ends it goes to the start of the chain (clear, or drizzle with Perma Rain on).\n"
                + "The falling-hail settings are each player's own.");

        boolean enabled = cfg.getBoolean("enabled", cat, true, "Turn hail on or off.");
        hailFrom = cfg.getString(
            "developsFrom",
            cat,
            hailFrom,
            "Chain profile that can develop into hail when it ends.")
            .trim();
        hailChance = cfg.getFloat(
            "chance",
            cat,
            hailChance,
            0f,
            1f,
            "Chance that 'developsFrom' turns into hail when it ends, 0-1. The rest of the time the chain "
                + "carries on as normal.");
        // 'goesTo' is gone: hail now always goes to the start of the chain. Drop it from older configs.
        if (cfg.getCategory(cat)
            .containsKey("goesTo")) {
            cfg.getCategory(cat)
                .remove("goesTo");
        }

        RainProfile loaded = loadProfile(cfg, HAIL, HAIL_DEFAULT);

        hailParticles = cfg.getBoolean(
            "particles",
            cat,
            hailParticles,
            "Draw falling, bouncing hailstones during hail (your own game only). Off = hail looks like a storm.");
        hailRadius = cfg.getInt(
            "particleRadius",
            cat,
            hailRadius,
            4,
            48,
            "How far from you hail falls, in blocks. Bigger = more of the yard covered, but more hailstones.");
        hailPerTick = cfg.getInt(
            "particlesPerTick",
            cat,
            hailPerTick,
            0,
            400,
            "New hailstones each tick at full strength. Halved on 'Decreased' particles, a fifth on 'Minimal'.");

        hailDamage = cfg.getFloat(
            "damage",
            cat,
            hailDamage,
            0f,
            40f,
            "Damage hail does under open sky to players and mobs with nothing on their head, and to horses "
                + "without horse armor (about one hit every 3 seconds). 2 = 1 heart; 0 = off. Can kill. "
                + "Not on Peaceful, and not to players in Creative.");
        // 'damageAverageSeconds' is now fixed in the code (HailDamage): drop it from older configs.
        if (cfg.getCategory(cat)
            .containsKey("damageAverageSeconds")) {
            cfg.getCategory(cat)
                .remove("damageAverageSeconds");
        }

        hail = null;
        if (!enabled) return;
        if (chainByName(hailFrom) == null) {
            RainyDay.LOG.warn("Hail 'developsFrom' = '{}' isn't in the profiles chain; hail won't happen.", hailFrom);
        }
        hail = loaded;
    }

    /** The special thundering profile: its own section, plus the rules for when it happens. */
    private static void loadThundering(Configuration cfg) {
        String cat = "profile_" + THUNDERING;
        cfg.addCustomCategoryComment(
            cat,
            "Special profile 'thundering': distant thunder with no rain and no lightning. It isn't part of the chain:\n"
                + "when 'developsFrom' ends there's a 'chance' it turns into thundering (rolled before the normal\n"
                + "chances). When thundering ends it uses the normal back / stay / forward chances: back goes to\n"
                + "'developsFrom', stay repeats thundering, forward goes to 'goesForwardTo'. Off while Perma Rain is on.");

        boolean enabled = cfg.getBoolean("enabled", cat, true, "Turn thundering on or off.");
        thunderingFrom = cfg.getString(
            "developsFrom",
            cat,
            thunderingFrom,
            "Chain profile that can develop into thundering when it ends (and where 'back' goes).")
            .trim();
        thunderingChance = cfg.getFloat(
            "chance",
            cat,
            thunderingChance,
            0f,
            1f,
            "Chance that 'developsFrom' turns into thundering when it ends, 0-1.");
        thunderingForward = cfg.getString(
            "goesForwardTo",
            cat,
            thunderingForward,
            "Chain profile thundering goes to when it moves forward.")
            .trim();

        RainProfile loaded = loadProfile(cfg, THUNDERING, THUNDERING_DEFAULT);

        thundering = null;
        if (!enabled || permaRain) return;
        if (chainByName(thunderingFrom) == null) {
            RainyDay.LOG.warn(
                "Thundering 'developsFrom' = '{}' isn't in the profiles chain; thundering won't happen.",
                thunderingFrom);
            return;
        }
        if (chainByName(thunderingForward) == null) {
            String first = profiles.get(0).name;
            RainyDay.LOG.warn(
                "Thundering 'goesForwardTo' = '{}' isn't in the profiles chain; using '{}' instead.",
                thunderingForward,
                first);
            thunderingForward = first;
        }
        thundering = loaded;
    }

    private static boolean contains(String[] names, String name) {
        for (String n : names) if (n.trim().equals(name)) return true;
        return false;
    }

    private static void loadHud(Configuration cfg) {
        cfg.addCustomCategoryComment(
            "hud",
            "Weather icon on your screen (only for players who have RainyDay installed). Easiest to change in game: "
                + "press the RainyDay HUD key (default H) and drag the icon; use the mouse wheel to resize it.");
        hudAnchor = cfg.getString(
            "anchor",
            "hud",
            hudAnchor,
            "Corner the offsets are measured from: top_left, top_right, bottom_left or bottom_right.",
            HUD_ANCHORS);
        boolean known = false;
        for (String a : HUD_ANCHORS) known |= a.equals(hudAnchor);
        if (!known) hudAnchor = "top_left";
        hudX = cfg.getInt("offsetX", "hud", hudX, 0, 10000, "Distance from that corner, sideways, in GUI pixels.");
        hudY = cfg.getInt("offsetY", "hud", hudY, 0, 10000, "Distance from that corner, up or down, in GUI pixels.");
        hudScale = cfg.getFloat(
            "scale",
            "hud",
            hudScale,
            HUD_SCALE_MIN,
            HUD_SCALE_MAX,
            "Icon size. 1.0 = 16 GUI pixels; 0.5 to 4.0.");
    }

    /** Saves the HUD icon position and size (called by the placement screen). */
    public static void saveHud() {
        if (config == null) return;
        config.getCategory("hud")
            .get("anchor")
            .set(hudAnchor);
        config.getCategory("hud")
            .get("offsetX")
            .set(hudX);
        config.getCategory("hud")
            .get("offsetY")
            .set(hudY);
        config.getCategory("hud")
            .get("scale")
            .set(hudScale);
        config.save();
    }

    private static AmbientSound loadSound(Configuration cfg, String cat, RainProfile d) {
        // Profiles without a default sound still get the settings, with an empty name, so one is easy to add.
        AmbientSound s = d.sound != null ? d.sound : new AmbientSound("", 15f, 40f, 0.5f, 0.5f, 0.7f);

        String event = cfg.getString(
            "sound",
            cat,
            s.event,
            "Sound played near each player every so often during this profile. Empty = no sound. "
                + "e.g. ambient.weather.thunder (vanilla thunder). Players' resource packs decide which file plays.");
        float minSec = cfg
            .getFloat("soundMinSeconds", cat, s.minSeconds, 1f, 3600f, "Shortest gap between sounds, in seconds.");
        float maxSec = cfg
            .getFloat("soundMaxSeconds", cat, s.maxSeconds, 1f, 3600f, "Longest gap between sounds, in seconds.");
        float volume = cfg.getFloat(
            "soundVolume",
            cat,
            s.volume,
            0.01f,
            1f,
            "Roughly how loud the sound is to the player, 0-1. Real lightning strikes play at full volume.");
        float pitchMin = cfg.getFloat(
            "soundPitchMin",
            cat,
            s.pitchMin,
            0.5f,
            2f,
            "Lowest pitch. Lower = deeper and more distant-sounding. Players' games limit pitch to 0.5-2.");
        float pitchMax = cfg.getFloat("soundPitchMax", cat, s.pitchMax, 0.5f, 2f, "Highest pitch.");

        event = event.trim();
        if (event.isEmpty()) return null;
        return new AmbientSound(event, minSec, maxSec, volume, pitchMin, pitchMax);
    }

    private static RainSound loadRainSound(Configuration cfg, String cat, RainProfile d) {
        RainSound r = d.rainSound;
        String sound = cfg.getString(
            "rainSound",
            cat,
            r.sound,
            "Plays instead of vanilla's rain splash sound during this profile, for players who have RainyDay "
                + "installed (others hear normal rain). Empty = vanilla rain. e.g. rainyday:rain.heavy. "
                + "If the sound isn't defined in any sounds.json, players hear vanilla rain.");
        float volume = cfg.getFloat(
            "rainSoundVolume",
            cat,
            r.volume,
            0f,
            5f,
            "Multiplies the rain splash volume (vanilla plays it at 0.2, or 0.1 under a roof). 1 = unchanged.");
        float chance = cfg.getFloat(
            "rainSoundChance",
            cat,
            r.chance,
            0f,
            1f,
            "Share of rain splash sounds that play, 0-1. Vanilla plays about 7 a second; 0.5 = about half as many, "
                + "for a lighter, sparser sound. 0 = silent rain.");
        return new RainSound(sound, volume, chance);
    }

    /** Reads and removes a key left over from an older config version. Returns fallback if absent. */
    private static float takeOldValue(Configuration cfg, String cat, String key, float fallback) {
        ConfigCategory category = cfg.getCategory(cat);
        if (!category.containsKey(key)) return fallback;
        float value = (float) category.get(key)
            .getDouble();
        category.remove(key);
        return value;
    }

    private static RainProfile defaultFor(String name) {
        for (RainProfile p : DEFAULTS) if (p.name.equals(name)) return p;
        return new RainProfile(name, 1.0f, 1.0f, 0.0f, 0.0f, 10f, 30f, null, RainSound.VANILLA);
    }

    /** Any profile by name: a chain profile, or hail if it's turned on. Null if unknown. */
    public static RainProfile byName(String name) {
        RainProfile p = chainByName(name);
        if (p == null && hail != null && hail.name.equals(name)) p = hail;
        if (p == null && thundering != null && thundering.name.equals(name)) p = thundering;
        return p;
    }

    /** A profile in the chain (the 'profiles' list) by name. Null if it isn't in the chain. */
    public static RainProfile chainByName(String name) {
        for (RainProfile p : profiles) if (p.name.equals(name)) return p;
        return null;
    }

    public static boolean isHail(RainProfile p) {
        return p != null && p == hail;
    }

    public static boolean isThundering(RainProfile p) {
        return p != null && p == thundering;
    }
}
