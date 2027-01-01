package dev.arcana.perks.engine;

import java.util.Collections;
import java.util.HashMap;
import java.util.Set;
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
 * Ours, for co-op: a perk belongs to everyone in the run, whoever took it, so an altar gives one pick for all. Of each
 * player the run only keeps what differs between them: see {@link Member}.
 */
public final class PerkRun {

    public static final int BASE_OFFER = 3;
    /** Price of the first reroll, in gold. */
    public static final long REROLL_BASE_PRICE = 100;
    /** How many perks a Blind Bargain gives. */
    public static final int BARGAIN_PERKS = 2;

    /** Stands in a player's perks for a {@link Perks#SECOND_WIND} that has been used: its icon stays, as in Noita. */
    public static final String SPENT_WIND = Perks.SECOND_WIND.id() + "_spent";

    /** These change every player once, at the moment it is taken or as soon as they can have it. */
    private static final Set<Perk> ONCE_EACH = Set.of(Perks.STOUT_HEART, Perks.BRITTLE_FURY, Perks.FULL_BELLY, Perks.DEEP_WELL,
            Perks.CONSTANT_SPELL, Perks.BRISK_STAVES, Perks.ROOMY_STAVES);

    /** One copy of a perk, and the name of the player who took it. */
    public record Pick(String perk, String by) {
    }

    /**
     * What a player has had from the perks so far.
     *
     * @param healthGained see {@link PerkRun#healthGained(UUID)}
     * @param windsSpent   how many Second Winds they used up
     * @param had          how many copies of each perk of {@link #ONCE_EACH} have changed them
     */
    public record Member(double healthGained, int windsSpent, Map<String, Integer> had) {
        static final Member NEW = new Member(0.0, 0, Map.of());

        public Member {
            had = Map.copyOf(had);
        }
    }

    private final long seed;
    private final List<Perk> offers;
    private int altarNext;
    private int rerollNext;
    private int rerolls;
    private final List<Pick> picks = new ArrayList<>();
    private final Map<UUID, Member> members = new LinkedHashMap<>();

    public PerkRun(long seed) {
        this(seed, 0, 0, 0, List.of(), Map.of());
    }

    /**
     * A saved run.
     *
     * @param altarNext  place in the offer list the next altar perk comes from, counted from the front
     * @param rerollNext place the next rerolled perk comes from, counted from the back
     * @param picks      the perks in the order they were taken, one entry per copy
     */
    public PerkRun(long seed, int altarNext, int rerollNext, int rerolls, List<Pick> picks, Map<UUID, Member> members) {
        this.seed = seed;
        this.offers = OfferList.build(seed, Perks.all());
        // A newer version of the mod may have a list of another length.
        this.altarNext = Math.floorMod(altarNext, offers.size());
        this.rerollNext = Math.floorMod(rerollNext, offers.size());
        this.rerolls = Math.max(0, rerolls);
        this.picks.addAll(picks);
        this.members.putAll(members);
    }

