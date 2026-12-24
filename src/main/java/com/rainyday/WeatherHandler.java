package com.rainyday;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.network.play.server.S2BPacketChangeGameState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.DerivedWorldInfo;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.DimensionManager;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;

/**
 * How it works (see World.updateWeatherBody in vanilla):
 * Every tick, vanilla nudges rain strength and thunder strength 0.01 toward 1 if its "raining"/"thundering"
 * switch is on, or toward 0 if it's off, then sends any change to players.
 *
 * RainyDay runs just before that each tick and flips those switches so vanilla nudges the strengths toward
 * the current profile's rolled targets. Vanilla keeps doing the fading, lightning, snow and syncing to
 * players. Vanilla's own weather timers are held high so they never interfere.
 *
 * Profiles form a chain in the order of the config's 'profiles' list (drizzle -> steady -> heavy -> storm).
 * When one ends it stays, goes back one or goes forward one (Config.chanceBack/Stay/Forward). The first
 * profile can't go back (that share goes forward); the last one wraps forward to the first.
 *
 * The chain is planned one step ahead: whenever a profile starts, the following profile and its length are
 * rolled right away and saved (WeatherState.nextProfile / nextTicks), so the Weather TV can forecast it.
 * When the current profile ends, that planned profile is the one that starts.
 *
 * With Perma Rain off, the chain also includes dry profiles (Clear), and Clear has a Config.thunderingChance (25%)
 * of turning into Thundering, a dry profile with distant thunder that moves back to Clear, stays or goes forward
 * to Heavy. With Perma Rain on, dry profiles and Thundering are skipped.
 *
 * Hail is a special profile outside the chain: when Config.hailFrom (storm) ends, Config.hailChance is rolled
 * first; if it hits, hail comes next. Otherwise the normal back / stay / forward roll decides. Hail never repeats:
 * after hail comes the start of the chain (Clear, or Drizzle with Perma Rain on).
 */
public class WeatherHandler {

    private static final int HOLD_TICKS = 1_000_000;

