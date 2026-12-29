package flopfleee.projectmagus;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Sprites only. The client picks colour, size and motion when it spawns them (see client Fx). */
public final class MagusParticles {
	public static final SimpleParticleType SPARK = register("spark");
	public static final SimpleParticleType WISP = register("wisp");
	public static final SimpleParticleType BONE = register("bone");
	public static final SimpleParticleType RUNE = register("rune");
	public static final SimpleParticleType SMOKE = register("smoke");
	public static final SimpleParticleType SHARD = register("shard");
	public static final SimpleParticleType STREAK = register("streak");

	private MagusParticles() {
	}

	private static SimpleParticleType register(String name) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, ProjectMagus.id(name), FabricParticleTypes.simple(true));
	}

	public static void init() {
	}
}
