package gladiatorsarius.coworld.client.subserver;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static gladiatorsarius.coworld.client.subserver.IsolatedRuntimeLoader.Profile.BUNDLED_PROBE_V1;
import static gladiatorsarius.coworld.client.subserver.IsolatedRuntimeLoader.Profile.DEDICATED_SERVER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class IsolatedRuntimeLoaderTest {
    @TempDir Path temp;

    @Test
    void bothEnvironmentsRunInTheHostProcess() throws IOException {
        try (var first = prepare("first", 2); var second = prepare("second", 7)) {
            long hostPid = ProcessHandle.current().pid();

            assertEquals(hostPid, first.processId());
            assertEquals(hostPid, second.processId());
        }
    }

    @Test
    void bothEnvironmentsKeepTheirOwnStaticStateAndConfig() throws IOException {
        try (var first = prepare("first", 2); var second = prepare("second", 7)) {
            int firstSample = first.advanceProbeState();
            int secondSample = second.advanceProbeState();
            int firstNext = first.advanceProbeState();

            assertEquals(2, firstSample);
            assertEquals(7, secondSample);
            assertEquals(4, firstNext);
        }
    }

    @Test
    void leavesTheHostThreadContextLoaderUnchangedAfterTheProbeCloses() throws IOException {
        ClassLoader before = Thread.currentThread().getContextClassLoader();

        try (var probe = prepare("first", 2)) {
            probe.advanceProbeState();
        }

        assertSame(before, Thread.currentThread().getContextClassLoader());
    }

    @Test
    void declinesAnUnprovenDedicatedRuntimeWithoutUsingItsRoot() throws IOException {
        var unusableRoot = (Path) Proxy.newProxyInstance(Path.class.getClassLoader(), new Class<?>[] {Path.class},
                (proxy, method, args) -> { throw new AssertionError("Unexpected path access: " + method.getName()); });

        assertTrue(IsolatedRuntimeLoader.prepare(DEDICATED_SERVER, unusableRoot).isEmpty());
    }

    @Test
    void doesNotPrepareABundledProbeWithMissingConfig() {
        assertThrows(IOException.class, () -> IsolatedRuntimeLoader.prepare(BUNDLED_PROBE_V1, temp));
    }

    @Test
    void doesNotPrepareABundledProbeWithMalformedConfig() throws IOException {
        Path root = config("probe", 2);
        Files.writeString(root.resolve("config/bootstrap-probe.step"), "not an integer");

        assertThrows(IOException.class, () -> IsolatedRuntimeLoader.prepare(BUNDLED_PROBE_V1, root));
    }

    @Test
    void closedEnvironmentCannotAdvanceState() throws IOException {
        var probe = prepare("probe", 2);
        probe.close();
        probe.close();

        assertThrows(IllegalStateException.class, probe::advanceProbeState);
    }

    @Test
    void closedEnvironmentCannotReadProcessId() throws IOException {
        var probe = prepare("probe", 2);
        probe.close();

        assertThrows(IllegalStateException.class, probe::processId);
    }

    @Test
    void openingAgainAfterCloseDoesNotReuseStaticState() throws IOException {
        Path root = config("probe", 2);
        try (var first = IsolatedRuntimeLoader.prepare(BUNDLED_PROBE_V1, root).orElseThrow()) {
            first.advanceProbeState();
        }

        try (var second = IsolatedRuntimeLoader.prepare(BUNDLED_PROBE_V1, root).orElseThrow()) {
            assertEquals(2, second.advanceProbeState());
        }
    }

    private IsolatedRuntimeLoader.Environment prepare(String name, int step) throws IOException {
        return IsolatedRuntimeLoader.prepare(BUNDLED_PROBE_V1, config(name, step)).orElseThrow();
    }

    private Path config(String name, int step) throws IOException {
        Path root = temp.resolve(name);
        Files.createDirectories(root.resolve("config"));
        Files.writeString(root.resolve("config/bootstrap-probe.step"), Integer.toString(step));
        return root;
    }
}
