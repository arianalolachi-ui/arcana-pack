package dev.arcana.bestiary.engine;

import java.util.List;

/**
 * The enemies, after the rosters of Noita's biomes in their order: twenty from the first two, fifteen from
 * those below (docs/DESIGN.md section 9). The roles and the order
 * of the numbers follow Noita; the numbers themselves are ours and are waiting for play-testing, speeds most of all.
 */
public enum EnemyType {
    /** Slow walker that lunges the last few blocks. */
    SHAMBLER("shambler", "Shambler", Herd.DEAD, new EnemyStats(6, 0.45, Resistances.BASE, 1.0, 0.0,
            26, 90, 6, 0.35, List.of(
            Attack.melee(1.6, 4, 6, 10, 5, 9),
            Attack.lunge(1.6, 5.5, 5, 12, 40, 6)))),

    /** Tiny, quick and cowardly; dangerous in a swarm. */
    SKITTERLING("skitterling", "Skitterling", Herd.VERMIN, new EnemyStats(3, 0.8, Resistances.BASE, 1.0, 0.0,
            30, 90, 0, 1.0, List.of(
            Attack.melee(1.4, 4, 9, 10, 4, 8),
            Attack.lunge(1.4, 5.5, 5, 12, 40, 5)))),

    /** Slowest of the five. Lobs bombs and shrugs off explosions, its own included. */
    SAPPER("sapper", "Sapper", Herd.RAIDERS, new EnemyStats(12, 0.35, Resistances.BASE.with(DamageType.EXPLOSION, 0.2), 1.0, 0.0,
            32, 90, 4, 0.4, List.of(
            Attack.melee(1.6, 4, 7, 10, 10, 16),
            Attack.shoot(EnemyShot.BOMB, 1, 1, 1.6, 18, 10, 17, 34)))),

    /** Fires a volley of pellets at any range it can see you. A shot to the head all but kills it. */
    SCATTERGUNNER("scattergunner", "Scattergunner", Herd.RAIDERS, new EnemyStats(8, 0.5, Resistances.BASE, 2.5, 0.0,
            40, 60, 10, 0.4, List.of(
            Attack.melee(1.8, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.PELLET, 3, 4, 0, 20, 12, 21, 34)))),