    /**
     * A run saved before 2026-12-30, when every player had perks of their own: now everyone has every perk that anyone had,
     * as many copies as the player with the most. What someone gets by that is owed to them ({@link #owed}).
     */
    public static PerkRun fromSeparate(long seed, int altarNext, int rerollNext, int rerolls, Map<UUID, List<String>> taken,
                                       Map<UUID, Double> healthGained) {
        List<String> all = new ArrayList<>();
        Map<UUID, Member> members = new LinkedHashMap<>();
        taken.forEach((player, ids) -> {
            List<String> own = ids.stream().map(id -> id.equals(SPENT_WIND) ? Perks.SECOND_WIND.id() : id).toList();
            List<String> more = new ArrayList<>(own);
            all.forEach(more::remove);
            all.addAll(more);
            Map<String, Integer> had = new HashMap<>();
            ONCE_EACH.stream().filter(p -> own.contains(p.id())).forEach(p -> had.put(p.id(), count(own, p)));
            members.put(player, new Member(healthGained.getOrDefault(player, 0.0), Collections.frequency(ids, SPENT_WIND), had));
        });
        return new PerkRun(seed, altarNext, rerollNext, rerolls, all.stream().map(id -> new Pick(id, "")).toList(), members);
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

    /** Every copy anyone took, in order. */
    public List<Pick> picks() {
        return List.copyOf(picks);
    }

    public Map<UUID, Member> members() {
        return Collections.unmodifiableMap(members);
    }

    // ---- Players ----

    /** Makes a player part of the run (as soon as they join the world). Returns false if they already were. */
    public boolean join(UUID player) {
        return members.putIfAbsent(player, Member.NEW) == null;
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    private Member member(UUID player) {
        return members.getOrDefault(player, Member.NEW);
    }

    private List<String> ids() {
        return picks.stream().map(Pick::perk).toList();
    }

    /**
     * The perks as this player has them, in the order they were taken, one entry per copy. The same for everyone, except
     * that Second Winds a player used up are {@link #SPENT_WIND} for them.
     */
    public List<String> perksOf(UUID player) {
        List<String> ids = new ArrayList<>(ids());
        int spent = member(player).windsSpent;
        for (int i = 0; i < ids.size() && spent > 0; i++) {
            if (ids.get(i).equals(Perks.SECOND_WIND.id())) {
                ids.set(i, SPENT_WIND);
                spent--;
            }
        }
        return List.copyOf(ids);
    }

    /** How many copies the run has. */
    public int count(Perk perk) {
        return count(ids(), perk);
    }

    // ---- What changes every player once ----

    /** Copies that still have to change this player, in the order they were taken: they were away, dead, or had no staff. */
    public List<Perk> owed(UUID player) {
        Map<String, Integer> left = new HashMap<>(member(player).had);
        List<Perk> owed = new ArrayList<>();
        for (Pick pick : picks) {
            Perk perk = Perks.get(pick.perk);
            if (perk != null && ONCE_EACH.contains(perk) && left.merge(pick.perk, -1, Integer::sum) < 0) {
                owed.add(perk);
            }
        }
        return owed;
    }

    /** What had been taken before the copy that this player is owed next: a late one works as it would have then. */
    public List<String> before(UUID player, Perk perk) {
        List<String> ids = ids();
        int skip = member(player).had.getOrDefault(perk.id(), 0);
        for (int i = 0; i < ids.size(); i++) {
            if (ids.get(i).equals(perk.id()) && skip-- == 0) {
                return ids.subList(0, i);
            }
        }
        return ids;
    }

    /** The next copy of this perk has changed the player. */
    public void settle(UUID player, Perk perk) {
        Member m = member(player);
        Map<String, Integer> had = new HashMap<>(m.had);
        had.merge(perk.id(), 1, Integer::sum);
        members.put(player, new Member(m.healthGained, m.windsSpent, had));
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

    /** Whether another perk that was taken already does all this one would. As in Noita it isn't offered then. */
    private static boolean comesWithAnother(List<String> ids, Perk perk) {
        return perk == Perks.BLASTPROOF && ids.contains(Perks.BURSTING_FOES.id())
                || perk == Perks.FIREPROOF && ids.contains(Perks.OIL_VEINS.id())
                || perk == Perks.INSULATED && ids.contains(Perks.STORM_WITHIN.id())
                || perk == Perks.BLIGHTPROOF && ids.contains(Perks.FUME_VEINS.id());
    }

    public boolean canTake(Perk perk) {
        List<String> ids = ids();
        return !comesWithAnother(ids, perk) && count(ids, perk) < perk.max();
    }

    /**
     * Someone takes a perk, for everyone. A Blind Bargain at once also gives the next perks of the altar list, passing over
     * other Blind Bargains and perks that can't be taken.
     *
     * @param by the name of whoever took it
     * @return all perks that came of it, the taken one first; empty if it can't be taken
     */
    public List<Perk> take(String by, Perk perk) {
        if (!canTake(perk)) {
            return List.of();
        }
        List<Perk> got = new ArrayList<>();
        picks.add(new Pick(perk.id(), by));
        got.add(perk);
        if (perk == Perks.BLIND_BARGAIN) {
            for (int i = 0; i < BARGAIN_PERKS; i++) {
                Perk extra = nextFromAltarList(p -> p != Perks.BLIND_BARGAIN && canTake(p));
                if (extra != null) {
                    picks.add(new Pick(extra.id(), by));
                    got.add(extra);
                }
            }
        }
        return got;
    }

    /** Takes all copies of a perk away from everyone. Returns how many there were. */
    public int remove(Perk perk) {
        int n = count(perk);
        picks.removeIf(p -> p.perk.equals(perk.id()));
        members.replaceAll((player, m) -> {
            Map<String, Integer> had = new HashMap<>(m.had);
            had.remove(perk.id());
            return new Member(perk == Perks.STOUT_HEART ? 0.0 : m.healthGained, perk == Perks.SECOND_WIND ? 0 : m.windsSpent, had);
        });
        return n;
    }

    /**
     * How much Stout Hearts have added to a player's maximum health, as a share of the health everyone starts with.
     * Kept as a number because a copy adds half of the maximum at that moment: hearts found later don't count.
     */
    public double healthGained(UUID player) {
        return member(player).healthGained;
    }

    public void gainHealth(UUID player, double share) {
        Member m = member(player);
        members.put(player, new Member(m.healthGained + share, m.windsSpent, m.had));
    }

    /** Uses up one Second Wind of this player; the others keep theirs. Returns false if they have none left. */
    public boolean useSecondWind(UUID player) {
        Member m = member(player);
        if (m.windsSpent >= count(Perks.SECOND_WIND)) {
            return false;
        }
        members.put(player, new Member(m.healthGained, m.windsSpent + 1, m.had));
        return true;
    }

    /** Takes all perks away from everyone. */
    public void clear() {
        picks.clear();
        members.replaceAll((player, m) -> Member.NEW);
    }

    // ---- Altars ----

    /** How many perks an altar shows now. */
    public int offerSize() {
        return BASE_OFFER + count(Perks.WIDER_CHOICE);
    }

    /** The chance (0..1) that the other perks of an altar vanish when one is taken. */
    public double vanishChance() {
        return Math.pow(0.5, count(Perks.LUCKY_ALTARS));
    }

    /** The perks for a new altar. Uses up that part of the list. */
    public List<Perk> altarOffer() {
        List<Perk> out = new ArrayList<>();
        for (int i = offerSize(); i > 0; i--) {
            // Once everything has been taken, Long Legs are left (as in Noita).
            Perk p = nextFromAltarList(this::canTake);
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
                if (canTake(p)) {
                    out.add(p);
                    break;
                }
            }
        }
        return out;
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