    private final Random rand = new Random();
    private final AmbientSoundPlayer sounds = new AmbientSoundPlayer();
    /** Worlds where every player was asleep at the start of the previous tick. Weak so unloaded worlds drop out. */
    private final Set<World> wereAsleep = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());

    /** Followers whose strengths were already matched to the Overworld's since they loaded. */
    private final Set<World> matched = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());
    /** Followers matched this tick, whose players still have to be told the new strengths. */
    private final Set<World> unsent = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.side != Side.SERVER) return;
        World world = event.world;
        if (event.phase == TickEvent.Phase.END) {
            if (unsent.remove(world)) sendStrengths(world);
            return;
        }

        World source = weatherSource(world);
        if (source == null) return;
        if (source != world) {
            // A follower: its weather is the Overworld's. Play that profile's distant thunder and hail here too.
            warnIfListed(world);
            matchStrengths(world, source);
            RainProfile followed = Config.byName(getState(source).profile);
            if (followed != null) {
                sounds.tick(world, followed.sound, true); // only where rain can fall in this dimension
                if (Config.isHail(followed)) HailDamage.tick(world, rand);
            }
            return;
        }

        WorldInfo info = world.getWorldInfo();
        WeatherState state = getState(world);

        // Vanilla's rain timer is held high every tick, so 0 means something just reset the weather.
        // Sleeping and /weather clear reset it in exactly the same way. Sleeping is the one where every player
        // was asleep at the start of the previous tick (WorldServer wakes them and resets the weather in that
        // tick). That works whether or not doDaylightCycle moves the clock.
        boolean reset = info.getRainTime() <= 0;
        boolean sleptThrough = reset && wereAsleep.contains(world);
        if (world instanceof WorldServer && ((WorldServer) world).areAllPlayersAsleep()) wereAsleep.add(world);
        else wereAsleep.remove(world);
        info.setRainTime(HOLD_TICKS);
        info.setThunderTime(HOLD_TICKS);

        RainProfile profile = Config.byName(state.profile);
        if (!Config.allowed(profile)) {
            // New world, the saved profile was removed from the config, or it's a dry profile and Perma Rain was
            // turned on: start at the bottom of the chain.
            profile = Config.activeChain()
                .get(0);
            startProfile(world, state, profile, 0, "start of chain");
        } else if (state.rain <= 0.2f && profile.rainMin > 0.2f) {
            // Saved by an older version without rolled strengths: roll the same profile again.
            startProfile(world, state, profile, 0, "re-rolled (old save)");
        } else if ((reset && !sleptThrough) || --state.ticksLeft <= 0) {
            // Profile ran out, or /weather clear: start the planned next profile. Sleeping changes nothing.
            RainProfile planned = Config.byName(state.nextProfile);
            int duration = state.nextTicks;
            if (!Config.allowed(planned) || duration <= 0) {
                // Nothing planned (older save), or the planned profile was removed from the config or can't run
                // with Perma Rain on: step now.
                planned = rollNext(profile);
                duration = 0;
            }
            String why = describeStep(profile, planned);
            profile = planned;
            startProfile(world, state, profile, duration, (reset ? "/weather clear, " : "") + why);
        } else if (!Config.allowed(Config.byName(state.nextProfile)) || state.nextTicks <= 0) {
            // Older save without a plan, or the planned profile was removed from the config: plan it now.
            planNext(state, profile);
            Network.sendProfileToDimension(world.provider.dimensionId, profile, state); // Flat TVs show what's next
        }
        state.markDirty();

        info.setRaining(stepUp(world.rainingStrength, state.rain));
        info.setThundering(stepUp(world.thunderingStrength, state.thunder));

        sounds.tick(world, profile.sound);
        if (Config.isHail(profile)) HailDamage.tick(world, rand);
    }

    /**
     * Once per load, starts a follower at the Overworld's current strengths. Vanilla starts a loaded dimension at
     * 0 or 1 and then nudges it with the Overworld's switches, so without this it would keep the same distance from
     * the Overworld until a profile reaches 0 or 1. From here on both get the same nudges and stay together.
     */
    private void matchStrengths(World follower, World overworld) {
        if (!matched.add(follower)) return;
        follower.rainingStrength = overworld.rainingStrength;
        follower.thunderingStrength = overworld.thunderingStrength;
        unsent.add(follower);
    }

    /**
     * Tells the players in a dimension its strengths, the way vanilla does. Sent after the dimension's tick, so a
     * dimension that sets its own strengths (e.g. space, where it never rains) sends those.
     */
    private static void sendStrengths(World world) {
        ServerConfigurationManager players = MinecraftServer.getServer()
            .getConfigurationManager();
        int dim = world.provider.dimensionId;
        players.sendPacketToAllPlayersInDimension(new S2BPacketChangeGameState(world.isRaining() ? 1 : 2, 0f), dim);
        players.sendPacketToAllPlayersInDimension(new S2BPacketChangeGameState(7, world.rainingStrength), dim);
        players.sendPacketToAllPlayersInDimension(new S2BPacketChangeGameState(8, world.thunderingStrength), dim);
    }

    /**
     * Starts a profile: rolls its strengths, uses the planned duration (or rolls one if 'duration' is 0), then
     * plans the profile after it.
     */
    private void startProfile(World world, WeatherState state, RainProfile profile, int duration, String why) {
        state.profile = profile.name;
        state.rain = profile.rollRain(rand);
        state.thunder = profile.rollThunder(rand);
        state.ticksLeft = duration > 0 ? duration : profile.rollDurationTicks(rand);
        planNext(state, profile);
        state.weatherwoman = rand.nextBoolean(); // a new presenter on the Flat TVs each time
        sounds.reset();
        Network.sendProfileToDimension(world.provider.dimensionId, profile, state); // rain sounds and TV screens

        if (Config.debug) {
            RainyDay.LOG.info(
                "Starting {} (rain {}, thunder {}, for {} min) in dimension {} [{}], next: {} for {} min",
                profile.name,
                String.format("%.2f", state.rain),
                String.format("%.2f", state.thunder),
                String.format("%.1f", state.ticksLeft / 1200f),
                world.provider.dimensionId,
                why,
                state.nextProfile,
                String.format("%.1f", state.nextTicks / 1200f));
        }
    }

    /** Should vanilla push this strength up (true) or down (false) this tick to approach the target? */
    private static boolean stepUp(float current, float target) {
        if (target >= 1f) return true; // pinned at max, vanilla clamps it there
        if (target <= 0f) return false; // pinned at 0
        return current < target; // in between: settles within 0.01 of the target
    }

    /** Rolls the profile that will follow 'current' and how long it will last. */
    private void planNext(WeatherState state, RainProfile current) {
        RainProfile next = rollNext(current);
        state.nextProfile = next.name;
        state.nextTicks = next.rollDurationTicks(rand);
    }

    /**
     * Which profile follows 'current':
     * - after hail: always the start of the chain, Clear or (Perma Rain on) Drizzle; hail never repeats;
     * - after thundering: the normal back / stay / forward roll, where back is Config.thunderingFrom (clear),
     * stay is thundering again and forward is Config.thunderingForward (heavy);
     * - after Config.hailFrom (storm): Config.hailChance of hail first, otherwise the normal chain roll;
     * - after Config.thunderingFrom (clear): Config.thunderingChance of thundering first, otherwise the chain roll;
     * - anything else: the normal chain roll. With Perma Rain on, the chain skips dry profiles (clear).
     */
    private RainProfile rollNext(RainProfile current) {
        List<RainProfile> chain = Config.activeChain();
        if (Config.isHail(current)) return chain.get(0);
        if (Config.isThundering(current)) {
            int step = rollStep(true);
            if (step < 0) return inChain(Config.thunderingFrom, chain);
            if (step == 0) return current;
            return inChain(Config.thunderingForward, chain);
        }
        if (Config.hail != null && current.name.equals(Config.hailFrom) && rand.nextFloat() < Config.hailChance) {
            return Config.hail;
        }
        if (Config.allowed(Config.thundering) && current.name.equals(Config.thunderingFrom)
            && rand.nextFloat() < Config.thunderingChance) {
            return Config.thundering;
        }
        int from = chain.indexOf(current);
        if (from < 0) return chain.get(0);
        int count = chain.size();
        if (count <= 1) return chain.get(0);
        int step = rollStep(from > 0); // the first profile can't go back
        return chain.get(step < 0 ? from - 1 : step == 0 ? from : (from + 1) % count); // last wraps to first
    }

    /** The named chain profile if it can run now, otherwise the first profile of the running chain. */
    private static RainProfile inChain(String name, List<RainProfile> chain) {
        RainProfile p = Config.chainByName(name);
        return Config.allowed(p) ? p : chain.get(0);
    }

    /**
     * One roll of the shared chances: -1 back, 0 stay, +1 forward. When going back isn't possible, its chance
     * is added to forward.
     */
    private int rollStep(boolean canGoBack) {
        float back = Config.chanceBack, stay = Config.chanceStay, forward = Config.chanceForward;
        if (!canGoBack) {
            forward += back;
            back = 0f;
        }
        float roll = rand.nextFloat() * (back + stay + forward);
        if (roll < back) return -1;
        if (roll < back + stay) return 0;
        return 1;
    }

    /** For the debug line: how the chain got from one profile to the next. */
    private static String describeStep(RainProfile from, RainProfile to) {
        if (Config.isHail(to)) return from.name + " developed into hail";
        if (Config.isHail(from)) return "after hail";
        if (Config.isThundering(to) && !Config.isThundering(from)) return from.name + " developed into thundering";
        if (from == to) return "stayed on " + from.name;
        if (Config.isThundering(from))
            return (to.name.equals(Config.thunderingFrom) ? "back" : "forward") + " from thundering";
        List<RainProfile> chain = Config.activeChain();
        int f = chain.indexOf(from), t = chain.indexOf(to);
        if (f < 0 || t < 0) return "after " + from.name;
        return (t == (f + 1) % chain.size() ? "forward from " : "back from ") + from.name;
    }

    /** Follower dimensions that were also put in 'dimensions' (already warned about). */
    private final Set<Integer> warnedListed = new HashSet<>();

    private void warnIfListed(World world) {
        int dim = world.provider.dimensionId;
        if (Config.dimensions.contains(dim) && warnedListed.add(dim)) {
            RainyDay.LOG.warn(
                "Dimension {} is in 'dimensions' but copies the Overworld's weather, so RainyDay can't run its own "
                    + "weather there. It follows the Overworld instead; you can remove it from 'dimensions'.",
                dim);
        }
    }

    /**
     * The world whose RainyDay weather this world shows, or null if none:
     * - itself, if RainyDay runs its weather (listed in 'dimensions' and with weather of its own);
     * - the Overworld, if this dimension copies the Overworld's weather (a "follower", like the Twilight Forest),
     * unless it's in 'followerExclude' or the Overworld isn't run by RainyDay;
     * - null for dimensions without a sky (Nether, End) and anything else.
     */
    static World weatherSource(World world) {
        if (world == null || world.provider.hasNoSky) return null;
        int dim = world.provider.dimensionId;
        if (world.getWorldInfo() instanceof DerivedWorldInfo) { // copies the Overworld's weather
            if (Config.followerExclude.contains(dim) || !Config.dimensions.contains(0)) return null;
            World overworld = DimensionManager.getWorld(0);
            return overworld == world ? null : overworld;
        }
        return Config.dimensions.contains(dim) ? world : null;
    }

    static WeatherState getState(World world) {
        WeatherState state = (WeatherState) world.perWorldStorage.loadData(WeatherState.class, WeatherState.NAME);
        if (state == null) {
            state = new WeatherState(WeatherState.NAME);
            world.perWorldStorage.setData(WeatherState.NAME, state);
        }
        return state;
    }
}
