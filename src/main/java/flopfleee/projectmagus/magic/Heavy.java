package flopfleee.projectmagus.magic;

import net.minecraft.world.phys.Vec3;

/** Something thrown with enough behind it to clash with another one coming the other way. See {@link Clash}. */
public interface Heavy {
	Spell heavySpell();

	/** Which way it is going, or null once it has stopped. */
	Vec3 heading();
}
