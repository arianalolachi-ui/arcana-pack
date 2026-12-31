package dev.arcana.perks;

import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.bestiary.api.WormHooks;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.perks.command.PerkCommands;
import dev.arcana.perks.engine.PerkShots;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.perks.registry.PerkItems;
import dev.arcana.perks.state.BellyPerks;
import dev.arcana.perks.state.BombThrows;
import dev.arcana.perks.state.FarGrasp;
import dev.arcana.perks.state.GoldPerks;
import dev.arcana.perks.state.PerkEffects;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.perks.state.PerkTicker;
import dev.arcana.perks.state.WhenHurt;
import dev.arcana.perks.spirit.CopycatSpirit;
import dev.arcana.perks.state.Allies;
import dev.arcana.perks.state.FoePerks;
import dev.arcana.perks.state.Legs;
import dev.arcana.perks.state.MatterPerks;
import dev.arcana.perks.state.SkyBeam;
import dev.arcana.perks.state.Wards;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.engine.ShotRules;
import dev.arcana.staves.rules.Kick;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;

public class ArcanaPerks implements ModInitializer {
    public static final String MOD_ID = "arcana_perks";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PerkManager.init();
        PerkEffects.init();
        WhenHurt.init();
        PerkTicker.init();
        PerkBlocks.init();
        PerkEntities.init();
        PerkItems.init();
        Legs.init();
        BombThrows.init();
        BellyPerks.init();
        PerkCommands.init();
        // What the caster's perks do to a staff shot. The aim preview asks too (on the client); it can't know how the
        // Echoing Spells coin will fall, so it shows the shot once.
        CasterRules.set((caster, preview) -> {
            List<String> taken = PerkManager.taken(caster);
            boolean bloodied = MatterPerks.isBloodied(caster);
            ShotRules rules = taken.isEmpty() && !bloodied ? ShotRules.NONE
                    : PerkShots.rules(taken, !preview && caster.getRandom().nextBoolean(), new PerkShots.Moment(
                    PerkEffects.nearlyDead(caster), !preview && FoePerks.isFoeClose(caster), Wards.isFed(caster),
                    bloodied ? StainEffects.BLOODIED_CRIT_CHANCE : 0.0,
                    Drinking.of(caster).fullness()));
            return PerkManager.has(caster, Perks.ENDLESS_SPELLS) ? rules.withUnlimitedUses(true) : rules;
        });
        CasterRules.onFired((caster, shot, aim) -> {
            CopycatSpirit.repeatFor(caster, shot, aim);
            FoePerks.giveAway(caster);
            Allies.fired(caster);
        });
        Kick.setStrength(player -> Collections.frequency(PerkManager.taken(player), Perks.HEAVY_BOOTS.id()));
        Kick.setInstead(player -> {
            FoePerks.giveAway(player);
            return FarGrasp.kick(player);
        });
        Kick.EXTRAS.add(SkyBeam::kick);
        Gold.setHooks(new GoldPerks());
        WormHooks.setAppeal(FoePerks::wormAppeal);
        WormHooks.setDig(FoePerks::wormsDig);
        EnemyHooks.setMood(FoePerks::mood);
        EnemyHooks.setTame(Allies::isTame);
        Bleeding.setAmount(MatterPerks::bleeds);
        Drinking.onDrink(MatterPerks::swallowed);
        LOGGER.info("Arcana: Perks loaded");
    }
}
