package flopfleee.projectmagus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Server-side balance settings, saved to config/projectmagus.json. */
public class MagusConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static MagusConfig instance = new MagusConfig();

	/** Multiplies the damage of every spell. */
	public float damageMultiplier = 1.0F;
	/** Multiplies how long every spell takes to recharge. */
	public float cooldownMultiplier = 1.0F;
	/** Mana regained per second. */
	public float manaPerSecond = 7.0F;
	/** Mana a new mage starts with. */
	public float baseMana = 100.0F;
	/** Extra maximum mana for each spell learnt. */
	public float manaPerSpell = 5.0F;
	/** Whether taking a solid hit while winding up an attack breaks the cast. */
	public boolean damageInterruptsCasts = true;
	/** Whether spell scrolls can be found in structure chests. */
	public boolean scrollsInLoot = true;

	/** Whether powerful spells can break blocks and start fires. Turn off to protect a server's builds. */
	public boolean spellsBreakBlocks = true;
	/** Whether skill tree nodes do anything. Turn off for duels on an even footing. */
	public boolean skillTree = true;
	/** Multiplies how fast players earn magus levels. */
	public float experienceMultiplier = 1.0F;

	/** Whether everyone can use /magus 2d, or only operators. */
	public boolean anyoneCanFight2d = true;
	/** Whether 2D matches between players count towards the leaderboard. */
	public boolean rankedDuels = true;
	/** Whether a player's rank is shown in front of their name. */
	public boolean rankTitles = true;

	public static MagusConfig get() {
		return instance;
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("projectmagus.json");
		try {
			if (Files.exists(path)) {
				MagusConfig read = GSON.fromJson(Files.readString(path), MagusConfig.class);
				if (read != null) {
					instance = read;
				}
			}
			Files.writeString(path, GSON.toJson(instance));
		} catch (IOException | RuntimeException e) {
			ProjectMagus.LOGGER.warn("Could not read config/projectmagus.json, using defaults", e);
			instance = new MagusConfig();
		}
	}
}
