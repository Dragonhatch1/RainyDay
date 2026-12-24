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
     * Dimensions that copy the Overworld's weather (like the Twilight Forest) follow RainyDay automatically: they
     * show the Overworld's profile. IDs listed here are left out (no HUD icon, TV static, vanilla rain sounds).
     */
    public static Set<Integer> followerExclude = new HashSet<>();

    /**
     * Perma Rain: true = it always rains (dry profiles such as Clear, and Thundering, are skipped).
     * false = dry profiles are part of the chain, so there are clear spells too.
     */
    public static boolean permaRain = false;

    /** Print "Starting <profile>" to the console whenever a profile begins. */
    public static boolean debug = false;

    /** Distant thunder is multiplied by this when the player is under a roof (0 = silent indoors). Tune by hand. */
    public static final float indoorSoundVolume = 0.4f;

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

    /** The clear profile: no rain, no thunder, no sounds. Thundering develops from it. */
    public static final String CLEAR = "clear";

    /** Name of the special hail profile. It isn't part of the chain; it can only develop from Storm. */
    public static final String HAIL = "hail";
    /** The hail profile (null only before the config has loaded). */
    public static RainProfile hail = null;
    /** Hail can develop when this chain profile ends... */
    public static final String hailFrom = "storm";
    /**
     * ...with this chance (rolled before the normal back / stay / forward chances). Hail never repeats: when it
     * ends it goes to the start of the chain (Clear with Perma Rain off, Drizzle with it on).
     */
    public static float hailChance = 0.25f;

    /** Name of the special thundering profile: distant thunder with no rain. Develops from Clear. */
    public static final String THUNDERING = "thundering";
    /** The thundering profile, or null while Perma Rain is on. */
    public static RainProfile thundering = null;
    /** Thundering can develop when this chain profile ends... */
    public static final String thunderingFrom = CLEAR;
    /** ...with this chance (rolled before the normal back / stay / forward chances). */
    public static float thunderingChance = 0.25f;
    /** When thundering ends: back goes to 'thunderingFrom', stay repeats it, forward goes here. */
    public static final String thunderingForward = "heavy";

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

    /*
     * Distant thunder: vanilla's thunder sound, quieter and deeper than a real strike. One per profile.
     * Fixed here, not in the config. Tune by hand:
     * new AmbientSound(event, seconds between sounds min, max, volume, pitch min, pitch max).
     * A profile with null instead has no distant thunder.
     */
    private static final String THUNDER_SOUND = "ambient.weather.thunder";
    /** Steady: a rare, quiet, low rumble (every 4-6 minutes). */
    private static final AmbientSound STEADY_THUNDER = new AmbientSound(THUNDER_SOUND, 240f, 360f, 0.3f, 0.5f, 0.5f);
    /** Heavy: every 1.5-2 minutes. */
    private static final AmbientSound HEAVY_THUNDER = new AmbientSound(THUNDER_SOUND, 90f, 120f, 0.5f, 0.5f, 0.6f);
    /** Storm: frequent and louder (every 20-35 seconds). */
    private static final AmbientSound STORM_THUNDER = new AmbientSound(THUNDER_SOUND, 20f, 35f, 0.7f, 0.6f, 0.8f);
    /** Hail: every 20-35 seconds. */
    private static final AmbientSound HAIL_THUNDER = new AmbientSound(THUNDER_SOUND, 20f, 35f, 0.5f, 0.5f, 0.7f);
    /** Thundering: every 3-4 minutes. */
    private static final AmbientSound THUNDERING_THUNDER = new AmbientSound(
        THUNDER_SOUND,
        180f,
        240f,
        0.3f,
        0.5f,
        0.6f);

    // name, rain min/max, thunder min/max, minutes min/max, ambient sound, rain splash sound
    // The order here is the default order of the weather chain: clear -> drizzle -> steady -> heavy -> storm.
    // Rain splash sounds are fixed here, not in the config. Tune by hand:
    // new RainSound(event to play instead of vanilla rain, volume multiplier, share of splash sounds that play).
    private static final RainProfile[] DEFAULTS = {
        new RainProfile("clear", 0f, 0f, 0f, 0f, 15f, 40f, null, RainSound.SILENT),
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
            STEADY_THUNDER,
            new RainSound("rainyday:rain.steady", 1.0f, 0.8f)),
        new RainProfile(
            "heavy",
            1.0f,
            1.0f,
            0.5f,
            0.7f,
            15f,
            40f,
            HEAVY_THUNDER,
            new RainSound("rainyday:rain.heavy", 1.2f, 1.0f)),
        new RainProfile(
            "storm",
            1.0f,
            1.0f,
            1.0f,
            1.0f,
            15f,
            25f,
            STORM_THUNDER,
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
        HAIL_THUNDER,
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
        THUNDERING_THUNDER,
        RainSound.SILENT);

    /** A profile with no rain (Clear, Thundering). Skipped while Perma Rain is on. */
    public static boolean isDry(RainProfile p) {
        return p.rainMax <= 0.2f;
    }

    /** Can this profile run right now? With Perma Rain on, dry profiles and Thundering can't. */
    public static boolean allowed(RainProfile p) {
        return p != null && !(permaRain && (isDry(p) || isThundering(p)));
    }

    /**
     * The chain as it runs right now: the 'profiles' list, minus dry profiles while Perma Rain is on. Never empty
     * once the config has loaded (see load).
     */
    public static List<RainProfile> activeChain() {
        if (!permaRain) return profiles;
        List<RainProfile> active = new ArrayList<>();
        for (RainProfile p : profiles) if (!isDry(p)) active.add(p);
        return active;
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

        // 'indoorSoundVolume' is now fixed in the code: drop it from older configs.
        removeKeys(cfg, "general", "indoorSoundVolume");

        int[] dims = cfg
            .get(
                "general",
                "dimensions",
                new int[] { 0 },
                "Dimension IDs whose weather RainyDay runs. 0 = Overworld. Normally just 0: other dimensions copy the "
                    + "Overworld's weather and follow it automatically (see followerExclude); only list a dimension "
                    + "here if a mod gives it weather of its own.")
            .getIntList();
        dimensions.clear();
        for (int d : dims) dimensions.add(d);

        int[] excluded = cfg
            .get(
                "general",
                "followerExclude",
                new int[0],
                "Dimensions that copy the Overworld's weather follow RainyDay automatically: rain sounds, distant "
                    + "thunder, hail, the HUD icon and the Weather TV all show the Overworld's weather there. List "
                    + "dimension IDs here to leave them out (e.g. space dimensions where rain never falls).")
            .getIntList();
        followerExclude.clear();
        for (int d : excluded) followerExclude.add(d);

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

        if (activeChain().isEmpty()) {
            RainyDay.LOG.warn(
                permaRain ? "Perma Rain is on but no listed profile has rain; using plain steady rain."
                    : "No rain profiles listed; using plain steady rain.");
            // Replaces a 'steady' that was set to be dry: profiles are looked up by name, so it would be found first.
            profiles.removeIf(p -> p.name.equals("steady"));
            profiles.add(new RainProfile("steady", 1f, 1f, 0f, 0f, 10f, 40f, null, RainSound.VANILLA));
        }

        loadHail(cfg);
        loadThundering(cfg);
        loadHud(cfg);

        // Layout of 'general': toggles first, then the chain chances together, then dimensions and profiles.
        List<String> order = new ArrayList<>();
        for (String key : new String[] { "debug", "permaRain", "chanceBack", "chanceForward", "chanceStay",
            "dimensions", "followerExclude", "profiles" }) order.add(key);
        cfg.setCategoryPropertyOrder("general", order);

        // Always written, so an existing config file picks up the current layout (order of settings) too.
        cfg.save();
    }

    /** One profile's section: strengths, length and sounds. Used for chain profiles and for hail. */
    /**
     * One profile's section, grouped: strength, then length. (Sounds are fixed in the code.) Clear only has its
     * length (it has no rain, thunder or sounds); Thundering has no rain settings (its rain is always 0).
     */
    private static RainProfile loadProfile(Configuration cfg, String name, RainProfile d) {
        String cat = "profile_" + name;
        boolean clear = name.equals(CLEAR), thunderingProfile = name.equals(THUNDERING);
        boolean hasRain = !clear && !thunderingProfile, hasThunder = !clear;
        if (!name.equals(HAIL) && !thunderingProfile) {
            cfg.addCustomCategoryComment(
                cat,
                clear ? "Profile 'clear': no rain, no thunder. Skipped while Perma Rain is on."
                    : "Rain profile '" + name
                        + "'. Each time it starts, rain and thunder strength are picked at random "
                        + "between their min and max. Set min = max for a fixed value.");
        }

        // Configs from an older version had single 'rain'/'thunder' values: use them as both min and max.
        float oldRain = takeOldValue(cfg, cat, "rain", -1f);
        float oldThunder = takeOldValue(cfg, cat, "thunder", -1f);
        // Settings that no longer exist: 'weight' (replaced by the chain).
        removeKeys(cfg, cat, "weight");

        float rainMin = 0f, rainMax = 0f, thMin = 0f, thMax = 0f;
        if (hasRain) {
            String rainHelp = "1 = normal vanilla rain, lower = fainter. Above 0.2 counts as rain; 0 = no rain.";
            rainMin = cfg.getFloat(
                "rainMin",
                cat,
                oldRain >= 0 ? oldRain : d.rainMin,
                0f,
                1f,
                "Lowest rain strength. " + rainHelp);
            rainMax = cfg
                .getFloat("rainMax", cat, oldRain >= 0 ? oldRain : d.rainMax, 0f, 1f, "Highest rain strength.");
        } else {
            removeKeys(cfg, cat, "rainMin", "rainMax");
        }
        if (hasThunder) {
            String thunderHelp = "Darkens the sky. Lightning (and daytime mob spawning) only happens when "
                + "rain x thunder is above 0.9.";
            thMin = cfg.getFloat(
                "thunderMin",
                cat,
                oldThunder >= 0 ? oldThunder : d.thunderMin,
                0f,
                1f,
                "Lowest thunder strength. " + thunderHelp);
            thMax = cfg.getFloat(
                "thunderMax",
                cat,
                oldThunder >= 0 ? oldThunder : d.thunderMax,
                0f,
                1f,
                "Highest thunder strength.");
        } else {
            removeKeys(cfg, cat, "thunderMin", "thunderMax");
        }
        float min = cfg.getFloat("minMinutes", cat, d.minMinutes, 0.05f, 100000f, "Shortest this profile lasts.");
        float max = cfg.getFloat("maxMinutes", cat, d.maxMinutes, 0.05f, 100000f, "Longest this profile lasts.");

        // All sounds are fixed in the code (see DEFAULTS and the *_THUNDER sounds): rain splash sounds, and the
        // distant thunder's sound, volume, timing and pitch.
        removeKeys(
            cfg,
            cat,
            "rainSound",
            "rainSoundVolume",
            "rainSoundChance",
            "sound",
            "soundVolume",
            "soundMinSeconds",
            "soundMaxSeconds",
            "soundPitchMin",
            "soundPitchMax");
        // Dry profiles (Clear, Thundering) are silent: no vanilla rain sound while the last rain fades out.
        RainSound rainSound = hasRain ? d.rainSound : RainSound.SILENT;
        AmbientSound sound = hasThunder ? d.sound : null;

        // Like settings together, in this order (anything else, e.g. hail's own settings, goes first).
        List<String> order = new ArrayList<>();
        for (String key : new String[] { "chance", "damage", "rainMin", "rainMax", "thunderMin", "thunderMax",
            "minMinutes", "maxMinutes" }) order.add(key);
        cfg.setCategoryPropertyOrder(cat, order);

        return new RainProfile(name, rainMin, rainMax, thMin, thMax, min, max, sound, rainSound);
    }

    /** Removes settings that no longer exist (or don't apply to this profile) from older configs. */
    private static void removeKeys(Configuration cfg, String cat, String... keys) {
        ConfigCategory category = cfg.getCategory(cat);
        // remove() marks the config as changed even for a missing key, so check first.
        for (String key : keys) if (category.containsKey(key)) category.remove(key);
    }

    /** The special hail profile: its own section, plus its chance and damage. */
    private static void loadHail(Configuration cfg) {
        String cat = "profile_" + HAIL;
        cfg.addCustomCategoryComment(
            cat,
            "Special profile 'hail'. It isn't part of the chain: when Storm ends, there's a 'chance' it turns into\n"
                + "hail (rolled before the normal back / stay / forward chances). Hail never repeats: when it ends it\n"
                + "goes to the start of the chain (clear, or drizzle with Perma Rain on).");

        hailChance = cfg.getFloat(
            "chance",
            cat,
            hailChance,
            0f,
            1f,
            "Chance that Storm turns into hail when it ends, 0-1. 0 = no hail.");
        hailDamage = cfg.getFloat(
            "damage",
            cat,
            hailDamage,
            0f,
            40f,
            "Damage hail does under open sky to players and mobs with nothing on their head, and to horses "
                + "without horse armor (about one hit every 3 seconds; helmets lose durability instead). "
                + "2 = 1 heart; 0 = off. Can kill. Not on Peaceful, and not to players in Creative.");
        // Settings that are gone (now fixed in the code) from older configs.
        removeKeys(
            cfg,
            cat,
            "enabled",
            "developsFrom",
            "goesTo",
            "particles",
            "particleRadius",
            "particlesPerTick",
            "damageAverageSeconds");

        hail = loadProfile(cfg, HAIL, HAIL_DEFAULT);
        if (chainByName(hailFrom) == null) {
            RainyDay.LOG.warn("'{}' isn't in the profiles chain, so hail can't happen.", hailFrom);
        }
    }

    /** The special thundering profile: its own section, plus its chance. */
    private static void loadThundering(Configuration cfg) {
        String cat = "profile_" + THUNDERING;
        cfg.addCustomCategoryComment(
            cat,
            "Special profile 'thundering': distant thunder with no rain and no lightning. It isn't part of the chain:\n"
                + "when Clear ends there's a 'chance' it turns into thundering (rolled before the normal chances).\n"
                + "When thundering ends it uses the normal back / stay / forward chances: back to Clear, stay, or\n"
                + "forward to Heavy. Off while Perma Rain is on.");

        thunderingChance = cfg.getFloat(
            "chance",
            cat,
            thunderingChance,
            0f,
            1f,
            "Chance that Clear turns into thundering when it ends, 0-1. 0 = no thundering.");
        // Settings that are gone (now fixed in the code) from older configs.
        removeKeys(cfg, cat, "enabled", "developsFrom", "goesForwardTo");

        RainProfile loaded = loadProfile(cfg, THUNDERING, THUNDERING_DEFAULT);
        thundering = permaRain ? null : loaded;
        if (thundering != null && chainByName(thunderingFrom) == null) {
            RainyDay.LOG.warn("'{}' isn't in the profiles chain, so thundering can't happen.", thunderingFrom);
        }
        if (thundering != null && chainByName(thunderingForward) == null) {
            RainyDay.LOG.warn(
                "'{}' isn't in the profiles chain; thundering will go to the start of the chain instead.",
                thunderingForward);
        }
    }

    private static boolean contains(String[] names, String name) {
        for (String n : names) if (n.trim()
            .equals(name)) return true;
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
