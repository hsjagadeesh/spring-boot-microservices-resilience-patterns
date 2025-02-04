package com.vivekanandpv.springbootmicroservicesresiliencepatterns.apis;

import com.vivekanandpv.springbootmicroservicesresiliencepatterns.models.Book;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/v1/books")
public class BookApi {
    private final Logger logger = LoggerFactory.getLogger(BookApi.class);

    public BookApi(RateLimiterRegistry rateLimiterRegistry) {
        rateLimiterRegistry.getAllRateLimiters().forEach(r -> 
            r.getEventPublisher().onEvent(event -> logger.info(event.toString())));                   
    }

    @GetMapping
    @RateLimiter(name = "apiRateLimiter", fallbackMethod = "rateLimitFallback")
    public ResponseEntity<Book> getData() {
        return ResponseEntity.ok(new Book(14, "Learning Spring", 800, 1024));
    }

    public ResponseEntity<String> rateLimitFallback(Exception e) {
        return ResponseEntity.status(429).body("Too many requests - Try again later.");
    }
}
