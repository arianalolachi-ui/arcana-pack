# Spell icons (drop yours here)

Put one image per spell in this folder. Then run `python tools/generate_spell_icons.py`, or ask Claude to, and your
icon replaces the generated one in the staff screen.

- **File type: PNG** with a transparent background. PNG is lossless and keeps transparency; JPG blurs pixel art
  and has no transparency, so avoid it.
- **Size: 16x16 pixels** is what the screen shows. Larger square sizes (32x32, 64x64...) also work and are scaled
  down to 16x16 without smoothing, so draw on a grid that divides evenly into 16.
- **Name: the spell's id**, for example `spark_bolt.png`. Ids: arcane_orb, damage_plus, double_spell,
  extended_range, fire_bolt, fire_bolt_trigger, heavy_shot, piercing_shot, reduce_spread, spark_bolt,
  spark_bolt_trigger, speed_up, triple_spell (`/staff spells` lists them in game).
- The tile behind the icon is already coloured by the spell's type, so the icon itself needs no frame.
- **Only your own art** (or art you have the rights to): this repository is public, and Noita's art and that of
  other games must never be put here.

A spell without a file here keeps its generated icon.
