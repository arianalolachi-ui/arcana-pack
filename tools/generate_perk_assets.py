#!/usr/bin/env python3
"""Draws the perk icons and the altar blocks of the perks mod, and writes their models.

    python tools/generate_perk_assets.py            # needs Pillow
    python tools/generate_perk_assets.py --sheet out.png   # also an enlarged overview of all icons

Icons are drawn here, letter by letter, on a 12x12 grid inside a 16x16 plate. They are our own designs: never draw
them after Noita's perk icons (docs/DESIGN.md section 1).
"""
import argparse
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "perks/src/main/resources/assets/arcana_perks"

COLOURS = {
    "w": "#fdfdf5", "s": "#a9b4c4", "d": "#5d6980", "k": "#1b1e2b",
    "r": "#d8433b", "R": "#8f2430", "o": "#f08a2c", "y": "#ffd95a",
    "g": "#5cc25a", "G": "#2d7f4c", "c": "#6fe3f0", "b": "#3f7fe0", "B": "#27458f",
    "p": "#b06cf0", "P": "#6a3aa6", "t": "#b98150", "T": "#75492f",
}

# What a perk changes shows in its plate: shots, the player, or the altars.
PLATES = {"shots": ("#23304f", "#5a78bb"), "you": ("#2c3b2c", "#6ea564"), "altars": ("#43294a", "#b077b8")}

