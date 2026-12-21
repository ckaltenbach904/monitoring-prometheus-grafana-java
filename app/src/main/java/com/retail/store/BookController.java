package com.retail.store;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Small retail book API with CUSTOM metrics for Prometheus:
 *   api_book_requests_total{title, action}  - counter: API requests per book
 *   api_book_response_seconds_*{title}       - timer: API response time per book
 *   books_in_stock{title}                    - gauge: current stock level
 *   api_book_out_of_stock_total{title}       - counter: orders that hit an empty stock
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    record Book(int id, String title, AtomicInteger stock) {
    }

    private final Map<Integer, Book> books = new LinkedHashMap<>();
    private final MeterRegistry registry;

    public BookController(MeterRegistry registry) {
        this.registry = registry;
        addBook(1, "Clean code", 12);
        addBook(2, "Domain Driven Design", 8);
        addBook(3, "Fundamental Algorithms", 5);
    }

    private void addBook(int id, String title, int stock) {
        Book book = new Book(id, title, new AtomicInteger(stock));
        books.put(id, book);
        Gauge.builder("books_in_stock", book.stock(), AtomicInteger::get)
                .description("Books currently in stock")
                .tag("title", title)
                .register(registry);
    }

    private void countRequest(String title, String action) {
        Counter.builder("api_book_requests")
                .description("API requests per book")
                .tag("title", title)
                .tag("action", action)
                .register(registry)
                .increment();
    }

    /** GET /api/books - list all books */
    @GetMapping
    public List<Map<String, Object>> listBooks() {
        countRequest("all", "list");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Book book : books.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", book.id());
            item.put("title", book.title());
            item.put("stock", book.stock().get());
            result.add(item);
        }
        return result;
    }

    /** GET /api/books/{id} - view one book (with simulated processing time) */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> viewBook(@PathVariable int id) throws InterruptedException {
        Book book = books.get(id);
        if (book == null) {
            countRequest("unknown", "view");
            return ResponseEntity.notFound().build();
        }
        Timer.Sample sample = Timer.start(registry);
        Thread.sleep(ThreadLocalRandom.current().nextInt(20, 250));
        sample.stop(Timer.builder("api_book_response")
                .description("API response time per book")
                .tag("title", book.title())
                .register(registry));
        countRequest(book.title(), "view");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", book.id());
        body.put("title", book.title());
        body.put("stock", book.stock().get());
        return ResponseEntity.ok(body);
    }

    /** POST /api/books/{id}/order - buy one copy; an empty stock is restocked */
    @PostMapping("/{id}/order")
    public ResponseEntity<Map<String, Object>> orderBook(@PathVariable int id) {
        Book book = books.get(id);
        if (book == null) {
            countRequest("unknown", "order");
            return ResponseEntity.notFound().build();
        }
        countRequest(book.title(), "order");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", book.title());
        if (book.stock().get() <= 0) {
            Counter.builder("api_book_out_of_stock")
                    .description("Orders that found the stock empty")
                    .tag("title", book.title())
                    .register(registry)
                    .increment();
            book.stock().set(15);
            body.put("status", "out of stock - restocked to 15");
            return ResponseEntity.status(409).body(body);
        }
        body.put("status", "ordered");
        body.put("stock", book.stock().decrementAndGet());
        return ResponseEntity.ok(body);
    }
}
