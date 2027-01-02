package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.WhaleEntity;
import flopfleee.projectmagus.entity.WhalePart;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** Something very large, a long way up, that doesn't mind anybody until they give it a reason to. */
public class WhaleTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static WhaleEntity whale(GameTestHelper helper) {
		WhaleEntity whale = MagusEntities.SHADOW_WHALE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(10, 26, 10));
		whale.snapTo(at.x, at.y, at.z, 0, 0);
		whale.setCustomName(Component.literal("Test"));
		ground(helper);
		helper.getLevel().addFreshEntity(whale);
		return whale;
	}

	/** They take up a good deal more room than most things that get tested. */
	private static void ground(GameTestHelper helper) {
		var at = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new net.minecraft.core.BlockPos(10, 1, 10)));
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				helper.getLevel().setChunkForced(at.x() + x, at.z() + z, true);
			}
		}
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void itIsAllInOnePiece(GameTestHelper helper) {
		MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		WhaleEntity whale = whale(helper);
		helper.onEachTick(() -> {
			if (whale.tickCount < 4) {
				return;
			}
			check(helper, whale.parts().size() == WhaleEntity.BEHIND.length, "it should have the rest of it, has " + whale.parts().size());
			Vec3 ahead = whale.position();
			float far = 0;
			for (WhalePart part : whale.parts()) {
				float gap = WhaleEntity.BEHIND[part.place()] - far;
				double apart = part.position().distanceTo(ahead);
				check(helper, apart < gap + 0.6 && apart > gap * 0.7, "part " + part.place() + " is " + apart + " from the one in front, not " + gap);
				far = WhaleEntity.BEHIND[part.place()];
				ahead = part.position();
			}
			check(helper, whale.stage() == WhaleEntity.DRIFTING, "nobody has touched it");
			if (whale.tickCount > 80) {
				whale.discard();
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 900)
	public void itFightsBackAndComesApart(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		WhaleEntity whale = whale(helper);
		boolean[] seen = new boolean[6];
		float[] worst = {0};
		double[] low = {100};
		int[] dead = {0};
		helper.onEachTick(() -> {
			if (whale.tickCount == 10) {
				WhalePart part = whale.parts().get(2);
				float before = whale.getHealth();
				check(helper, SpellEngine.strike(player, part, player, "strike", 10, Vec3.ZERO) && whale.getHealth() < before, "hitting any of it should hurt all of it");
				check(helper, whale.stage() == WhaleEntity.CIRCLING, "and it should mind");
			}
			if (whale.tickCount < 12) {
				return;
			}
			seen[whale.stage()] = true;
			if (whale.stage() == WhaleEntity.DIVING) {
				low[0] = Math.min(low[0], whale.getY() - player.getY());
			}
			if (player.getHealth() < player.getMaxHealth()) {
				worst[0] = Math.max(worst[0], player.getMaxHealth() - player.getHealth());
				player.setHealth(player.getMaxHealth());
			}
			if (dead[0] == 0 && seen[WhaleEntity.DIVING] && seen[WhaleEntity.CALLING] && worst[0] > 5 && low[0] < 3) {
				check(helper, worst[0] <= 19, "one blow took " + worst[0]);
				dead[0] = 1;
				whale.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 10000);
				check(helper, whale.isDeadOrDying(), "that should have done it");
			}
			if (dead[0] > 0 && ++dead[0] > WhaleEntity.SINK + 10) {
				check(helper, whale.isRemoved() && helper.getLevel().getEntitiesOfClass(WhalePart.class, player.getBoundingBox().inflate(120)).stream().noneMatch(part -> part.whale() == whale), "none of it should be left");
				var near = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(6));
				int lumps = player.getInventory().countItem(MagusItems.STAR_AMBERGRIS) + near.stream().filter(i -> i.getItem().is(MagusItems.STAR_AMBERGRIS)).mapToInt(i -> i.getItem().getCount()).sum();
				check(helper, lumps >= 3, "there should be something to show for it");
				helper.succeed();
			}
		});
	}
}