    /** The big one: lobs fireballs fast. Fire can't hurt it, water can. */
    CINDER_ADEPT("cinder_adept", "Cinder Adept", Herd.CASTERS, new EnemyStats(75, 0.45,
            Resistances.BASE.with(DamageType.FIRE, 0.0).with(DamageType.EXPLOSION, 0.4), 1.0, 25.0,
            32, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.FIREBALL, 1, 1, 1.6, 18, 6, 15, 27)))),

    /** A floating jelly that spits poison without a pause. */
    BLIGHT_BLOAT("blight_bloat", "Blight Bloat", Herd.BLOATS, new EnemyStats(8, 0.4, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.3, List.of(
            Attack.melee(1.5, 4, 9, 12, 8, 12),
            Attack.shoot(EnemyShot.SLUDGE, 1, 1, 1.5, 16, 7, 14, 24)))),

    /** Its cousin with acid: slower to spit, and the ground under you goes. */
    CAUSTIC_BLOAT("caustic_bloat", "Caustic Bloat", Herd.BLOATS, new EnemyStats(10, 0.4, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.3, List.of(
            Attack.melee(1.5, 4, 9, 12, 8, 12),
            Attack.shoot(EnemyShot.ACID, 1, 1, 1.5, 16, 9, 23, 36)))),

    /** Runs up and bites. Comes in packs. */
    GNAWER("gnawer", "Gnawer", Herd.RODENTS, new EnemyStats(5, 0.75, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.5, List.of(
            Attack.melee(1.3, 3, 8, 12, 5, 9)))),

    /** Swoops at you out of the dark. */
    DUSKWING("duskwing", "Duskwing", Herd.BATS, new EnemyStats(13, 0.7, Resistances.BASE, 1.0, 0.0,
            30, 90, 4, 0.4, List.of(
            Attack.melee(1.3, 4, 9, 12, 8, 12),
            Attack.lunge(1.3, 5.5, 5, 12, 40, 6)))),

    /** A burning insect: small flames from afar, a dash up close. Water kills it. */
    CINDERFLY("cinderfly", "Cinderfly", Herd.FLIES, new EnemyStats(5, 0.6,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 5.0,
            30, 90, 4, 0.4, List.of(
            Attack.melee(1.3, 4, 9, 12, 8, 12),
            Attack.lunge(1.3, 4.5, 5, 12, 40, 6),
            Attack.shoot(EnemyShot.EMBER, 1, 1, 1.3, 12, 6, 14, 28)))),

    /** A bloat grown huge. It has no spit left: it drifts up to you, splits when it is nearly dead, and bursts into acid. */
    BROOD_BLOAT("brood_bloat", "Brood Bloat", Herd.BLOATS, new EnemyStats(50, 0.3, Resistances.BASE, 1.0, 0.0,
            30, 90, 6, 0.1, List.of(
            Attack.melee(2.2, 6, 11, 14, 10, 15)))),

    /** A burning skull that drops fire wherever it goes. Water puts it out. */
    SCORCHSKULL("scorchskull", "Scorchskull", Herd.FLAMES, new EnemyStats(35, 0.6,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 25.0,
            30, 90, 4, 0.3, List.of(
            Attack.melee(1.4, 4, 9, 12, 8, 12),
            Attack.lunge(1.4, 5.5, 6, 13, 40, 6)))),

    /** The mother of all Duskwings, and she brings them along. */
    GLOAMWING("gloamwing", "Gloamwing", Herd.BATS, new EnemyStats(85, 0.55, Resistances.BASE, 1.0, 0.0,
            32, 90, 6, 0.2, List.of(
            Attack.melee(2.0, 5, 10, 13, 10, 15),
            Attack.lunge(2.0, 6.5, 8, 15, 40, 12),
            Attack.shoot(EnemyShot.BROOD, 1, 1, 2.0, 16, 12, 20, 83)))),

    /** A Cinderfly the size of a dog, with flares that burst. */
    KILNWASP("kilnwasp", "Kilnwasp", Herd.FLIES, new EnemyStats(25, 0.55,
            Resistances.BASE.with(DamageType.FIRE, 0.0), 1.0, 5.0,
            32, 90, 4, 0.3, List.of(
            Attack.melee(1.6, 4, 9, 12, 8, 12),
            Attack.lunge(1.6, 5.0, 6, 13, 40, 6),
            Attack.shoot(EnemyShot.FLARE, 1, 1, 1.6, 18, 8, 16, 28)))),

    /** A quick little raider with one glittering bomb at a time. Hurt it and it usually runs. */
    SQUIB("squib", "Squib", Herd.RAIDERS, new EnemyStats(25, 0.7, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 0.7, List.of(
            Attack.melee(1.4, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.GLITTERBOMB, 1, 1, 1.4, 14, 9, 16, 100)))),

    /** A skull of ice. Its splinters stiffen you, and every hit on it sends a ring of them out. */
    RIMESKULL("rimeskull", "Rimeskull", Herd.FROST, new EnemyStats(38, 0.5, Resistances.BASE, 1.0, 0.0,
            30, 90, 4, 0.2, List.of(
            Attack.melee(1.4, 4, 9, 12, 8, 12),
            Attack.lunge(1.4, 5.0, 6, 13, 40, 6),
            Attack.shoot(EnemyShot.ICE_SHARD, 1, 1, 1.4, 11, 5, 11, 16)))),

    /** One shot at a time, from as far as it can see you. A red line shows where it aims. */
    LONGSHOT("longshot", "Longshot", Herd.RAIDERS, new EnemyStats(45, 0.55, Resistances.BASE, 1.0, 0.0,
            48, 90, 6, 0.7, List.of(
            Attack.melee(1.6, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.RIFLE_ROUND, 1, 1, 1.6, 48, 20, 28, 45)))),

    /** A raider with a jetpack and a gun that never stops. Runs the moment it is hurt. */
    RATTLER("rattler", "Rattler", Herd.RAIDERS, new EnemyStats(25, 0.6, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 1.0, List.of(
            Attack.melee(1.5, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.SLUG, 1, 1, 0, 14, 2, 6, 8)))),

    /** Its comrade with the grenades: harder hits, longer waits, better nerves. */
    LOBBER("lobber", "Lobber", Herd.RAIDERS, new EnemyStats(25, 0.6, Resistances.BASE, 1.0, 0.0,
            32, 90, 4, 0.4, List.of(
            Attack.melee(1.5, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.GRENADE, 1, 1, 2.0, 15, 8, 15, 40)))),

    /** A caster of lightning. Its orbs go off so wide that they get its friends, and itself. */
    STORM_ADEPT("storm_adept", "Storm Adept", Herd.CASTERS, new EnemyStats(125, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.5), 1.0, 0.0,
            32, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.STORM_ORB, 1, 1, 3.0, 18, 12, 21, 47)))),

    /** A slow giant of rock that throws pieces of the cave. Nothing scares it, and neither fire nor bombs do much. */
    CRAGBACK("cragback", "Cragback", Herd.GIANTS, new EnemyStats(150, 0.3,
            Resistances.BASE.with(DamageType.FIRE, 0.0).with(DamageType.EXPLOSION, 0.2), 1.0, 0.0,
            36, 90, 4, 0.0, List.of(
            Attack.melee(2.2, 6, 12, 14, 10, 17),
            Attack.shoot(EnemyShot.BOULDER, 1, 1, 2.2, 28, 10, 18, 33)))),

    /** A big fast fly that dashes at you, and it never comes alone. */
    MIREFLY("mirefly", "Mirefly", Herd.FLIES, new EnemyStats(75, 0.8, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.4, List.of(
            Attack.melee(1.4, 4, 9, 12, 10, 15),
            Attack.lunge(1.4, 6.0, 5, 12, 30, 6)))),

    /** A flower that stays where it grows and sends its seeds after you. */
    THORNBELL("thornbell", "Thornbell", Herd.FLOWERS, new EnemyStats(250, 0.1, Resistances.BASE, 1.0, 0.0,
            26, 90, 4, 0.0, List.of(
            Attack.shoot(EnemyShot.SEED, 10, 10, 0, 13, 7, 16, 33)))),

    /** One of the dead, twice as big and still burning inside: fireballs from afar, a leap and heavy fists up close. */
    PYREBEARER("pyrebearer", "Pyrebearer", Herd.DEAD, new EnemyStats(250, 0.5, Resistances.BASE, 1.0, 0.0,
            26, 90, 6, 0.35, List.of(
            Attack.melee(1.8, 4, 8, 12, 15, 20),
            Attack.lunge(1.8, 5.5, 5, 12, 40, 6),
            Attack.shoot(EnemyShot.FIREBALL, 1, 1, 1.8, 16, 6, 13, 18)))),

    /** The skull and spine of a giant rat, flying. Comes in packs, like the living ones. */
    GRAVEGNAW("gravegnaw", "Gravegnaw", Herd.SPIRITS, new EnemyStats(330, 0.65, Resistances.BASE, 1.0, 0.0,
            26, 90, 4, 0.35, List.of(
            Attack.melee(1.4, 4, 9, 12, 15, 20),
            Attack.lunge(1.4, 5.5, 5, 12, 40, 6)))),

    /** The raiders' leader. Two shells at a time, and for every fifth of its health it loses a Lobber comes to help. */
    WARCALLER("warcaller", "Warcaller", Herd.RAIDERS, new EnemyStats(100, 0.55, Resistances.BASE, 1.0, 0.0,
            32, 90, 6, 0.6, List.of(
            Attack.melee(1.6, 4, 8, 10, 10, 17),
            Attack.shoot(EnemyShot.SHELL, 2, 2, 1.6, 16, 8, 14, 17)))),

    /** Unarmed. It goes to whichever raider is hurt and patches them up; hurt it and it runs. */
    MENDER("mender", "Mender", Herd.MENDERS, new EnemyStats(18, 0.65, Resistances.BASE, 1.0, 0.0,
            28, 90, 2, 1.0, List.of(
            Attack.shoot(EnemyShot.HEAL, 1, 1, 0, 14, 3, 7, 10)))),

    /** The raiders' tank: a gun that comes round slowly and then doesn't stop, and a grenade for whoever hugs it. */
    TREADHULK("treadhulk", "Treadhulk", Herd.RAIDERS, new EnemyStats(112, 0.3,
            Resistances.BASE.with(DamageType.PROJECTILE, 0.5).with(DamageType.EXPLOSION, 1.1).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            36, 90, 10, 0.0, List.of(
            Attack.shoot(EnemyShot.GRENADE, 1, 1, 0, 2.5, 8, 13, 40),
            Attack.shoot(EnemyShot.SLUG, 1, 1, 0, 20, 2, 4, 5)))),

    /** A machine with a jetpack and a flamethrower: harmless from afar, deadly up close, and hardly ever scared. */
    TORCHFRAME("torchframe", "Torchframe", Herd.MACHINES, new EnemyStats(100, 0.6, Resistances.BASE, 1.0, 0.0,
            28, 90, 6, 0.04, List.of(
            Attack.shoot(EnemyShot.FLAME, 1, 1, 0, 4.5, 2, 3, 3)))),

    /** A caster of cold. Water freezes around it, fires go out, and its ice blows up. */
    FROST_ADEPT("frost_adept", "Frost Adept", Herd.CASTERS, new EnemyStats(125, 0.45,
            Resistances.BASE.with(DamageType.PROJECTILE, 0.9).with(DamageType.EXPLOSION, 0.3).with(DamageType.FIRE, 1.5), 1.0, 0.0,
            30, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.FROST_BALL, 1, 1, 1.6, 18, 10, 18, 47)))),

    /** A young worm. It slips through rock without a trace, and bites. */
    GRITWORM("gritworm", "Gritworm", Herd.WORMS, new EnemyStats(75, 0.8, Resistances.BASE, 1.0, 0.0,
            26, 90, 0, 0.0, List.of(
            Attack.melee(1.2, 1, 3, 20, 7, 9)))),

    /** A grown one: no wall keeps it out, and where it has been is a tunnel. Better not be in its way. */
    DELVEWORM("delveworm", "Delveworm", Herd.WORMS, new EnemyStats(500, 0.9, Resistances.BASE, 1.0, 0.0,
            26, 90, 0, 0.0, List.of(
            Attack.melee(1.6, 1, 3, 20, 20, 24)))),

    /** A shaman with a lantern. Its curses start slowly, bounce, and bring rain. */
    HEXER("hexer", "Hexer", Herd.CASTERS, new EnemyStats(125, 0.35, Resistances.BASE, 1.0, 0.0,
            28, 90, 4, 0.35, List.of(
            Attack.shoot(EnemyShot.CURSE, 2, 2, 1.3, 13, 8, 30, 50)))),

    /** Throws bottles of fire, and minds neither fire nor blasts much. */
    STOKER("stoker", "Stoker", Herd.RAIDERS, new EnemyStats(50, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.4).with(DamageType.FIRE, 0.2), 1.0, 0.0,
            30, 90, 4, 0.4, List.of(
            Attack.shoot(EnemyShot.COCKTAIL, 1, 1, 0, 18, 8, 16, 40)))),

    /** Throws whatever it has brewed, without a second thought about who stands where. */
    BREWER("brewer", "Brewer", Herd.RAIDERS, new EnemyStats(75, 0.45,
            Resistances.BASE.with(DamageType.EXPLOSION, 0.2).with(DamageType.FIRE, 0.1), 1.0, 0.0,
            30, 90, 4, 0.04, List.of(
            Attack.shoot(EnemyShot.FLASK, 1, 1, 0, 16, 8, 16, 27)))),

    /** What the Deepwright makes for itself: a lantern with arms and a torch that works only up close, but fast. */
    WRIGHTLING("wrightling", "Wrightling", Herd.BLOATS, new EnemyStats(200, 0.5,
            Resistances.BASE.with(DamageType.MELEE, 0.3).with(DamageType.PROJECTILE, 0.3).with(DamageType.EXPLOSION, 0.8)
                    .with(DamageType.FIRE, 0.0), 1.0, 0.0,
            26, 90, 4, 0.0, List.of(
            Attack.shoot(EnemyShot.WELD, 1, 1, 0, 4, 4, 6, 8))));

    private static final Burrow SMALL_WORM = new Burrow(0.16, 0.28, 2.0, 7.0, 0.0, 0.4);
    private static final Burrow WORM = new Burrow(0.18, 0.34, 2.0, 8.0, 1.3, 0.85);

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

    public String displayName() {
        return displayName;
    }

    /** Whether it lives in the air and never walks. */
    public boolean flies() {
        return switch (this) {
            case BLIGHT_BLOAT, CAUSTIC_BLOAT, DUSKWING, CINDERFLY, BROOD_BLOAT, SCORCHSKULL, GLOAMWING, KILNWASP,
                 RIMESKULL, MIREFLY, GRAVEGNAW, WRIGHTLING -> true;
            default -> false;
        };
    }

    /** Whether only the Deepwright brings it into the world. It lives in no layer and carries no gold. */
    public boolean summoned() {
        return this == WRIGHTLING;
    }

    /** Whether it grows where it is and never moves. */
    public boolean rooted() {
        return this == THORNBELL;
    }

    /** How it moves through the ground, or null if it doesn't. */
    public Burrow burrow() {
        return this == GRITWORM ? SMALL_WORM : this == DELVEWORM ? WORM : null;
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
