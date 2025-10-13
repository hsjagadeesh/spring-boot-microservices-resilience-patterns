package com.vivekanandpv.upstreamservice.apis;

import com.vivekanandpv.upstreamservice.models.Book;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/v1/inventories")
public class InventoryApi {
    
    //  Simulates a slow downstream call with configurable latency and occasional errors.
    @GetMapping("/slow")
    public ResponseEntity<String> slow(@RequestParam(defaultValue = "1000") int delayMs,
                                       @RequestParam(defaultValue = "false") boolean fail) throws InterruptedException {
        Thread.sleep(Math.max(0, delayMs));
        if (fail) {
            return ResponseEntity.internalServerError().body("inventory: simulated failure");
        }
        return ResponseEntity.ok("inventory: ok after " + delayMs + " ms");
    }
}
