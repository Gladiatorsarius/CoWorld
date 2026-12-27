package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SubServerTransportTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	@Test
	void completesTheTokenHandshakeAndCarriesFrames() throws Exception {
		ByteArrayOutputStream childIn = new ByteArrayOutputStream();
		ByteArrayOutputStream frame = new ByteArrayOutputStream();
		SubServerLink.writeFrame(frame, new byte[]{4, 5});
		ByteArrayInputStream childOut = new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(),
			frame.toByteArray()));

		SubServerTransport transport = SubServerTransport.over(childOut, childIn, TOKEN);
		transport.send(new byte[]{9});

		ByteArrayInputStream sent = new ByteArrayInputStream(childIn.toByteArray());
		assertArrayEquals(TOKEN, SubServerLink.readHello(sent).token());
		assertArrayEquals(new byte[]{9}, SubServerLink.readFrame(sent));
		assertArrayEquals(new byte[]{4, 5}, transport.receive());
		assertNull(transport.receive());
	}

	@Test
	void readsBackToBackFrames() throws Exception {
		ByteArrayOutputStream frames = new ByteArrayOutputStream();
		SubServerLink.writeFrame(frames, new byte[]{1});
		SubServerLink.writeFrame(frames, new byte[]{2, 3});

		SubServerTransport transport = SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), frames.toByteArray())),
			new ByteArrayOutputStream(), TOKEN);

		assertArrayEquals(new byte[]{1}, transport.receive());
		assertArrayEquals(new byte[]{2, 3}, transport.receive());
		assertNull(transport.receive());
	}

	@Test
	void rejectsARefusedHandshake() {
		ByteArrayOutputStream childOut = new ByteArrayOutputStream();
		try {
			SubServerLink.writeRefuse(childOut, SubServerLink.REFUSE_TOKEN);
		} catch (Exception exception) {
			throw new AssertionError(exception);
		}

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerTransport.over(new ByteArrayInputStream(childOut.toByteArray()),
				new ByteArrayOutputStream(), TOKEN));

		assertEquals(SubServerLink.REFUSE_TOKEN, failure.reason());
	}

	@Test
	void rejectsAnImpossiblePort() {
		assertThrows(IllegalArgumentException.class, () -> SubServerTransport.connect(0, TOKEN, 1));
		assertThrows(IllegalArgumentException.class, () -> SubServerTransport.connect(70_000, TOKEN, 1));
	}

	private static byte[] concat(byte[] first, byte[] second) {
		byte[] joined = new byte[first.length + second.length];
		System.arraycopy(first, 0, joined, 0, first.length);
		System.arraycopy(second, 0, joined, first.length, second.length);
		return joined;
	}
}
