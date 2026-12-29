package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LightRequeueBudgetTest {
	private static final String DIMENSION = "minecraft:overworld";

	@Test
	void theBoundIsSpentOncePerRequeue() {
		var budget = new LightRequeueBudget();

		assertEquals(1, budget.spend(DIMENSION, 4, 5));
		assertEquals(2, budget.spend(DIMENSION, 4, 5));
		assertEquals(3, budget.spend(DIMENSION, 4, 5));
		assertEquals(LightRequeueBudget.MAX + 1, budget.spend(DIMENSION, 4, 5),
			"the re-queue past the bound is the one that refuses the install");
	}

	@Test
	void aForgetStartsTheColumnFromZero() {
		var budget = new LightRequeueBudget();
		budget.spend(DIMENSION, 4, 5);
		budget.spend(DIMENSION, 4, 5);

		budget.forget(DIMENSION, 4, 5);

		assertEquals(1, budget.spend(DIMENSION, 4, 5), "a forgotten column inherited its count");
	}

	@Test
	void oneColumnDoesNotSpendAnothersBound() {
		var budget = new LightRequeueBudget();
		budget.spend(DIMENSION, 4, 5);
		budget.spend(DIMENSION, 4, 5);
		budget.spend(DIMENSION, 4, 5);

		assertEquals(1, budget.spend(DIMENSION, 6, 5), "another column's count was inherited");
		assertEquals(1, budget.spend("minecraft:the_nether", 4, 5), "another dimension's count was inherited");
	}

	@Test
	void aForgetAllClearsEveryColumn() {
		var budget = new LightRequeueBudget();
		budget.spend(DIMENSION, 4, 5);
		budget.spend(DIMENSION, 6, 5);

		budget.forgetAll();

		assertEquals(1, budget.spend(DIMENSION, 4, 5));
		assertEquals(1, budget.spend(DIMENSION, 6, 5));
	}
}
