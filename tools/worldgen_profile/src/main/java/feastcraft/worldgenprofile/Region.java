package feastcraft.worldgenprofile;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** A square of chunks to generate. */
record Region(String name, ResourceKey<Level> dimension, ChunkPos center, int radius) {
}
