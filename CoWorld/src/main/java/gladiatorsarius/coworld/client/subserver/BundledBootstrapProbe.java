package gladiatorsarius.coworld.client.subserver;

import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/** Inert class-space witness. Public for construction across runtime packages, not a mod entrypoint. */
public final class BundledBootstrapProbe implements IntSupplier, LongSupplier {
    private static int state;
    private final int step;

    public BundledBootstrapProbe(int step) {
        this.step = step;
    }

    @Override
    public int getAsInt() {
        // A field shared by all instances of this class, but not across defining loaders.
        state += step;
        return state;
    }

    @Override
    public long getAsLong() {
        return ProcessHandle.current().pid();
    }
}
