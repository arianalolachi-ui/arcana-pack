package dev.arcana.bestiary.engine;

import java.util.List;

/**
 * The enemies, after the rosters of Noita's biomes in their order: twenty from the first two, fifteen from
 * those below (docs/DESIGN.md section 9). The roles and the order
 * of the numbers follow Noita; the numbers themselves are ours and are waiting for play-testing, speeds most of all.
 */
public enum EnemyType {
    /** Slow walker that lunges the last few blocks. */
    SHAMBLER("shambler", "Hurtta", Herd.DEAD, new EnemyStats(6, 0.45, Resistances.BASE, 1.0, 0.0,
            26, 90, 6, 0.35, List.of(
            Attack.melee(1.6, 4, 6, 10, 5, 9),
            Attack.lunge(1.6, 5.5, 5, 12, 40, 6)))),

    /** Tiny, quick and cowardly; dangerous in a swarm. */
    SKITTERLING("skitterling", "Hämis", Herd.VERMIN, new EnemyStats(3, 0.8, Resistances.BASE, 1.0, 0.0,
            30, 90, 0, 1.0, List.of(
            Attack.melee(1.4, 4, 9, 10, 4, 8),
            Attack.lunge(1.4, 5.5, 5, 12, 40, 5)))),

    /** Slowest of the five. Lobs bombs and shrugs off explosions, its own included. */
    SAPPER("sapper", "Tappurahiisi", Herd.RAIDERS, new EnemyStats(12, 0.35, Resistances.BASE.with(DamageType.EXPLOSION, 0.2), 1.0, 0.0,
            32, 90, 4, 0.4, List.of(
            Attack.melee(1.6, 4, 7, 10, 10, 16),
            Attack.shoot(EnemyShot.BOMB, 1, 1, 1.6, 18, 10, 17, 34)))),

    /** Fires a volley of pellets at any range it can see you. A shot to the head all but kills it. */
    SCATTERGUNNER("scattergunner", "Haulikkohiisi", Herd.RAIDERS, new EnemyStats(8, 0.5, Resistances.BASE, 2.5, 0.0,
            40, 60, 10, 0.4, List.of(
            Attack.melee(1.8, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.PELLET, 3, 4, 0, 20, 12, 21, 34)))),

