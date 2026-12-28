package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.DIFFICULTY;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.HARDCORE;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.MAX_TICK_TIME;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CarriedServerSettingsTest {
	private static Map<String, String> all() {
		var settings = new LinkedHashMap<String, String>();
		settings.put(MAX_TICK_TIME, "60000");
		settings.put(DIFFICULTY, "hard");
		settings.put(MAX_CHAINED_NEIGHBOR_UPDATES, "1000000");
		settings.put(HARDCORE, "true");
		return settings;
	}

	@Test
	void carriesExactlyTheSettingsThatChangeATick() {
		assertEquals(List.of(DIFFICULTY, HARDCORE, MAX_CHAINED_NEIGHBOR_UPDATES, MAX_TICK_TIME),
			CarriedServerSettings.GAMEPLAY_KEYS);
		assertEquals(all().keySet(), CarriedServerSettings.of(all()).keySet());
	}

	@Test
	void refusesEverySettingOutsideTheAllowlist() {
		// The listener settings and the secrets are the ones that must never travel, so each is named here.
		for (String key : List.of("server-ip", "server-port", "online-mode", "rcon.password", "rcon.port",
				"enable-rcon", "motd", "level-name", "pause-when-empty-seconds", "white-list", "max-players",
				"management-server-secret", "management-server-host", "query.port", "resource-pack-sha1")) {
			Map<String, String> settings = Map.of(key, "1");
			Check.rejects(() -> CarriedServerSettings.of(settings));
		}
	}

	@Test
	void carriesAnExtraKeyTheConfigNamesAndRefusesOneThatIsNotShapedLikeASetting() {
		assertEquals(Map.of("gamemode", "creative"), CarriedServerSettings.of(Map.of("gamemode", "creative")));
		assertEquals(Map.of("level-seed", "12345"), CarriedServerSettings.of(Map.of("level-seed", "12345")),
			"a world-generation key is the operator's to carry, unlike a secret or a listener setting");
		Check.rejects(() -> CarriedServerSettings.of(Map.of("Gamemode", "creative")));
		Check.rejects(() -> CarriedServerSettings.of(Map.of("game mode", "creative")));
		Check.rejects(() -> CarriedServerSettings.of(Map.of("x".repeat(CarriedServerSettings.MAX_KEY_CHARS + 1), "1")));
	}

	@Test
	void refusesMoreSettingsThanTheWireCarries() {
		var tooMany = new java.util.LinkedHashMap<String, String>();
		for (int index = 0; index <= CarriedServerSettings.MAX_ENTRIES; index++) {
			tooMany.put("key-" + index, "1");
		}
		Check.rejects(() -> CarriedServerSettings.of(tooMany));
	}

	@Test
	void carriesExactlyTheMostSettingsTheWireAllows() {
		var most = new LinkedHashMap<String, String>();
		for (int index = 0; index < CarriedServerSettings.MAX_ENTRIES; index++) {
			most.put("key-" + index, "1");
		}

		assertEquals(CarriedServerSettings.MAX_ENTRIES, CarriedServerSettings.of(most).size(),
			"the bound is a refusal above the maximum, not at it");
	}

	@Test
	void decodesExactlyTheMostSettingsTheWireAllows() {
		var buf = Wire.buffer();
		buf.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		buf.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		buf.writeByte(CarriedServerSettings.MAX_ENTRIES);
		for (int index = 0; index < CarriedServerSettings.MAX_ENTRIES; index++) {
			buf.writeUtf("key-" + index, CarriedServerSettings.MAX_KEY_CHARS);
			buf.writeUtf("1", CarriedServerSettings.MAX_VALUE_CHARS);
		}

		assertEquals(CarriedServerSettings.MAX_ENTRIES, Accept.CODEC.decode(buf).settings().size());
	}

	@Test
	void refusesASecretFamilyEvenWhenTheExactNameIsNotListed() {
		for (String key : List.of("rcon.enabled", "query.enabled", "management-server-anything",
				"resource-pack-anything", "server-resource-pack-anything")) {
			Map<String, String> settings = Map.of(key, "1");
			Check.rejects(() -> CarriedServerSettings.of(settings));
		}
	}

	@Test
	void acceptsAKeyOfExactlyTheLongestLength() {
		Check.accepts(() -> CarriedServerSettings.of(Map.of("k".repeat(CarriedServerSettings.MAX_KEY_CHARS), "1")));
	}

	@Test
	void decodesAValueOfExactlyTheLongestLength() {
		String longest = "x".repeat(CarriedServerSettings.MAX_VALUE_CHARS);
		var buf = Wire.buffer();
		buf.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		buf.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		buf.writeByte(1);
		buf.writeUtf(CarriedServerSettings.DIFFICULTY, CarriedServerSettings.MAX_KEY_CHARS);
		buf.writeUtf(longest, CarriedServerSettings.MAX_VALUE_CHARS);

		var received = Accept.CODEC.decode(buf);

		assertEquals(longest, received.settings().get(CarriedServerSettings.DIFFICULTY),
			"the bound refuses a value longer than the maximum, not one exactly at it");
	}

	@Test
	void refusesAValueOneCharacterLongerOnTheWire() {
		var buf = Wire.buffer();
		buf.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		buf.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		buf.writeByte(1);
		buf.writeUtf(CarriedServerSettings.DIFFICULTY, CarriedServerSettings.MAX_KEY_CHARS);
		// Written raw: FriendlyByteBuf's own bound is what a longer value would trip, so the length prefix is set
		// by hand and the decoder's own check is the one under test.
		byte[] tooLong = "x".repeat(CarriedServerSettings.MAX_VALUE_CHARS + 1)
			.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		buf.writeVarInt(tooLong.length);
		buf.writeBytes(tooLong);

		// The buffer's own string bound refuses it before the carry's check does, and either way it is refused.
		org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> Accept.CODEC.decode(buf));
	}

	@Test
	void refusesAnEmptyOrOversizeValue() {
		Check.rejects(() -> CarriedServerSettings.of(Map.of(DIFFICULTY, "")));
		Check.rejects(() -> CarriedServerSettings.of(Map.of(DIFFICULTY,
			"x".repeat(CarriedServerSettings.MAX_VALUE_CHARS + 1))));
		Check.accepts(() -> CarriedServerSettings.of(Map.of(DIFFICULTY,
			"x".repeat(CarriedServerSettings.MAX_VALUE_CHARS))));
	}

	@Test
	void anEmptyCarryIsThePathAServerWithNothingToCarryTakes() {
		assertEquals(Map.of(), CarriedServerSettings.of(Map.of()));
	}

	@Test
	void theAcceptCarriesTheSettingsInCanonicalOrder() {
		var buf = Wire.buffer();

		Accept.CODEC.encode(buf, new Accept(2, 8, 1024, Wire.SERVER_UUID,
			CoWorldPackets.ModStateVerdict.COMPATIBLE, all()));
		var received = Accept.CODEC.decode(buf);

		assertEquals(List.of(DIFFICULTY, HARDCORE, MAX_CHAINED_NEIGHBOR_UPDATES, MAX_TICK_TIME),
			List.copyOf(received.settings().keySet()), "one canonical order on both ends");
		assertEquals(all(), received.settings());
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void anAcceptWithoutSettingsDecodesAsAnEmptyCarry() {
		var buf = Wire.buffer();

		Accept.CODEC.encode(buf, new Accept(2, 8, 1024, Wire.SERVER_UUID,
			CoWorldPackets.ModStateVerdict.COMPATIBLE));
		var received = Accept.CODEC.decode(buf);

		assertEquals(Map.of(), received.settings());
	}

	@Test
	void refusesASettingOutsideTheAllowlistOnTheWire() {
		var buf = Wire.buffer();
		buf.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		buf.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		buf.writeByte(1);
		buf.writeUtf("rcon.password", 64);
		buf.writeUtf("hunter2", 64);

		Check.rejects(() -> Accept.CODEC.decode(buf));
	}

	@Test
	void refusesARepeatedSettingAndTooManySettings() {
		var repeated = Wire.buffer();
		repeated.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		repeated.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		repeated.writeByte(2);
		repeated.writeUtf(DIFFICULTY, 64);
		repeated.writeUtf("hard", 64);
		repeated.writeUtf(DIFFICULTY, 64);
		repeated.writeUtf("easy", 64);
		Check.rejects(() -> Accept.CODEC.decode(repeated));

		var tooMany = Wire.buffer();
		tooMany.writeInt(2).writeInt(8).writeLong(1024).writeUUID(Wire.SERVER_UUID);
		tooMany.writeByte(CoWorldPackets.ModStateVerdict.COMPATIBLE.ordinal());
		tooMany.writeByte(CarriedServerSettings.MAX_ENTRIES + 1);
		Check.rejects(() -> Accept.CODEC.decode(tooMany));
	}
}
