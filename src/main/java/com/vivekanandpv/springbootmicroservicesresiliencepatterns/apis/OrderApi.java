package com.vivekanandpv.springbootmicroservicesresiliencepatterns.apis;

import com.vivekanandpv.springbootmicroservicesresiliencepatterns.config.DownstreamClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("api/v1/orders")
public class OrderApi {
    private final DownstreamClient downstream;

    public OrderApi(DownstreamClient downstream) {
        this.downstream = downstream;
    }

    /**
     * Fire many parallel calls to the downstream inventory service through a Bulkhead and return a summary.
     * Example:
     *  GET http://localhost:8080/api/v1/orders?calls=20&delayMs=1000&mode=semaphore
     *  GET http://localhost:8080/api/v1/orders?calls=50&delayMs=1000&mode=threadpool
     */
    @GetMapping
    public ResponseEntity<?> demo(@RequestParam(defaultValue = "20") int calls,
                                  @RequestParam(defaultValue = "1000") int delayMs,
                                  @RequestParam(defaultValue = "semaphore") String mode,
                                  @RequestParam(defaultValue = "false") boolean fail) {

        Instant start = Instant.now();
        AtomicInteger success = new AtomicInteger();
        AtomicInteger fallback = new AtomicInteger();

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (int i = 0; i < calls; i++) {
            if ("threadpool".equalsIgnoreCase(mode)) {
                CompletableFuture<String> f = downstream.callInventoryAsync(delayMs, fail);
                futures.add(f.handle((res, ex) -> {
                    if (ex != null || (res != null && res.startsWith("fallback"))) fallback.incrementAndGet();
                    else success.incrementAndGet();
                    return null;
                }));
            } else {
                CompletableFuture<String> f = CompletableFuture.supplyAsync(() -> downstream.callInventorySync(delayMs, fail));
                futures.add(f.handle((res, ex) -> {
                    if (ex != null || (res != null && res.startsWith("fallback"))) fallback.incrementAndGet();
                    else success.incrementAndGet();
                    return null;
                }));
            }
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        Duration took = Duration.between(start, Instant.now());

        return ResponseEntity.ok(Map.of(
                "mode", mode,
                "requestedCalls", calls,
                "delayMsEach", delayMs,
                "succeeded", success.get(),
                "fallbacksOrRejected", fallback.get(),
                "elapsedMs", took.toMillis()
        ));
    }
}