ICONS = {
    "iron_hide": ("you", """
............
.ssssssssss.
.swwssssdds.
.swwssssdds.
.sssssssdds.
.sssssssdds.
.sdssssddds.
..sdsssdds..
..ssddddss..
...sssdss...
....ssss....
.....ss....."""),
    "unseen": ("you", """
............
.r.........r
..r..ww...r.
...rwwwwwr..
..wwrwwwrww.
.wwwbrkrbwww
.wwwbkrkbwww
..wwrwwwrww.
...rwwwwwr..
..r..ww...r.
.r.........r
............"""),
    "foe_sense": ("you", """
.....r......
.....r......
............
...ssssss...
..swwwwwws..
r.wkkwwkkw.r
r.wkkwwkkw.r
..swwkkwws..
...wwwwww...
...wkwkww...
.....r......
.....r......"""),
    "bold_strikes": ("shots", """
.y....y....y
..y...y...y.
...y.....y..
.....ww.....
....wyyw....
yy.wyrryw.yy
yy.wyrryw.yy
....wyyw....
.....ww.....
...y.....y..
..y...y...y.
.y....y....y"""),
    "barbed_aura": ("you", """
.....r......
.r...r...r..
..r.sss.r...
...sdddss...
..sdddddds..
rrsddwwddsrr
..sddwwdds..
..sdddddds..
...sdddss...
..r.sss.r...
.r...r...r..
.....r......"""),
    "bursting_foes": ("you", """
.o...o....o.
..o..y...o..
...yyyyyy...
..ywwwwwwy..
o.wkkwwkkw..
.ywkkwwkkwyo
..wwwkkwww..
..ywwwwwwy..
...wkwkww...
..oyyyyyyo..
.o...y....o.
o....o......"""),
    "restless_dead": ("you", """
............
....cccc....
...cwwwwc...
..cwkwwkwc..
..cwkwwkwc..
..cwwwwwwc..
..cwwkkwwc..
...cwwwwc...
....cwwc....
.....cwc....
......cc....
.......c...."""),
    "sown_discord": ("altars", """
............
.rr......bb.
rwrr....bbwb
rrrr....bbbb
.rr..yy..bb.
.....yy.....
rrr.yyy..bbb
rrrr..yy.bbb
rrr..yy..bbb
.r...y....b.
.r........b.
............"""),
    "common_cause": ("altars", """
............
..rr....rr..
.rrrr..rrrr.
.rwrrrrrrrr.
.rrrrrrrrrr.
..rrrrrrrr..
...rrrrrr...
....rrrr....
.gg..rr..bb.
gggg....bbbb
gggg....bbbb
.gg......bb."""),
    "lashing_grudge": ("you", """
.........pp.
........pppp
.........pwp
...ppp....pp
..pp.pp...p.
..p...pp.pp.
..pp...ppp..
...pp.......
....pp......
.....pp.....
...ppppp....
..PPPPPPP..."""),
    "return_to_sender": ("you", """
............
...cccc.....
..cc..cc....
.cc....cc...
.c......c.oo
........cooo
.......cccoo
.c......c...
ccc.........
.cc....cc...
..cc..cc....
...cccc....."""),
    "arcane_bubble": ("you", """
....cccc....
..cc....cc..
.c.ww.....c.
.cww......c.
c.w..tt....c
c....tt....c
c...tttt...c
c....tt....c
.c..t..t..c.
.c........c.
..cc....cc..
....cccc...."""),
    "warding_aura": ("you", """
.....c......
....ccc.....
.....c......
.c..www...c.
cc.w...w..cc
ccc..y..wccc
cc.w...w..cc
.c..www...c.
............
.....c......
....ccc.....
.....c......"""),
    "warding_gaze": ("you", """
............
..........c.
.......c..cc
..www...c..c
.wbbbw..c..c
wbkkbbw..c.c
wbkkbbw..c.c
.wbbbw..c..c
..www...c..c
.......c..cc
..........c.
............"""),
    "guarded_back": ("you", """
...tttt.....
...tttt.....
....tt......
..bbbbbb.p..
..bbbbbb..p.
..bbbbbb.p.p
..bbbbbb..p.
..bbbbbb.p..
...bb.bb....
...bb.bb....
...bb.bb....
..TTT.TTT..."""),
    "thick_air": ("you", """
............
.ss..ss..ss.
s..ss..ss..s
............
.....ooo....
..rryoyoo...
.....ooo....
............
.ss..ss..ss.
s..ss..ss..s
............
............"""),
    "slipstream": ("you", """
....tt......
....tt......
............
oo..bb...oo.
.oo.bb.p..oo
ooo.bbp..ooo
.oo.bb.p..oo
oo..bb...oo.
............
....bb......
....bb......
....TT......"""),
    "famished_spirit": ("you", """
....wwww....
..wwwwwwww..
..wrrwwrrw..
.wwrrwwrrww.
.wwwwwwwwww.
.wkkkkkkkkw.
.wkokkkkkkwo
.wkkkkkkkko.
.wwkkkkkkww.
.wwwwwwwwww.
.ww.www.www.
..w..w...w.."""),
    "sidestep": ("you", """
.tt......pp.
.tt......pp.
............
bbb.....ppp.
bbb.yyy.ppp.
bbb..yyyppp.
bbb.yyy.ppp.
............
.b.b....p.p.
.b.b....p.p.
.b.b....p.p.
TT.TT..PP.PP"""),
    "golden_touch": ("you", """
...wyy......
..yyyyy.....
.wyyoyyy....
.yyoooyy....
.yyyoyyy....
..yyyyy.wyy.
...yyy.yyyyy
......wyyoyy
......yyoooy
......yyyoyy
.......yyyyy
........yyy."""),
    "sly_profit": ("you", """
.....r......
....rr......
...rrr.r....
...roorr....
..rrooorr...
..rooyoor...
..rooyyor...
...royor....
............
.yyy....yyy.
yywyy..yywyy
.yyy....yyy."""),
    "lasting_gold": ("you", """
............
............
..yy....yy..
.yyyy..yyyy.
yy..yyyy..yy
yy...yy...yy
yy..yyyy..yy
.yyyy..yyyy.
..yy....yy..
............
............
............"""),
    "blood_price": ("you", """
.....r......
.....r......
....rrr.....
....rrr.....
...rrrrr....
..rwrrrrr...
..rwrrrrr...
.rrwrrrrrr..
.rrrrrrrrr..
.Rrrrrrrrr..
..RRrrrrR...
...RRRRR...."""),
    "volatile_gold": ("you", """
o....o....o.
.o...o...o..
..o.....o...
.....yy.....
....ywyy....
oo.yywyyy.oo
...yyyyyy...
....yyyy....
.....yy.....
..o.....o...
.o...o...o..
o....o....o."""),
    "gold_lure": ("you", """
.rr......rr.
.rr......rr.
.rr......rr.
.rr......rr.
.rrr....rrr.
..rrrrrrrr..
...rrrrrr...
............
.....yy.....
....ywyy....
....yyyy....
.....yy....."""),
    "keen_strikes": ("shots", """
..........ww
.........wsw
........wsw.
.y.....wsw..
..y...wsw...
.....wsw....
yy..wsw..yy.
...wsw......
.TTsw..y....
..Tt....y...
.TtT........
.T.........."""),
    "seeking_spells": ("shots", """
.......rrr..
......r...r.
.....r..r..r
.....r.rRr.r
.....r..r..r
......r...r.
..c....rrr..
...cc..w....
.....cw.....
b...........
.bcc........
...b........"""),
    "returning_spells": ("shots", """
...cccccc...
..c......cc.
.c.........c
...........c
...........c
.w.........c
.ww.......c.
.wwwbbbccc..
.wwwbbbb....
.ww.........
.w..........
............"""),
    "forceful_spells": ("shots", """
.........y..
.ddddd.y....
dsssssd...y.
dswsssd.yy..
dsssssd...yy
.ddddd..yy..
...T......y.
...t...y....
...T.....y..
...t........
...T........
............"""),
    "steady_focus": ("shots", """
.....c......
.....c......
...bbbbb....
..b.....b...
.b...w...b..
.b..wyw..bcc
cb...w...b..
.b.......b..
..b.....b...
...bbbbb....
.....c......
.....c......"""),
    "ricochet": ("shots", """
dddddddddddd
sdssdsssdssd
dddddddddddd
...c........
..c.c......w
.c...c....ww
c.....c..ww.
.......cww..
......dddddd
......sdssds
......dddddd
............"""),
    "swift_spells": ("shots", """
............
.bb..bbb....
..........c.
bbb..ccccccw
.......cwwww
..bb.cccwwww
.......cwwww
bbb..ccccccw
..........c.
.bb..bbb....
............
............"""),
    "echoing_spells": ("shots", """
............
.......pp...
......pwwp..
..PPPPpwwp..
.......pp...
............
...cc.......
..cwwc......
..cwwcbbbb..
...cc.......
............
............"""),
    "sightline": ("shots", """
..........r.
.........r.r
..........r.
........r...
.......r....
.....r......
....r.......
.c.r........
cwc.........
.cT.........
..tT........
...tT......."""),
    "fleet_feet": ("you", """
............
.w...tttt...
.ww..tttt...
ww.w.tTtt...
.ww.wtTtt...
wwwwwtTtt...
..wwwtTttt..
.wwwwtTttttt
.....TTTtttt
.....TTTTTTT
.....kk..kkk
............"""),
    "unshaken": ("you", """
............
....ssss....
...sddddd...
..swsdddddd.
..swsddddddd
.ssssddddddd
.sssssdddddd
sssssssddddd
sssssssddddk
.TTTTTTTTTT.
tttttttttttt
............"""),
    "fireproof": ("you", """
bbbbbbbbbbb.
bcccccccccb.
bc...r...cb.
bc..rr...cb.
bc..ror..cb.
bc.rooor.cb.
bc.royor.cb.
.bcroyorcb..
.bc.rrr.cb..
..bcc.ccb...
...bbcbb....
.....b......"""),
    "blastproof": ("you", """
bbbbbbbbbbb.
bcccccccccb.
bc.o.y.o.cb.
bc..oyo..cb.
bcooywyoocb.
bcyywwwyycb.
bcooywyoocb.
.bc.oyo.cb..
.bco.y.ocb..
..bcc.ccb...
...bbcbb....
.....b......"""),
    "wider_choice": ("altars", """
............
.yyy....w...
.y.y....w...
.yyy..wwwww.
........w...
........w...
............
ppp.ccc.ggg.
pwp.cwc.gwg.
ppp.ccc.ggg.
.d...d...d..
ddddddddddd."""),
    "lucky_altars": ("altars", """
...gg..gg...
..gggggggg..
.gggGggGggg.
.ggggGGgggg.
..gggGGggg..
.ggggGGgggg.
.gggGggGggg.
..gggGgggg..
...gg.G.g...
......G.....
.....GG.....
....G......."""),
    "blind_bargain": ("altars", """
..wwwwwwww..
.wsssssssdw.
.wssPPPPsdw.
.wsPPssPPdw.
.wsssssPPdw.
.wssssPPsdw.
.wsssPPssdw.
.wsssPPssdw.
.wssssssssw.
.wsssPPssdw.
.wsssPPssdw.
..wwwwwwww.."""),
    "brittle_fury": ("shots", """
............
.ccccccccccd
.cw.......dd
..ccccccccd.
.cw.....k.d.
..c...kk.d..
..cw.k...d..
...cccccd...
..TTTTTT....
.TkkTTkkT...
.TkkTTkkT...
..TT..TT...."""),
    "desperate_power": ("shots", """
.RRR...RRR..
RkkkR.RkkkR.
RkkkkRkkyyR.
RkkkkkkyykR.
RkkkkkyyykR.
RkkkkyyyykR.
.RkkkkyykR..
..RrryyrR...
...RyrrR....
....RrR.....
.....R......
............"""),
    "searing_ray": ("shots", """
............
.........y..
.......y.gg.
......yggwgg
gggggggggwwg
wwwwwwwwwwww
gggggggggwwg
......yggwgg
.......y.gg.
.........y..
............
............"""),
    "copycat_spirit": ("shots", """
...wwww.....
..wwwwww....
.wwwwwwww...
.wkwwwkww.c.
.wkkwkkwwccc
.wwwwwwww.c.
.wwkkkwww...
.wwwwwwww.c.
.wwwwwwwwccc
.wswswsww.c.
.s.s.s.s....
............"""),
    "stout_heart": ("you", """
.rr...rr....
rwrr.rrrr...
rwrrrrrrr.w.
rrrrrrrrr.w.
rrrrrrrrwwww
Rrrrrrrrr.w.
.RrrrrrR..w.
..RrrrR.....
...RrR......
....R.......
............
............"""),
    "last_thread": ("you", """
...w........
....w.......
...w........
..w.........
...ww.......
.....w......
..rr.w.rr...
.rwrrwrrrr..
.rrrrrrrrr..
..RrrrrrR...
....RrR.....
.....R......"""),
    "second_wind": ("you", """
....yyyy....
..yy....yy..
.y........y.
............
.....ww.....
.....ww..c..
..c.wwww.c..
.c.w.ww.w.c.
.c...ww...c.
..c.w..w.c..
...cw..wc...
.....cc....."""),
    "startled_blink": ("you", """
pp......p...
p.......p.p.
......p.....
..p...pwwp..
.....pwwwwp.
.p....pwwp..
...p.pwwwwp.
......wwww..
P..p...ww...
......w..w..
PP..p.w..w..
P..........."""),
    "short_fuse": ("you", """
.........y..
........o.y.
.......t.y..
......t.....
...kkkkk....
..kddkkkk...
.kddkkkkkk..
.kdkkkkkkk..
.kkkkkkkkk..
.kkkkkkkkk..
..kkkkkkk...
...kkkkk...."""),
    "deep_breath": ("you", """
.....ccc....
....c...c...
....cw..c...
....c...c...
.cc..ccc....
cw.c........
c..c...cc...
.cc...cw.c..
......c..c..
bb..bb.cc..b
.bbbb.bbbbb.
BBBBBBBBBBBB"""),
    "heavy_boots": ("you", """
.ssss.......
.sddd.......
.sddd....y..
.sddd...y...
.sddd.....yy
.sdddd..y...
.sddddddd.y.
.sdddddddd..
.ssssssssd..
.dkdkdkdkd..
............
............"""),
    "owl_eyes": ("you", """
t..........t
tt........tt
.tttttttttt.
.tyyytttyyy.
tywkkytywkky
tykkkytykkky
tykkkytykkky
.tyyytotyyy.
.ttttoootttt
..ttttotttt.
...tttttt...
............"""),
    "staff_sense": ("you", """
........cc..
.......cwwc.
.......cwwc.
......Ttcc..
.....Tt.....
....Tt......
b..Tt.....b.
b.Tt......b.
.b.......b..
..bb...bb...
....bbb.....
............"""),
    "item_sense": ("you", """
...ttttt....
..tTTTTTt...
..ttttttt...
..tTkykTt...
..tTyyyTt...
..ttttttt...
y.........y.
y.........y.
.y.......y..
..yy...yy...
....yyy.....
............"""),
    "deep_well": ("shots", """
.....bb.....
.....bb.....
....bccb....
....bccb....
...bccccb...
..bccccccb..
..bcwccccb..
..bcwccccb..
...bccccb...
....bbbb....
.ddd....ddd.
.dsd....dsd."""),
    "brisk_staves": ("shots", """
.........oo.
........oyyo
.......oyyyo
.bbb..Ttoyo.
.....Tt..o..
bbb.Tt......
...Tt..bbb..
..Tt........
.Tt..bbb....
Tt..........
t...........
............"""),
    "roomy_staves": ("shots", """
.....gg.....
.....gg.....
...gggggg...
...gggggg...
.....gg.....
.....gg.....
............
dddddddddddd
dppdccdooddd
dppdccdood.d
dddddddddddd
............"""),
    "constant_spell": ("shots", """
...yyyyyy...
..y......y..
.y...ww...y.
.y...ww...y.
y..wwppww..y
y.wwpppppw.y
y..wwppww..y
.y..wwww..y.
.y..w..w..y.
..y......y..
...yyyyyy...
............"""),
    "orderly_staves": ("shots", """
............
cc..........
cc..........
cc.......w..
cc.pp....ww.
cc.pp....www
cc.pp.oo.ww.
cc.pp.oo.w..
cc.pp.oo....
............
dddddddddddd
............"""),
    "endless_spells": ("shots", """
............
............
..ccc..ppp..
.c...cp...p.
c.....c....p
c....pc....p
c...p..c...p
.cpp....ccp.
..pp....cc..
............
............
............"""),
    "long_flight": ("you", """
.........www
.......wwwws
.....wwwwss.
....wwwwwss.
...wwwwsss..
..wwwwwws...
..wwwsss....
.wwwwws.....
.wwsss......
.wws........
Tw..........
T..........."""),
    "hasty_flight": ("you", """
.....yy.....
....yyyy....
...yyyyyy...
..yyyooyyy..
.....oo.....
..w..oo..w..
..w..oo..w..
..w......w..
s....ww....s
s....ww....s
.....ww.....
.....ss....."""),
    "stinging_wake": ("you", """
.........tt.
........tyyt
........tttt
........gggg
......p.gggg
.....pwp.TT.
......p.....
...p......p.
..pwp....pwp
...p..p...p.
.....pwp....
......p....."""),
    "battle_lift": ("you", """
.....c......
....ccc...ww
...ccccc.wsw
..cc.c.cwsw.
.....c.wsw..
.....cwsw...
.yy..wsw....
..y.wsw.....
...yyw......
..Tty.......
.Tt.yy......
.T.........."""),
    "far_grasp": ("you", """
.........ss.
........swds
........sdds
......c..ss.
.....c......
....c.......
.t.t.t......
.t.t.tt.....
.ttttttt....
.tttttt.....
..ttttT.....
...ttT......"""),
}


