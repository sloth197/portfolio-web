package com.sloth.portfolio.service;

import com.sloth.portfolio.repo.ProjectAssetRepository;
import com.sloth.portfolio.repo.ProjectRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ProjectAssetServiceCacheTest {
    @Test
    void cachesSuccessfulImagesButDoesNotCacheFailuresOrFiles() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        byte[] body = "image data".getBytes(StandardCharsets.UTF_8);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int request = requests.incrementAndGet();
            if (request == 1) {
                exchange.sendResponseHeaders(503, -1);
            } else {
                exchange.getResponseHeaders().set("Content-Type", "image/png");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.start();
        try {
            ProjectAssetService service = new ProjectAssetService(
                    mock(ProjectRepository.class), mock(ProjectAssetRepository.class),
                    "supabase", "unused", "http://127.0.0.1:" + server.getAddress().getPort(),
                    "test-bucket", "test-key");
            assertThrows(RuntimeException.class, () -> service.loadAssetByStoredName("test.png"));
            assertArrayEquals(body, service.loadAssetByStoredName("test.png").resource().getContentAsByteArray());
            assertArrayEquals(body, service.loadAssetByStoredName("test.png").resource().getContentAsByteArray());
            assertEquals(2, requests.get());
            service.loadAssetByStoredName("test.txt");
            service.loadAssetByStoredName("test.txt");
            assertEquals(4, requests.get());
        } finally {
            server.stop(0);
        }
    }
}
