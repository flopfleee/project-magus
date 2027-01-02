package flopfleee.projectmagus.test;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What there is to film in the Long Hour. */
final class RealmScenes {
	record Scene(Vec3 stand, Vec3 from, Vec3 to, GameType mode, int length, BiConsumer<ServerPlayer, Integer> each) {
	}

	private RealmScenes() {
	}

	static void enter(ServerPlayer player) {
	}

	static Scene of(ServerPlayer player, String act) {
		throw new IllegalArgumentException(act);
	}
}