SPIRIT = """
................
.....cccccc.....
...ccwwwwwwcc...
..cwwwwwwwwwwc..
..cwwwwwwwwwwc..
.cwBBwwwwwwBBwc.
.cwwBBwwwwBBwwc.
.cwwBkwwwwkBwwc.
.cwwwwwwwwwwwwc.
.cwwwwBBBBwwwwc.
.cwwwBwwwwBwwwc.
.cwwwwwwwwwwwwc.
.cwwwwwwwwwwwwc.
.cwwcwwwcwwwcwc.
..cc.ccc.ccc.c..
................"""


# The Famished Spirit: the same ghost in red, and all mouth.
FAMISHED = """
................
.....oooooo.....
...oowwwwwwoo...
..owwwwwwwwwwo..
..owRRwwwwRRwo..
.owwkRwwwwRkwwo.
.owwwwwwwwwwwwo.
.owRRRRRRRRRRwo.
.owRwRwRRwRwRwo.
.owRRRRRRRRRRwo.
.owRwRwRRwRwRwo.
.owwRRRRRRRRwwo.
.owwwwwwwwwwwwo.
.owwowwwowwwowo.
..oo.ooo.ooo.o..
................"""


def spirit(rows=SPIRIT, solid="Bk"):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows.strip("\n").split("\n")):
        for x, ch in enumerate(row):
            if ch != ".":
                # Fades toward the hem; the face stays solid.
                alpha = 255 if ch in solid else 220 - 9 * y
                img.putpixel((x, y), rgba(COLOURS[ch], alpha))
    return img


