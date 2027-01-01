package flopfleee.projectmagus.kiln;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.Lore;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Folded up, and a bit burnt. Unfolded, it is an ordinary map with the Forge marked on it. */
public class ScorchedMapItem extends Item {
	private static final String[] WAYS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};

	public ScorchedMapItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		if (!Kiln.here(level)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.scorched_map").withStyle(ChatFormatting.GOLD));
			return InteractionResult.FAIL;
		}
		BlockPos site = KilnForge.site();
		ItemStack map = MapItem.create(server, site.getX(), site.getZ(), (byte) 3, true, true);
		MapItemSavedData.addTargetDecoration(map, site, "forge", MapDecorationTypes.RED_X);
		if (server.getChunkSource().getGenerator() instanceof KilnGenerator ground) {
			MapItemSavedData.addTargetDecoration(map, ground.mould().centre(), "mould", MapDecorationTypes.TARGET_POINT);
		}
		map.set(DataComponents.ITEM_NAME, Component.translatable("item.projectmagus.scorched_map.open"));
		player.getItemInHand(hand).consume(1, player);
		if (player.getItemInHand(hand).isEmpty()) {
			player.setItemInHand(hand, map);
		} else {
			player.getInventory().placeItemBackInInventory(map, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		player.sendSystemMessage(where(player).withColor(0xFFB060));
		MagusSounds.play(server, player.position(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1, 0.8F);
		return InteractionResult.SUCCESS;
	}

	/** How far it is, and which way, to the nearest fifty. */
	static net.minecraft.network.chat.MutableComponent where(Player player) {
		BlockPos site = KilnForge.site();
		double x = site.getX() - player.getX(), z = site.getZ() - player.getZ();
		int way = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-x, z)) / 45), 8);
		return Component.translatable("message.projectmagus.kiln.where", Math.max(50, Math.round(Math.hypot(x, z) / 50) * 50), Component.translatable("way.projectmagus." + WAYS[way]));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.scorched_map.tooltip"), ChatFormatting.GRAY);
	}
}
