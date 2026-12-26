package gladiatorsarius.coworld.client.subserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/** Unwired proof for one bundled, inert runtime. Not an admission path or a mod sandbox. */
final class IsolatedRuntimeLoader {
    enum Profile { BUNDLED_PROBE_V1, DEDICATED_SERVER }

    private IsolatedRuntimeLoader() {}

    /** The probe root comes only from a local witness, never a server offer or the client game directory. */
    static Optional<Environment> prepare(Profile profile, Path probeRoot) throws IOException {
        if (profile != Profile.BUNDLED_PROBE_V1) {
            return Optional.empty();
        }
        int step;
        try {
            step = Integer.parseInt(Files.readString(probeRoot.resolve("config/bootstrap-probe.step")).strip());
        } catch (NumberFormatException invalid) {
            throw new IOException("Invalid bootstrap probe config", invalid);
        }

        // No server-supplied class name, bytes, classpath or resources enter the loader.
        try (var bytes = IsolatedRuntimeLoader.class.getResourceAsStream("BundledBootstrapProbe.class")) {
            if (bytes == null) {
                throw new IOException("Missing bundled bootstrap probe");
            }
            Class<?> type = new ProbeClassLoader().defineProbe(bytes.readAllBytes());
            var probe = (IntSupplier) type.getConstructor(int.class).newInstance(step);
            return Optional.of(new Environment(probe));
        } catch (ReflectiveOperationException unavailable) {
            throw new IOException("Could not open bundled bootstrap probe", unavailable);
        }
    }

    private static final class ProbeClassLoader extends ClassLoader {
        ProbeClassLoader() {
            super("coworld-bootstrap-probe", ClassLoader.getPlatformClassLoader());
        }

        Class<?> defineProbe(byte[] bytes) {
            return defineClass(BundledBootstrapProbe.class.getName(), bytes, 0, bytes.length);
        }
    }

    /** Deliberately has no startup, tick, world, or authority capabilities. */
    static final class Environment implements AutoCloseable {
        private IntSupplier probe;

        private Environment(IntSupplier probe) {
            this.probe = probe;
        }

        synchronized long processId() {
            return ((LongSupplier) requireOpen()).getAsLong();
        }

        synchronized int advanceProbeState() {
            return requireOpen().getAsInt();
        }

        private IntSupplier requireOpen() {
            if (probe == null) {
                throw new IllegalStateException("Bootstrap probe closed");
            }
            return probe;
        }

        @Override
        public synchronized void close() {
            // The probe has no threads, hooks or open files. Drop our only reference into its class space.
            probe = null;
        }
    }
}
