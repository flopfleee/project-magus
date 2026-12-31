package flopfleee.projectmagus.magic;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Some spells can't be done with an empty hand: they use up something you carry, or something beside you. This says what
 * each one wants. Computer mages, creative players and 2D matches never run out.
 */
public final class Props {
	/** Something in the inventory that a spell uses up. */
	public record Need(Predicate<ItemStack> is, int count, ItemStack shown) {
	}

	public static final double FIRE_REACH = 3.2;

	private static final Map<Spell, List<Need>> NEEDS = new EnumMap<>(Spell.class);

	private Props() {
	}

	/** What a spell uses up, or an empty list. Fire Eater's fire isn't an item, so it isn't here. */
	public static List<Need> of(Spell spell) {
		if (NEEDS.isEmpty()) {
			NEEDS.put(Spell.SALT_CIRCLE, List.of(new Need(s -> s.is(Items.SUGAR), 4, new ItemStack(Items.SUGAR))));
			NEEDS.put(Spell.BOTTLED_SPELL, List.of(new Need(s -> s.is(Items.GLASS_BOTTLE), 1, new ItemStack(Items.GLASS_BOTTLE))));
			NEEDS.put(Spell.TRUE_NAME, List.of(new Need(s -> s.is(Items.NAME_TAG), 1, new ItemStack(Items.NAME_TAG))));
			NEEDS.put(Spell.LAST_CANDLE, List.of(new Need(s -> s.is(ItemTags.CANDLES), 1, new ItemStack(Items.CANDLE))));
			NEEDS.put(Spell.WINGS_OF_WAX, List.of(new Need(s -> s.is(Items.FEATHER), 2, new ItemStack(Items.FEATHER)), new Need(s -> s.is(Items.HONEYCOMB), 1, new ItemStack(Items.HONEYCOMB))));
			NEEDS.put(Spell.BAD_PENNY, List.of(new Need(s -> s.is(Items.GOLD_NUGGET), 1, new ItemStack(Items.GOLD_NUGGET))));
			NEEDS.put(Spell.SPILT_INK, List.of(new Need(s -> s.is(Items.INK_SAC) || s.is(Items.GLOW_INK_SAC), 1, new ItemStack(Items.INK_SAC))));
		}
		return NEEDS.getOrDefault(spell, List.of());
	}

	public static boolean isObjectSpell(Spell spell) {
		return spell == Spell.FIRE_EATER || !of(spell).isEmpty();
	}

	/** What a spell needs, in words. */
	public static Component wanted(Spell spell) {
		return Component.translatable("needs.projectmagus." + spell.id());
	}

	/** How many more times this player could cast it with what they are carrying. */
	public static int left(Player player, Spell spell) {
		int least = Integer.MAX_VALUE;
		for (Need need : of(spell)) {
			int held = 0;
			Inventory inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack stack = inventory.getItem(i);
				held += need.is.test(stack) ? stack.getCount() : 0;
			}
			least = Math.min(least, held / need.count);
		}
		return least;
	}

	private static boolean waived(CasterState s) {
		return !(s.caster instanceof Player player) || player.hasInfiniteMaterials() || s.inArena || s.freeCasting;
	}

	static boolean ready(CasterState s, Spell spell) {
		if (spell == Spell.FIRE_EATER) {
			return !(s.caster instanceof Player) || s.inArena || s.freeCasting || s.caster.isOnFire() || fire(s.caster) != null;
		}
		return of(spell).isEmpty() || waived(s) || left((Player) s.caster, spell) > 0;
	}

	static void refuse(CasterState s, Spell spell) {
		if (s.caster instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.needs", spell.title(), wanted(spell)));
		}
	}

	/** Uses up what the spell needs. The caster has already been told it is allowed to start. */
	static void take(CasterState s, Spell spell) {
		s.prop = ItemStack.EMPTY;
		s.named = false;
		if (spell == Spell.FIRE_EATER) {
			eat(s);
			return;
		}
		boolean free = waived(s) || School.spares(s.caster);
		for (Need need : of(spell)) {
			if (!(s.caster instanceof Player player)) {
				s.prop = need.shown.copy();
				continue;
			}
			int owed = need.count;
			Inventory inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize() && owed > 0; i++) {
				ItemStack stack = inventory.getItem(i);
				if (!need.is.test(stack)) {
					continue;
				}
				if (spell == Spell.TRUE_NAME && !isNamed(s, stack) && better(s, inventory, i)) {
					continue; // further along there is one with the right name on it
				}
				s.prop = stack.copyWithCount(1);
				if (isNamed(s, stack) && spell == Spell.TRUE_NAME) {
					s.named = true; // a name written down properly can be read out as often as you like
				} else if (!free) {
					int used = Math.min(owed, stack.getCount());
					owed -= used;
					stack.shrink(used);
					continue;
				}
				owed = 0;
			}
			if (s.prop.isEmpty()) {
				s.prop = need.shown.copy();
			}
		}
	}

	private static boolean isNamed(CasterState s, ItemStack tag) {
		Component name = tag.get(DataComponents.CUSTOM_NAME);
		return name != null && s.target != null && name.getString().strip().equalsIgnoreCase(s.target.getName().getString());
	}

	private static boolean better(CasterState s, Inventory inventory, int after) {
		for (int i = after + 1; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).is(Items.NAME_TAG) && isNamed(s, inventory.getItem(i))) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ fire

	private static boolean burning(BlockState state) {
		return state.getBlock() instanceof BaseFireBlock || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT) || torch(state);
	}

	private static boolean torch(BlockState state) {
		return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH);
	}

	private static boolean soul(BlockState state) {
		return state.is(Blocks.SOUL_FIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH);
	}

	/** The nearest fire within arm's reach, or null. Loose fire first, then torches. Runs on both sides. */
	public static BlockPos fire(LivingEntity caster) {
		Level level = caster.level();
		Vec3 middle = caster.position().add(0, 0.8, 0);
		BlockPos best = null;
		double nearest = Damnation.fireReach(caster);
		int wide = (int) nearest;
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-wide, -2, -wide), BlockPos.containing(middle).offset(wide, wide > 3 ? 4 : 2, wide))) {
			BlockState state = level.getBlockState(pos);
			if (!burning(state)) {
				continue;
			}
			double distance = Math.max(0, Vec3.atCenterOf(pos).distanceTo(middle) - 0.4) + (torch(state) ? 0.5 : 0); // loose fire first
			if (distance < nearest) {
				nearest = distance;
				best = pos.immutable();
			}
		}
		return best;
	}

	private static void eat(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = (ServerLevel) caster.level();
		BlockPos pos = fire(caster);
		s.soulFire = false;
		if (pos == null) {
			// Off their own clothes, or, for those who don't need to find any, out of the air.
			caster.clearFire();
			s.fireFrom = caster.position().add(Vec3.directionFromRotation(0, caster.getYRot() + 40).scale(0.8)).add(0, 0.4, 0);
			return;
		}
		BlockState state = level.getBlockState(pos);
		s.soulFire = soul(state);
		s.fireFrom = Vec3.atCenterOf(pos);
		if (caster instanceof ServerPlayer player && (!player.mayBuild() || !level.mayInteract(player, pos))) {
			return; // somebody else's hearth: it lends you a flame and keeps burning
		}
		if (state.getBlock() instanceof CampfireBlock) {
			level.setBlock(pos, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
		} else if (state.getBlock() instanceof BaseFireBlock || caster instanceof Player) { // computer mages leave the lights up
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}
}
