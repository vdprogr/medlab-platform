package com.medlab.common.loinc;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CsvLoincSourceTest {

    private static final String CSV = """
            loinc,description,type,unit,normal_low,normal_high,critical_low,critical_high,normal_values
            2823-3,Potassium,numeric,mmol/L,3.5,5.0,2.5,6.5,
            5794-3,Urine leukocytes,text,,,,,,Urine leukocytes not detected (finding)
            """;

    @Test
    void mapsNumericAndTextRows() {
        CsvLoincSource source = new CsvLoincSource(() -> new StringReader(CSV));

        LoincEntry k = source.load("2823-3").orElseThrow();
        assertThat(k.name()).isEqualTo("Potassium");
        assertThat(k.unit()).isEqualTo("mmol/L");
        assertThat(k.normalRange().low()).isEqualTo(3.5);
        assertThat(k.criticalRange().high()).isEqualTo(6.5);

        LoincEntry t = source.load("5794-3").orElseThrow();
        assertThat(t.normalValues()).containsExactly("Urine leukocytes not detected (finding)");
        assertThat(t.normalRange()).isNull();

        assertThat(source.load("nope")).isEmpty();
    }

    @Test
    void defaultSourceFindsAll21Labs() {
        LoincCatalog catalog = LoincCatalog.withDefaultSource();
        List<String> codes = List.of("2823-3", "6298-4", "2951-2", "2947-0", "2160-0", "38483-4", "3094-0",
                "6299-2", "718-7", "1751-7", "17861-6", "49765-1", "2028-9", "20565-8", "2345-7", "2339-0",
                "33914-3", "5794-3", "5799-2", "5802-4", "2514-8");
        assertThat(codes).hasSize(21).allSatisfy(c -> assertThat(catalog.find(c)).as(c).isPresent());
    }

    @Test
    void parsesCsvOnceEvenWhenFirstUseIsConcurrent() throws Exception {
        AtomicInteger opened = new AtomicInteger();
        CsvLoincSource source = new CsvLoincSource(() -> {
            opened.incrementAndGet();
            // Intentional delay: widens the race window so concurrent first calls overlap.
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return (Reader) new StringReader(CSV);
        });
        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(5, TimeUnit.SECONDS);
                    return source.load("2823-3").isPresent();
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            for (Future<Boolean> f : futures) {
                assertThat(f.get(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(opened).hasValue(1);
    }
}
