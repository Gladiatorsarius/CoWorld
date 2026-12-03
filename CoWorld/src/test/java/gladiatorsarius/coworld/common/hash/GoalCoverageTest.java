package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.entity.ai.goal.Goal;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoalCoverageTest {
	private static AdapterManifest load(String entries) throws AdapterManifestException {
		return AdapterManifestLoader.load(new StringReader("""
			{"schema_id":"coworld-v1","schema_version":1,"entries":%s}
			""".formatted(entries)));
	}

	private static Set<String> concreteGoals() throws Exception {
		ClassLoader loader = Goal.class.getClassLoader();
		URL url = loader.getResource("net/minecraft/world/entity/ai/goal/Goal.class");
		TreeSet<String> classes = new TreeSet<>();
		if ("jar".equals(url.getProtocol())) {
			JarFile jar = ((JarURLConnection) url.openConnection()).getJarFile();
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				String name = entries.nextElement().getName();
				if (name.startsWith("net/minecraft/") && name.endsWith(".class")) {
					classes.add(name.substring(0, name.length() - 6).replace('/', '.'));
				}
			}
		} else {
			Path root = Path.of(url.toURI());
			for (int index = 0; index < 8; index++) root = root.getParent();
			Path base = root;
			try (Stream<Path> files = Files.walk(base)) {
				files.filter(path -> path.toString().endsWith(".class")).forEach(path -> {
					String name = base.relativize(path).toString();
					classes.add(name.substring(0, name.length() - 6).replace('/', '.'));
				});
			}
		}
		Set<String> goals = new TreeSet<>();
		for (String name : classes) {
			Class<?> type = Class.forName(name, false, loader);
			if (Goal.class.isAssignableFrom(type) && !Modifier.isAbstract(type.getModifiers())
				&& !type.isInterface()) {
				goals.add(type.getName());
			}
		}
		return goals;
	}

	@Test
	void shippedManifestCoversEveryConcreteGoal() throws Exception {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);
		Set<String> declared = manifest.entries().stream()
			.filter(entry -> "goal".equals(entry.kind()))
			.map(AdapterManifest.Entry::target)
			.collect(Collectors.toSet());
		Set<String> found = concreteGoals();

		assertFalse(found.isEmpty());
		assertEquals(Set.of(), found.stream().filter(name -> !declared.contains(name))
			.collect(Collectors.toSet()));
	}

	@Test
	void acceptsConcreteGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"net.minecraft.world.entity.ai.goal.BegGoal","fields":[]}]
			""");

		GoalCoverage.verify(manifest);
	}

	@Test
	void acceptsAbstractGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"net.minecraft.world.entity.ai.goal.MoveToBlockGoal","fields":[]}]
			""");

		GoalCoverage.verify(manifest);
	}

	@Test
	void rejectsNonGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"java.lang.String","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verify(manifest)).reason());
	}

	@Test
	void rejectsUnknownGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"no.such.Goal","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verify(manifest)).reason());
	}
}
