package dev.arcana.staves.engine;

/** Smaller bolts a bolt flies apart into, in every direction, when it explodes. */
public record Shards(int count, BoltParams bolt) {
}