def rgba(hex_colour, alpha=255):
    h = hex_colour.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def icon(group, art):
    fill, edge = (rgba(c) for c in PLATES[group])
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            corner = (x in (0, 15)) and (y in (0, 15))
            if corner:
                continue
            border = x in (0, 15) or y in (0, 15)
            c = mix(edge, rgba("#ffffff"), 0.25) if border and (y == 0 or x == 0) else edge if border else fill
            img.putpixel((x, y), c)
    rows = art.strip("\n").split("\n")
    assert len(rows) == 12 and all(len(r) == 12 for r in rows), [len(r) for r in rows]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x + 2, y + 2), rgba(COLOURS[ch]))
    return img


def noise(x, y, seed):
    h = (x * 374761393 + y * 668265263 + seed * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFF) / 255


def stone(seed, base="#4c4f66", dark="#33354a"):
    img = Image.new("RGBA", (16, 16))
    a, b = rgba(base), rgba(dark)
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), mix(a, b, noise(x, y, seed) * 0.6 + (0.4 if y in (0, 15) or x in (0, 15) else 0)))
    return img


def stamp(img, art, x0, y0):
    for y, row in enumerate(art.strip("\n").split("\n")):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x0 + x, y0 + y), rgba(COLOURS[ch]))
    return img


ALTAR_TOP = """
....yyyy....
..yy....yy..
.y...pp...y.
.y..p..p..y.
y..p.ww.p..y
y.p.wccw.p.y
y.p.wccw.p.y
y..p.ww.p..y
.y..p..p..y.
.y...pp...y.
..yy....yy..
....yyyy...."""
ALTAR_SIDE = """
yyyyyyyyyyyy
............
..p..pp..p..
.pwp.pp.pwp.
..p..pp..p..
............
yyyyyyyyyyyy"""
STONE_SIDE = """
...cccc...
.cc....c..
c.......c.
c.....ccc.
.......c..
..c.......
.ccc.....c
.c.......c
..c....cc.
...cccc..."""


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def blocks():
    tex = ASSETS / "textures/block"
    tex.mkdir(parents=True, exist_ok=True)
    stamp(stone(1), ALTAR_TOP, 2, 2).save(tex / "perk_altar_top.png")
    stamp(stone(2), ALTAR_SIDE, 2, 3).save(tex / "perk_altar_side.png")
    stone(3).save(tex / "perk_altar_bottom.png")
    stamp(stone(4, "#3d5560", "#27343f"), STONE_SIDE, 3, 3).save(tex / "reroll_stone.png")
    t = "arcana_perks:block/"
    write_json(ASSETS / "models/block/perk_altar.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "top": t + "perk_altar_top", "side": t + "perk_altar_side", "bottom": t + "perk_altar_bottom"}})
    write_json(ASSETS / "models/block/reroll_stone.json", {"parent": "minecraft:block/cube_all", "textures": {
        "all": t + "reroll_stone"}})
    for name in ("perk_altar", "reroll_stone"):
        write_json(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": t + name}}})
        write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": t + name}})


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--sheet", help="also save an enlarged overview of all icons here")
    opts = args.parse_args()
    out = ASSETS / "textures/gui/sprites/perk"
    out.mkdir(parents=True, exist_ok=True)
    images = {name: icon(*spec) for name, spec in ICONS.items()}
    for name, img in images.items():
        img.save(out / f"{name}.png")
    blocks()
    ghost = ASSETS / "textures/entity"
    ghost.mkdir(parents=True, exist_ok=True)
    spirit().save(ghost / "copycat_spirit.png")
    spirit(FAMISHED, "Rk").save(ghost / "famished_spirit.png")
    if opts.sheet:
        extra = [Image.open(p).convert("RGBA") for p in sorted((ASSETS / "textures").glob("[be]*/*.png"))]
        tiles = list(images.values()) + extra
        cols = 8
        sheet = Image.new("RGBA", (cols * 108, -(-len(tiles) // cols) * 108), (120, 130, 140, 255))
        for i, img in enumerate(tiles):
            big = img.resize((96, 96), Image.NEAREST)
            sheet.paste(big, (i % cols * 108 + 6, i // cols * 108 + 6), big)
        sheet.save(opts.sheet)
    print(f"{len(images)} perk icons and the altar blocks written to {ASSETS.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
