package com.medlab.common.loinc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medlab.common.model.Range;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LoincCatalogTest {

    private static final LoincEntry POTASSIUM =
            new LoincEntry("2823-3", "Potassium", "mmol/L", new Range(3.5, 5.0), new Range(2.5, 6.5), Set.of());

    /** Fake source with a call counter and an optional delay. */
    private static final class CountingSource implements LoincSource {
        final AtomicInteger calls = new AtomicInteger();
        final long delayMillis;

        CountingSource(long delayMillis) {
            this.delayMillis = delayMillis;
        }

        @Override
        public Optional<LoincEntry> load(String code) {
            calls.incrementAndGet();
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
            return "2823-3".equals(code) ? Optional.of(POTASSIUM) : Optional.empty();
        }
    }

    @Test
    void returnsKnownEntry() {
        LoincCatalog catalog = new LoincCatalog(new CountingSource(0));
        assertThat(catalog.find("2823-3")).contains(POTASSIUM);
    }

    @Test
    void unknownCodeIsEmptyNotAnException() {
        LoincCatalog catalog = new LoincCatalog(new CountingSource(0));
        assertThat(catalog.find("0000-0")).isEmpty();
    }

    @Test
    void knownCodeIsLoadedOnce() {
        CountingSource source = new CountingSource(0);
        LoincCatalog catalog = new LoincCatalog(source);
        catalog.find("2823-3");
        catalog.find("2823-3");
        assertThat(source.calls).hasValue(1);
    }

    @Test
    void unknownCodeIsCachedToo() {
        CountingSource source = new CountingSource(0);
        LoincCatalog catalog = new LoincCatalog(source);
        assertThat(catalog.find("0000-0")).isEmpty();
        assertThat(catalog.find("0000-0")).isEmpty();
        assertThat(source.calls).hasValue(1);
    }

    @Test
    void rejectsNullAndBlankCodes() {
        LoincCatalog catalog = new LoincCatalog(new CountingSource(0));
        assertThatThrownBy(() -> catalog.find(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> catalog.find("  ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsSourceReturningNull() {
        LoincCatalog catalog = new LoincCatalog(code -> null);
        assertThatThrownBy(() -> catalog.find("2823-3")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void concurrentRequestsForSameKnownCodeLoadOnce() throws Exception {
        CountingSource source = new CountingSource(50);
        LoincCatalog catalog = new LoincCatalog(source);
        List<Optional<LoincEntry>> results = runConcurrently(32, catalog, "2823-3");
        assertThat(source.calls).hasValue(1);
        assertThat(results).hasSize(32).allSatisfy(r -> assertThat(r).containsSame(results.get(0).orElseThrow()));
    }

    @Test
    void concurrentRequestsForSameUnknownCodeLoadOnce() throws Exception {
        CountingSource source = new CountingSource(50);
        LoincCatalog catalog = new LoincCatalog(source);
        List<Optional<LoincEntry>> results = runConcurrently(32, catalog, "0000-0");
        assertThat(source.calls).hasValue(1);
        assertThat(results).hasSize(32).allSatisfy(r -> assertThat(r).isEmpty());
    }

    @Test
    void concurrentRequestsForSeveralCodesLoadEachOnce() throws Exception {
        CountingSource source = new CountingSource(50);
        LoincCatalog catalog = new LoincCatalog(source);
        String[] codes = {"2823-3", "0000-1", "0000-2", "0000-3"};
        int threads = 32;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                String code = codes[i % codes.length];
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(5, TimeUnit.SECONDS);
                    return catalog.find(code);
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            for (Future<?> f : futures) {
                f.get(5, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(source.calls).hasValue(codes.length);
    }

    /**
     * Starts all threads together on a latch and asks for the same code. The delay inside the fake source
     * is intentional: it keeps the first load running long enough that the other threads really do
     * collide with it, which widens the race window. Without {@code computeIfAbsent} this would load
     * more than once.
     */
    private static List<Optional<LoincEntry>> runConcurrently(int threads, LoincCatalog catalog, String code)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Optional<LoincEntry>>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!go.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("start signal timed out");
                    }
                    return catalog.find(code);
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).as("all threads started").isTrue();
            go.countDown();
            List<Optional<LoincEntry>> results = new ArrayList<>();
            for (Future<Optional<LoincEntry>> f : futures) {
                results.add(f.get(5, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }
}
