package dev.arcana.perks.client;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.registry.PerkEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.Identifier;

public class ArcanaPerksClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.PERK, PerkPickupRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.SPIRIT,
                context -> new SpiritRenderer(context, "copycat_spirit"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.FAMISHED,
                context -> new SpiritRenderer(context, "famished_spirit"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.SMALL_SPIRIT,
                context -> new SpiritRenderer(context, "small_spirit"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.WEAVER,
                context -> new SpiritRenderer(context, "weaver"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PerkEntities.SPROUT, SproutRenderer::new);
        LegDrawing.init();
        Looks.init();
        PerkHud.init();
        PerkNews.init();
        Radar.init();
        ClientTickEvents.END_CLIENT_TICK.register(Sightline::tick);
    }

    /** The icon as a GUI sprite. */
    static Identifier sprite(Perk perk) {
        return ArcanaPerks.id("perk/" + perk.id());
    }

    /** The same icon as a plain texture, for drawing it in the world. */
    static Identifier texture(Perk perk) {
        return ArcanaPerks.id("textures/gui/sprites/perk/" + perk.id() + ".png");
    }
}
