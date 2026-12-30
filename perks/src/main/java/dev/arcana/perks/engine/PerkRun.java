package dev.arcana.perks.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Everything about perks that belongs to one run (one world): what is offered next, how often perks were rerolled and
 * who took what. Pure Java; the Minecraft side saves it with the world.
 *
 * <p>The rules are Noita's, read from its scripts (docs/DESIGN.md section 9):
 * <ul>
 *   <li>altars read the {@link OfferList} from the front, rerolls from the back, so that rerolling doesn't use up what
 *       later altars will show; both start over when they reach the end;</li>
 *   <li>perks that can't be taken any more are passed over;</li>
 *   <li>an altar shows {@link #BASE_OFFER} perks, plus one per Wider Choice;</li>
 *   <li>taking one makes the others vanish, with a chance that each Lucky Altars halves;</li>
 *   <li>the reroll price doubles with every reroll of the run.</li>
 * </ul>
 * Ours, for co-op: every player keeps their own perks, and a perk is only passed over once nobody can take it.
 */
public final class PerkRun {

    public static final int BASE_OFFER = 3;
    /** Price of the first reroll, in gold. */
    public static final long REROLL_BASE_PRICE = 100;
    /** How many perks a Blind Bargain gives. */
    public static final int BARGAIN_PERKS = 2;

    /** Stands in a player's perks for a {@link Perks#SECOND_WIND} that has been used: its icon stays, as in Noita. */
    public static final String SPENT_WIND = Perks.SECOND_WIND.id() + "_spent";

    private final long seed;
    private final List<Perk> offers;
    private int altarNext;
    private int rerollNext;
    private int rerolls;
    private final Map<UUID, List<String>> taken = new LinkedHashMap<>();
    private final Map<UUID, Double> healthGained = new LinkedHashMap<>();

    public PerkRun(long seed) {
        this(seed, 0, 0, 0, Map.of(), Map.of());
    }

    /**
     * A saved run.
     *
     * @param altarNext  place in the offer list the next altar perk comes from, counted from the front
     * @param rerollNext place the next rerolled perk comes from, counted from the back
     * @param taken      perk ids per player, in the order they were taken, one entry per copy
     * @param healthGained see {@link #healthGained(UUID)}
     */
    public PerkRun(long seed, int altarNext, int rerollNext, int rerolls, Map<UUID, List<String>> taken,
                   Map<UUID, Double> healthGained) {
        this.seed = seed;
        this.offers = OfferList.build(seed, Perks.all());
        // A newer version of the mod may have a list of another length.
        this.altarNext = Math.floorMod(altarNext, offers.size());
        this.rerollNext = Math.floorMod(rerollNext, offers.size());
        this.rerolls = Math.max(0, rerolls);
        taken.forEach((player, ids) -> this.taken.put(player, new ArrayList<>(ids)));
        this.healthGained.putAll(healthGained);
    }

    public long seed() {
        return seed;
    }

    public int altarNext() {
        return altarNext;
    }

    public int rerollNext() {
        return rerollNext;
    }

    public int rerolls() {
        return rerolls;
    }

    public Map<UUID, List<String>> taken() {
        Map<UUID, List<String>> copy = new LinkedHashMap<>();
        taken.forEach((player, ids) -> copy.put(player, List.copyOf(ids)));
        return copy;
    }

    public Map<UUID, Double> healthGained() {
        return Map.copyOf(healthGained);
    }

    // ---- Players ----

    /** Makes a player part of the run (as soon as they join the world). Returns false if they already were. */
    public boolean join(UUID player) {
        return taken.putIfAbsent(player, new ArrayList<>()) == null;
    }

    public boolean isMember(UUID player) {
        return taken.containsKey(player);
    }

    /** Everyone who ever joined this run, whether they are online or not. */
    public List<UUID> members() {
        return List.copyOf(taken.keySet());
    }

    /** The player's perks in the order they were taken, one entry per copy. */
    public List<String> perksOf(UUID player) {
        return List.copyOf(taken.getOrDefault(player, List.of()));
    }

    public int count(UUID player, Perk perk) {
        return count(taken.getOrDefault(player, List.of()), perk);
    }

    /** Copies over all players together. */
    public int countAll(Perk perk) {
        return taken.values().stream().mapToInt(ids -> count(ids, perk)).sum();
    }

    /** Ids of the world-wide perks that anyone has. */
    public List<String> shared() {
        return Perks.all().stream().filter(p -> p.worldwide() && countAll(p) > 0).map(Perk::id).toList();
    }

    static int count(List<String> ids, Perk perk) {
        int n = 0;
        for (String id : ids) {
            if (id.equals(perk.id())) {
                n++;
            }
        }
        return n;
    }

    /** Whether another perk the player has already does all this one would. As in Noita it isn't offered then. */
    private static boolean comesWithAnother(List<String> ids, Perk perk) {
        return perk == Perks.BLASTPROOF && ids.contains(Perks.BURSTING_FOES.id())
                || perk == Perks.FIREPROOF && ids.contains(Perks.OIL_VEINS.id())
                || perk == Perks.BLIGHTPROOF && ids.contains(Perks.FUME_VEINS.id());
    }

    public boolean canTake(UUID player, Perk perk) {
        if (comesWithAnother(taken.getOrDefault(player, List.of()), perk)) {
            return false;
        }
        return (perk.worldwide() ? countAll(perk) : count(player, perk)) < perk.max();
    }

    /**
     * Gives a player a perk. A Blind Bargain at once also gives the next perks of the altar list, passing over other
     * Blind Bargains and perks this player can't take.
     *
     * @return all perks the player got, the taken one first; empty if they can't take it
     */
    public List<Perk> take(UUID player, Perk perk) {
        if (!canTake(player, perk)) {
            return List.of();
        }
        join(player);
        List<Perk> got = new ArrayList<>();
        taken.get(player).add(perk.id());
        got.add(perk);
        if (perk == Perks.BLIND_BARGAIN) {
            for (int i = 0; i < BARGAIN_PERKS; i++) {
                Perk extra = nextFromAltarList(p -> p != Perks.BLIND_BARGAIN && canTake(player, p));
                if (extra != null) {
                    taken.get(player).add(extra.id());
                    got.add(extra);
                }
            }
        }
        return got;
    }

    /** Takes all copies of a perk away. Returns how many there were. */
    public int remove(UUID player, Perk perk) {
        int n = count(player, perk);
        if (n > 0) {
            taken.get(player).removeIf(perk.id()::equals);
        }
        if (perk == Perks.STOUT_HEART) {
            healthGained.remove(player);
        }
        return n;
    }

    /**
     * How much Stout Hearts have added to a player's maximum health, as a share of the health everyone starts with.
     * Kept as a number because a copy adds half of the maximum at that moment: hearts found later don't count.
     */
    public double healthGained(UUID player) {
        return healthGained.getOrDefault(player, 0.0);
    }

    public void gainHealth(UUID player, double share) {
        healthGained.merge(player, share, Double::sum);
    }

    /** Uses up one Second Wind. Returns false if the player has none left. */
    public boolean useSecondWind(UUID player) {
        List<String> ids = taken.getOrDefault(player, List.of());
        int i = ids.indexOf(Perks.SECOND_WIND.id());
        if (i < 0) {
            return false;
        }
        ids.set(i, SPENT_WIND);
        return true;
    }

    /** Takes all of a player's perks away. */
    public void clear(UUID player) {
        if (taken.containsKey(player)) {
            taken.get(player).clear();
        }
        healthGained.remove(player);
    }

    // ---- Altars ----

    /** How many perks an altar shows now. */
    public int offerSize() {
        return BASE_OFFER + countAll(Perks.WIDER_CHOICE);
    }

    /** The chance (0..1) that the other perks of an altar vanish when one is taken. */
    public double vanishChance() {
        return Math.pow(0.5, countAll(Perks.LUCKY_ALTARS));
    }

    /** The perks for a new altar. Uses up that part of the list. */
    public List<Perk> altarOffer() {
        List<Perk> out = new ArrayList<>();
        for (int i = offerSize(); i > 0; i--) {
            // Once everything has been taken, Long Legs are left (as in Noita).
            Perk p = nextFromAltarList(this::anyoneCanTake);
            out.add(p == null ? Perks.LONG_LEGS : p);
        }
        return out;
    }

    /** What the next reroll costs. */
    public long rerollPrice() {
        return REROLL_BASE_PRICE << Math.min(rerolls, 40);
    }

    /** One reroll of {@code count} perks: the new perks, in the order of the places they go to. */
    public List<Perk> reroll(int count) {
        rerolls++;
        List<Perk> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            for (int tries = 0; tries < offers.size(); tries++) {
                Perk p = offers.get(offers.size() - 1 - rerollNext);
                rerollNext = (rerollNext + 1) % offers.size();
                if (anyoneCanTake(p)) {
                    out.add(p);
                    break;
                }
            }
        }
        return out;
    }

    private boolean anyoneCanTake(Perk p) {
        return taken.isEmpty() ? p.max() > 0 : taken.keySet().stream().anyMatch(player -> canTake(player, p));
    }

    private Perk nextFromAltarList(Predicate<Perk> wanted) {
        for (int tries = 0; tries < offers.size(); tries++) {
            Perk p = offers.get(altarNext);
            altarNext = (altarNext + 1) % offers.size();
            if (wanted.test(p)) {
                return p;
            }
        }
        return null;
    }

    /** The whole offer list of this run, in altar order. */
    public List<Perk> offers() {
        return offers;
    }
}
