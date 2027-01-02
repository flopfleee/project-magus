package flopfleee.projectmagus.hour;

import flopfleee.projectmagus.ProjectMagus;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Ansur's realm. */
public final class Hour {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("the_long_hour"));

	private Hour() {
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}
}
