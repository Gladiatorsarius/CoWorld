import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.storage.LevelDataAndDimensions.WorldDataAndGenSettings;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.WorldDataConfiguration;

/** Test fixture compiled only against the probe's hash-pinned bundled server and libraries. */
public final class VanillaWorldPreparation {
	public static void verify(Path config) throws Exception {
		var properties = new DedicatedServerSettings(config).getProperties();
		var repository = ServerPacksSource.createVanillaTrustedRepository();
		var packs = new WorldLoader.PackConfig(repository, WorldDataConfiguration.DEFAULT, false, true);
		var init = new WorldLoader.InitConfig(packs, Commands.CommandSelection.DEDICATED, properties.functionPermissions);
		var preparation = WorldLoader.load(init,
			context -> {
				var chosen = properties.createDimensions(context.datapackWorldRegistries());
				var complete = chosen.bake(context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM));
				var difficulty = new LevelSettings.DifficultySettings(properties.difficulty.get(), properties.hardcore, false);
				var header = new LevelSettings(properties.levelName, properties.gameMode.get(), difficulty, false,
					context.dataConfiguration());
				var lifecycle = complete.lifecycle().add(context.datapackWorldRegistries().allRegistriesLifecycle());
				var data = new PrimaryLevelData(header, complete.specialWorldProperty(), lifecycle);
				var generation = new WorldGenSettings(properties.worldOptions, chosen);
				return new WorldLoader.DataLoadOutput<>(new WorldDataAndGenSettings(data, generation),
					complete.dimensionsRegistryAccess());
			},
			WorldStem::new, Runnable::run, Runnable::run);
		try (WorldStem result = preparation.get(20, TimeUnit.SECONDS)) {
			var dimensions = result.registries().compositeAccess().lookupOrThrow(Registries.LEVEL_STEM).keySet();
			var expected = Set.of(Identifier.withDefaultNamespace("overworld"),
				Identifier.withDefaultNamespace("the_nether"), Identifier.withDefaultNamespace("the_end"));
			if (!dimensions.equals(expected)) {
				throw new IllegalStateException("Unexpected fixture dimensions: " + dimensions);
			}
		}
	}
}
