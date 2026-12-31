package flopfleee.projectmagus.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Puts the ground back the way it was once a god has finished with it, from the bottom up, lifting out anyone standing in the hole. */
public final class Mending {
	private static final int EACH_TICK = 160;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** What was there, and what was left there. */
	public record Scar(BlockState before, BlockState after) {
	}

	private record Job(ServerLevel level, Deque<Map.Entry<BlockPos, Scar>> left) {
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private Mending() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> JOBS.removeIf(job -> !work(job, EACH_TICK)));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (ServerLevel level : server.getAllLevels()) {
				List<NoctharothEntity> gods = new ArrayList<>();
				level.getAllEntities().forEach(entity -> {
					if (entity instanceof NoctharothEntity god) {
						gods.add(god);
					}
				});
				gods.forEach(NoctharothEntity::discard);
			}
			JOBS.forEach(job -> work(job, Integer.MAX_VALUE));
			JOBS.clear();
		});
	}

	static void begin(ServerLevel level, Map<BlockPos, Scar> scars) {
		if (scars.isEmpty()) {
			return;
		}
		List<Map.Entry<BlockPos, Scar>> all = new ArrayList<>(new LinkedHashMap<>(scars).entrySet());
		all.sort(Comparator.comparingInt(entry -> entry.getKey().getY()));
		JOBS.add(new Job(level, new ArrayDeque<>(all)));
	}

	private static boolean work(Job job, int most) {
		for (int i = 0; i < most && !job.left.isEmpty(); i++) {
			Map.Entry<BlockPos, Scar> entry = job.left.poll();
			BlockPos pos = entry.getKey();
			Scar scar = entry.getValue();
			BlockState now = job.level.getBlockState(pos);
			// Anything somebody has built there since is theirs.
			if (now != scar.after && !now.isAir() && now.getFluidState().isEmpty()) {
				continue;
			}
			job.level.setBlock(pos, scar.before, QUIET);
			if (!scar.before.getCollisionShape(job.level, pos).isEmpty()) {
				for (LivingEntity stuck : job.level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).deflate(0.05))) {
					if (!(stuck instanceof NoctharothEntity)) {
						stuck.teleportTo(stuck.getX(), pos.getY() + 1, stuck.getZ());
					}
				}
			}
		}
		return !job.left.isEmpty();
	}
}