    /** The big one: lobs fireballs fast. Fire can't hurt it, water can. */
    CINDER_ADEPT("cinder_adept", "Stendari", Herd.CASTERS, new EnemyStats(75, 0.45,
            Resistances.BASE.with(DamageType.FIRE, 0.0).with(DamageType.EXPLOSION, 0.4), 1.0, 25.0,
            32, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.FIREBALL, 1, 1, 1.6, 18, 6, 15, 27)))),

    /** A floating jelly that spits poison without a pause. */
    BLIGHT_BLOAT("blight_bloat", "Limanuljaska", Herd.BLOATS, new EnemyStats(8, 0.4, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.3, List.of(
            Attack.melee(1.5, 4, 9, 12, 8, 12),
            Attack.shoot(EnemyShot.SLUDGE, 1, 1, 1.5, 16, 7, 14, 24)))),

    /** Its cousin with acid: slower to spit, and the ground under you goes. */
    CAUSTIC_BLOAT("caustic_bloat", "Happonuljaska", Herd.BLOATS, new EnemyStats(10, 0.4, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.3, List.of(
            Attack.melee(1.5, 4, 9, 12, 8, 12),
            Attack.shoot(EnemyShot.ACID, 1, 1, 1.5, 16, 9, 23, 36)))),

    /** Runs up and bites. Comes in packs. */
    GNAWER("gnawer", "Rotta", Herd.RODENTS, new EnemyStats(5, 0.75, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.5, List.of(
            Attack.melee(1.3, 3, 8, 12, 5, 9)))),

    /** Swoops at you out of the dark. */
    DUSKWING("duskwing", "Lepakko", Herd.BATS, new EnemyStats(13, 0.7, Resistances.BASE, 1.0, 0.0,
            30, 90, 4, 0.4, List.of(
            Attack.melee(1.3, 4, 9, 12, 8, 12),
            Attack.lunge(1.3, 5.5, 5, 12, 40, 6)))),

    /** A burning insect: small flames from afar, a dash up close. Water kills it. */
    CINDERFLY("cinderfly", "Pikkutulikärpänen", Herd.FLIES, new EnemyStats(5, 0.6,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 5.0,
            30, 90, 4, 0.4, List.of(
            Attack.melee(1.3, 4, 9, 12, 8, 12),
            Attack.lunge(1.3, 4.5, 5, 12, 40, 6),
            Attack.shoot(EnemyShot.EMBER, 1, 1, 1.3, 12, 6, 14, 28)))),

    /** A bloat grown huge. It has no spit left: it drifts up to you, splits when it is nearly dead, and bursts into acid. */
    BROOD_BLOAT("brood_bloat", "Heikko äitinuljaska", Herd.BLOATS, new EnemyStats(50, 0.3, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.1, List.of(
            Attack.melee(2.2, 6, 11, 14, 10, 15)))),

    /** A burning skull that drops fire wherever it goes. Water puts it out. */
    SCORCHSKULL("scorchskull", "Liekkiö", Herd.FLAMES, new EnemyStats(35, 0.6,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 25.0,
            30, 90, 4, 0.3, List.of(
            Attack.melee(1.4, 4, 9, 12, 8, 12),
            Attack.lunge(1.4, 5.5, 6, 13, 40, 6)))),

    /** The mother of all Duskwings, and she brings them along. */
    GLOAMWING("gloamwing", "Suurlepakko", Herd.BATS, new EnemyStats(85, 0.55, Resistances.BASE, 1.0, 0.0,
            32, 90, 6, 0.2, List.of(
            Attack.melee(2.0, 5, 10, 13, 10, 15),
            Attack.lunge(2.0, 6.5, 8, 15, 40, 12),
            Attack.shoot(EnemyShot.BROOD, 1, 1, 2.0, 16, 12, 20, 83)))),

    /** A Cinderfly the size of a dog, with flares that burst. */
    KILNWASP("kilnwasp", "Suurtulikärpänen", Herd.FLIES, new EnemyStats(25, 0.55,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 5.0,
            32, 90, 4, 0.3, List.of(
            Attack.melee(1.6, 4, 9, 12, 8, 12),
            Attack.lunge(1.6, 5.0, 6, 13, 40, 6),
            Attack.shoot(EnemyShot.FLARE, 1, 1, 1.6, 18, 8, 16, 28)))),

    /** A quick little raider with one glittering bomb at a time. Hurt it and it usually runs. */
    SQUIB("squib", "Sähikäismenninkäinen", Herd.RAIDERS, new EnemyStats(25, 0.7, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 0.7, List.of(
            Attack.melee(1.4, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.GLITTERBOMB, 1, 1, 1.4, 14, 9, 16, 100)))),

    /** A skull of ice. Its splinters stiffen you, and every hit on it sends a ring of them out. */
    RIMESKULL("rimeskull", "Jäätiö", Herd.FROST, new EnemyStats(38, 0.5, Resistances.BASE, 1.0, 0.0,
            30, 90, 4, 0.2, List.of(
            Attack.melee(1.4, 4, 9, 12, 8, 12),
            Attack.lunge(1.4, 5.0, 6, 13, 40, 6),
            Attack.shoot(EnemyShot.ICE_SHARD, 1, 1, 1.4, 11, 5, 11, 16)))),

    /** One shot at a time, from as far as it can see you. A red line shows where it aims. */
    LONGSHOT("longshot", "Snipuhiisi", Herd.RAIDERS, new EnemyStats(45, 0.55, Resistances.BASE, 1.0, 0.0,
            48, 90, 6, 0.7, List.of(
            Attack.melee(1.6, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.RIFLE_ROUND, 1, 1, 1.6, 48, 20, 28, 45)))),

    /** A raider with a jetpack and a gun that never stops. Runs the moment it is hurt. */
    RATTLER("rattler", "Rynkkyhiisi", Herd.RAIDERS, new EnemyStats(25, 0.6, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 1.0, List.of(
            Attack.melee(1.5, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.SLUG, 1, 1, 0, 14, 2, 6, 8)))),

    /** Its comrade with the grenades: harder hits, longer waits, better nerves. */
    LOBBER("lobber", "Kranuhiisi", Herd.RAIDERS, new EnemyStats(25, 0.6, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 0.4, List.of(
            Attack.melee(1.5, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.GRENADE, 1, 1, 2.0, 15, 8, 15, 40)))),

    /** A caster of lightning. Its orbs go off so wide that they get its friends, and itself. */
    STORM_ADEPT("storm_adept", "Ukko", Herd.CASTERS, new EnemyStats(125, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.5), 1.0, 0.0,
            32, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.STORM_ORB, 1, 1, 3.0, 18, 12, 21, 47)))),

    /** A slow giant of rock that throws pieces of the cave. Nothing scares it, and neither fire nor bombs do much. */
    CRAGBACK("cragback", "Hiidenkivi", Herd.GIANTS, new EnemyStats(150, 0.3,
            Resistances.BASE.with(DamageType.FIRE, 0.0).with(DamageType.EXPLOSION, 0.2), 1.0, 0.0,
            36, 90, 4, 0.0, List.of(
            Attack.melee(2.2, 6, 12, 14, 10, 17),
            Attack.shoot(EnemyShot.BOULDER, 1, 1, 2.2, 28, 10, 18, 33)))),

    /** A big fast fly that dashes at you, and it never comes alone. */
    MIREFLY("mirefly", "Amppari", Herd.FLIES, new EnemyStats(75, 0.8, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.4, List.of(
            Attack.melee(1.4, 4, 9, 12, 10, 15),
            Attack.lunge(1.4, 6.0, 5, 12, 30, 6)))),

    /** A flower that stays where it grows and sends its seeds after you. */
    THORNBELL("thornbell", "Plasmakukka", Herd.FLOWERS, new EnemyStats(250, 0.1, Resistances.BASE, 1.0, 0.0,
            26, 90, 4, 0.0, List.of(
            Attack.shoot(EnemyShot.SEED, 10, 10, 0, 13, 7, 16, 33)))),

    /** One of the dead, twice as big and still burning inside: fireballs from afar, a leap and heavy fists up close. */
    PYREBEARER("pyrebearer", "Mätänevä ruumis", Herd.DEAD, new EnemyStats(250, 0.5, Resistances.BASE, 1.0, 0.0,
            26, 90, 6, 0.35, List.of(
            Attack.melee(1.8, 4, 8, 12, 15, 20),
            Attack.lunge(1.8, 5.5, 5, 12, 40, 6),
            Attack.shoot(EnemyShot.FIREBALL, 1, 1, 1.8, 16, 6, 13, 18)))),

    /** The skull and spine of a giant rat, flying. Comes in packs, like the living ones. */
    GRAVEGNAW("gravegnaw", "Kallorotta", Herd.SPIRITS, new EnemyStats(330, 0.65, Resistances.BASE, 1.0, 0.0,
            26, 90, 4, 0.35, List.of(
            Attack.melee(1.4, 4, 9, 12, 15, 20),
            Attack.lunge(1.4, 5.5, 5, 12, 40, 6)))),

    /** The raiders' leader. Two shells at a time, and for every fifth of its health it loses a Lobber comes to help. */
    WARCALLER("warcaller", "Toimari", Herd.RAIDERS, new EnemyStats(100, 0.55, Resistances.BASE, 1.0, 0.0,
            32, 90, 6, 0.6, List.of(
            Attack.melee(1.6, 4, 8, 10, 10, 17),
            Attack.shoot(EnemyShot.SHELL, 2, 2, 1.6, 16, 8, 14, 17)))),

    /** Unarmed. It goes to whichever raider is hurt and patches them up; hurt it and it runs. */
    MENDER("mender", "Parantajahiisi", Herd.MENDERS, new EnemyStats(18, 0.65, Resistances.BASE, 1.0, 0.0,
            28, 90, 2, 1.0, List.of(
            Attack.shoot(EnemyShot.HEAL, 1, 1, 0, 14, 3, 7, 10)))),

    /** The raiders' tank: a gun that comes round slowly and then doesn't stop, and a grenade for whoever hugs it. */
    TREADHULK("treadhulk", "KK-Tankki", Herd.RAIDERS, new EnemyStats(112, 0.3,
            Resistances.BASE.with(DamageType.PROJECTILE, 0.5).with(DamageType.EXPLOSION, 1.1).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            36, 90, 10, 0.0, List.of(
            Attack.shoot(EnemyShot.GRENADE, 1, 1, 0, 2.5, 8, 13, 40),
            Attack.shoot(EnemyShot.SLUG, 1, 1, 0, 20, 2, 4, 5)))),

    /** A machine with a jetpack and a flamethrower: harmless from afar, deadly up close, and hardly ever scared. */
    TORCHFRAME("torchframe", "Liekkari", Herd.MACHINES, new EnemyStats(100, 0.6, Resistances.BASE, 1.0, 0.0,
            28, 90, 6, 0.04, List.of(
            Attack.shoot(EnemyShot.FLAME, 1, 1, 0, 4.5, 2, 3, 3)))),

    /** A caster of cold. Water freezes around it, fires go out, and its ice blows up. */
    FROST_ADEPT("frost_adept", "Pakkasukko", Herd.CASTERS, new EnemyStats(125, 0.45,
            Resistances.BASE.with(DamageType.PROJECTILE, 0.9).with(DamageType.EXPLOSION, 0.3).with(DamageType.FIRE, 1.5), 1.0, 0.0,
            30, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.FROST_BALL, 1, 1, 1.6, 18, 10, 18, 47)))),

    /** A young worm. It slips through rock without a trace, and bites. */
    GRITWORM("gritworm", "Pikkumato", Herd.WORMS, new EnemyStats(75, 0.8, Resistances.BASE, 1.0, 0.0,
            26, 90, 0, 0.0, List.of(
            Attack.melee(1.2, 1, 3, 20, 7, 9)))),

    /** A grown one: no wall keeps it out, and where it has been is a tunnel. Better not be in its way. */
    DELVEWORM("delveworm", "Mato", Herd.WORMS, new EnemyStats(500, 0.9, Resistances.BASE, 1.0, 0.0,
            26, 90, 0, 0.0, List.of(
            Attack.melee(1.6, 1, 3, 20, 20, 24)))),

    /** A shaman with a lantern. Its curses start slowly, bounce, and bring rain. */
    HEXER("hexer", "Märkiäinen", Herd.CASTERS, new EnemyStats(125, 0.35, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.35, List.of(
            Attack.shoot(EnemyShot.CURSE, 2, 2, 1.3, 13, 8, 30, 50)))),

    /** Throws bottles of fire, and minds neither fire nor blasts much. */
    STOKER("stoker", "Tulihiisi", Herd.RAIDERS, new EnemyStats(50, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.4).with(DamageType.FIRE, 0.2), 1.0, 0.0,
            30, 90, 4, 0.4, List.of(
            Attack.shoot(EnemyShot.COCKTAIL, 1, 1, 0, 18, 8, 16, 40)))),

    /** Throws whatever it has brewed, without a second thought about who stands where. */
    BREWER("brewer", "Puistokemisti", Herd.RAIDERS, new EnemyStats(75, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.2).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            30, 90, 4, 0.04, List.of(
            Attack.shoot(EnemyShot.FLASK, 1, 1, 0, 16, 8, 16, 27)))),

    /** What the Deepwright makes for itself: a lantern with arms and a torch that works only up close, but fast. */
    WRIGHTLING("wrightling", "Kolmisilmän apuri", Herd.BLOATS, new EnemyStats(200, 0.5,
            Resistances.BASE.with(DamageType.MELEE, 0.3).with(DamageType.PROJECTILE, 0.3).with(DamageType.EXPLOSION, 0.8)
                    .with(DamageType.FIRE, 0.0), 1.0, 0.0,
            26, 90, 4, 0.0, List.of(
            Attack.shoot(EnemyShot.WELD, 1, 1, 0, 4, 4, 6, 8)))),

    /** Sent when someone damages a rest room. Floats behind a shield, throws orbs that find you, and beads up close. */
    KEEPER("keeper", "Stevari", Herd.CASTERS, new EnemyStats(600, 0.6,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.2).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            60, 90, 0, 0.0, List.of(
            Attack.shoot(EnemyShot.BEAD, 1, 1, 0, 4.5, 2, 4, 7),
            Attack.shoot(EnemyShot.GRUDGE, 1, 1, 4.5, 33, 5, 9, 13)))),

    /** Sent once enough of the others have been killed. Two shields, and no wall is in its way. */
    WROTH_KEEPER("wroth_keeper", "Skoude", Herd.CASTERS, new EnemyStats(900, 0.9,
            Resistances.BASE.with(DamageType.PROJECTILE, 0.4).with(DamageType.EXPLOSION, 0.2).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            67, 90, 0, 0.0, List.of(
            Attack.shoot(EnemyShot.WROTH_BEAD, 1, 1, 0, 8, 1, 3, 7),
            Attack.shoot(EnemyShot.WRATH, 2, 2, 1.2, 22, 5, 8, 17)))),

    /** The largest of the worms, slow to turn, and nearly impossible to kill. */
    GORGEWORM("gorgeworm", "Jättimato", Herd.WORMS, new EnemyStats(3500, 0.95, Resistances.BASE, 1.0, 0.0,
            26, 90, 0, 0.0, List.of(
            Attack.melee(2.2, 1, 3, 20, 20, 24)))),

    /** A pebble with a mind of its own, called by a spell. It flies at whoever is after its player. */
    COBBLING("cobbling", "Toveri lohkare", Herd.FRIENDS, new EnemyStats(2.5, 0.8,
            Resistances.BASE.with(DamageType.MELEE, 0.0).with(DamageType.FIRE, 0.0), 1.0, 0.0,
            44, 90, 0, 0.0, List.of(
            Attack.lunge(0, 3.3, 3, 10, 16, 4)))),

    /** A ghost, called by a spell, that brings a staff and will not let go of it. */
    STAFFWRAITH("staffwraith", "Taikasauva", Herd.FRIENDS, new EnemyStats(37.5, 0.6,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 0.0,
            33, 90, 0, 0.0, List.of(
            Attack.shoot(EnemyShot.GRUDGE, 1, 1, 0, 5.5, 3, 23, 24)))),

    /** A sheep. It runs from whoever hurt it, slowly. */
    FLEECELING("fleeceling", "Lammas", Herd.HELPLESS, helpless(2.5, 0.3)),

    /** One with the wings of a bat. */
    FLITTERFLEECE("flitterfleece", "Lentolammas", Herd.HELPLESS, helpless(7.5, 0.45)),

    /** One with the wings of a fly. */
    BUZZFLEECE("buzzfleece", "Suhiseva lammas", Herd.HELPLESS, helpless(5, 0.45)),

    /** A duck. */
    PADDLER("paddler", "Ankka", Herd.HELPLESS, helpless(2.5, 0.45));

    private static final List<Shield.Shell> ONE_SHELL = List.of(new Shield.Shell(3.6, 0.4));
    private static final List<Shield.Shell> TWO_SHELLS = List.of(new Shield.Shell(5.8, 0.9), new Shield.Shell(4.4, 0.9));
    private static final Burrow SMALL_WORM = new Burrow(0.16, 0.28, 2.0, 7.0, 0.0, 0.4);
    private static final Burrow WORM = new Burrow(0.18, 0.34, 2.0, 8.0, 1.3, 0.85);
    private static final Burrow GREAT_WORM = new Burrow(0.34, 0.42, 0.8, 5.5, 1.9, 1.4);

    private static EnemyStats helpless(double health, double speed) {
        return new EnemyStats(health, speed, Resistances.BASE, 1.0, 0.0, 26, 90, 0, 1.0, List.of());
    }

    private final String id;
    private final String displayName;
    private final Herd herd;
    private final EnemyStats stats;

    EnemyType(String id, String displayName, Herd herd, EnemyStats stats) {
        this.id = id;
        this.displayName = displayName;
        this.herd = herd;
        this.stats = stats;
    }

    /** Registry path of the entity, e.g. "cinder_adept". */
    public String id() {
        return id;
    }

    /** The name it shows in the game: that of the Noita creature it is modelled on. The lang file has the same. */
    public String displayName() {
        return displayName;
    }

    /** Whether it lives in the air and never walks. */
    public boolean flies() {
        return switch (this) {
            case BLIGHT_BLOAT, CAUSTIC_BLOAT, DUSKWING, CINDERFLY, BROOD_BLOAT, SCORCHSKULL, GLOAMWING, KILNWASP,
                 RIMESKULL, MIREFLY, GRAVEGNAW, WRIGHTLING, KEEPER, WROTH_KEEPER, COBBLING, STAFFWRAITH,
                 FLITTERFLEECE, BUZZFLEECE -> true;
            default -> false;
        };
    }

    /** Whether only the Deepwright or a spell brings it into the world. It lives in no layer and carries no gold. */
    public boolean summoned() {
        return this == WRIGHTLING || this == COBBLING || this == STAFFWRAITH || helpless();
    }

    /** Whether it can do nothing but run. */
    public boolean helpless() {
        return herd == Herd.HELPLESS;
    }

    /** Whether a spell can turn someone into it ({@code combat/Polymorph}). */
    public boolean isShape() {
        return !guards() && (!summoned() || helpless());
    }

    /** Whether it comes with a staff of its own, keeps it when kicked, and is nothing without it. */
    public boolean bringsStaff() {
        return this == STAFFWRAITH;
    }

    /** Whether it is one of those sent when a rest room is damaged ({@code api/Guardians}). It lives in no layer. */
    public boolean guards() {
        return this == KEEPER || this == WROTH_KEEPER;
    }

    /**
     * Whether it is a boss, which only decides whose health setting it goes by ({@link Toughness.Whose}). None of these is: the
     * Deepwright isn't in this list and says so itself. Guardians aren't, nor the Deepwright's helpers: Noita doesn't call them so.
     */
    public boolean boss() {
        return false;
    }

    /** The shields around it, the outer one first. */
    public List<Shield.Shell> shells() {
        return this == KEEPER ? ONE_SHELL : this == WROTH_KEEPER ? TWO_SHELLS : List.of();
    }

    /** Whether it grows where it is and never moves. */
    public boolean rooted() {
        return this == THORNBELL;
    }

    /** How it moves through the ground, or null if it doesn't. */
    public Burrow burrow() {
        return this == GRITWORM ? SMALL_WORM : this == DELVEWORM ? WORM : this == GORGEWORM ? GREAT_WORM : null;
    }

    /** Whether it looks for hurt friends rather than for someone to hurt. */
    public boolean mends() {
        return this == MENDER;
    }

    /** Whether it patches up this herd: the raiders and its own. */
    public boolean mends(Herd herd) {
        return mends() && (herd == Herd.RAIDERS || herd == this.herd);
    }

    /** Whether it has a jetpack: it gets about in the air but stands on the ground. */
    public boolean jets() {
        return switch (this) {
            case RATTLER, LOBBER, WARCALLER, MENDER, TORCHFRAME -> true;
            default -> false;
        };
    }

    /** Whether it picks up a staff that lies in its way and uses it. As in Noita, that takes hands and a trade. */
    public boolean takesStaffs() {
        return switch (this) {
            case SAPPER, SCATTERGUNNER, CINDER_ADEPT, LONGSHOT, RATTLER, LOBBER, STORM_ADEPT, PYREBEARER,
                 WARCALLER, TORCHFRAME, FROST_ADEPT, HEXER, STOKER, BREWER -> true;
            default -> false;
        };
    }

    public Herd herd() {
        return herd;
    }

    public EnemyStats stats() {
        return stats;
    }
}
