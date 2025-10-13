package com.vivekanandpv.springbootmicroservicesresiliencepatterns.config;

import io.github.resilience4j.bulkhead.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

@Service
public class DownstreamClient {

    private final RestTemplate restTemplate;
    private final Bulkhead semaphore;
    private final ThreadPoolBulkhead tpb;
    private final ExecutorService exec = Executors.newFixedThreadPool(64);

    public DownstreamClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
        this.semaphore = Bulkhead.of("inventorySemaphore",
                BulkheadConfig.custom()
                        .maxConcurrentCalls(5)
                        .maxWaitDuration(java.time.Duration.ZERO)
                        .build());

        this.tpb = ThreadPoolBulkhead.of("inventoryPool",
                ThreadPoolBulkheadConfig.custom()
                        .coreThreadPoolSize(2)
                        .maxThreadPoolSize(2)
                        .queueCapacity(4)
                        .build());
    }

    public String callInventorySync(int delayMs, boolean fail) {
        String url = "http://localhost:8081/api/v1/inventories/slow?delayMs=" + delayMs + "&fail=" + fail;
        Supplier<String> guarded = Bulkhead.decorateSupplier(semaphore, () ->
                restTemplate.getForObject(url, String.class));
        try {
            return guarded.get();
        } catch (BulkheadFullException ex) {
            return "fallback-sync(bulkhead-full)";
        } catch (Exception ex) {
            return "fallback-sync(error)";
        }
    }

    public CompletableFuture<String> callInventoryAsync(int delayMs, boolean fail) {
        String url = "http://localhost:8081/api/v1/inventories/slow?delayMs=" + delayMs + "&fail=" + fail;
        Supplier<CompletionStage<String>> guarded =
                ThreadPoolBulkhead.decorateSupplier(tpb, () ->
                        restTemplate.getForObject(url, String.class));

        try {
            CompletionStage<String> stage = guarded.get();
            return stage.handle((res, ex) -> {
                if (ex != null) return "fallback-async(" + ex.getClass().getSimpleName() + ")";
                return res;
            }).toCompletableFuture();
        } catch (BulkheadFullException ex) {
            return CompletableFuture.completedFuture("fallback-async(bulkhead-full)");
        } catch (Exception ex) {
            return CompletableFuture.completedFuture("fallback-async(error)");
        }
    }
}