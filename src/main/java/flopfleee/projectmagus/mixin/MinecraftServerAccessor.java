package flopfleee.projectmagus.mixin;

import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What it takes to add a dimension to a server that is already running, and to take it away again. */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
	@Accessor("levels")
	Map<ResourceKey<Level>, ServerLevel> projectmagus$levels();

	@Accessor("executor")
	Executor projectmagus$executor();

	@Accessor("storageSource")
	LevelStorageSource.LevelStorageAccess projectmagus$storage();
}
