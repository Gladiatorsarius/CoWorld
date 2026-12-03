package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.entity.ai.goal.Goal;

/** Validates the manifest's goal registry against the pinned artifact at startup. */
final class GoalCoverage {
	private GoalCoverage() {
	}

	static void verify(AdapterManifest manifest) throws AdapterManifestException {
		for (AdapterManifest.Entry entry : manifest.entries()) {
			if ("goal".equals(entry.kind())) requireGoal(entry.target());
		}
	}

	private static void requireGoal(String target) throws AdapterManifestException {
		Class<?> type;
		try {
			type = Class.forName(target, false, GoalCoverage.class.getClassLoader());
		} catch (ClassNotFoundException | LinkageError exception) {
			throw new AdapterManifestException("goal target", exception);
		}
		if (!Goal.class.isAssignableFrom(type)) {
			throw new AdapterManifestException("goal target");
		}
	}
}
