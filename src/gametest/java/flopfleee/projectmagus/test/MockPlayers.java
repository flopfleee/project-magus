package flopfleee.projectmagus.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The game's own stand-in players are always creative, so nothing can hurt them. These are in survival. */
final class MockPlayers {
	private MockPlayers() {
	}

	/** @param at where to stand, relative to the test, facing east */
	static ServerPlayer survival(GameTestHelper helper, Vec3 at) {
		var server = helper.getLevel().getServer();
		server.setDifficulty(Difficulty.NORMAL, true);
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mock-" + helper.getLevel().getRandom().nextInt(100000)), false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public GameType gameMode() {
				return GameType.SURVIVAL;
			}
		};
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		Vec3 spot = helper.absoluteVec(at);
		player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, Set.of(), -90, 0, false);
		return player;
	}
}
