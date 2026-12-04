package com.example.youtubetrend.stock.service;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;

@Component
public class StockCdnDownloadProvider implements StockDownloadProvider {
    private static final Set<String> PIXABAY_HOSTS = Set.of("cdn.pixabay.com");
    // Retain support for already-selected legacy Pexels records; all new discovery uses Pixabay.
    private static final Set<String> LEGACY_PEXELS_HOSTS = Set.of("videos.pexels.com", "images.pexels.com");
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NEVER).build();

    @Override
    public StockDownloadResponse download(String provider, String url) throws IOException, InterruptedException {
        URI uri = URI.create(url);
        String host = uri.getHost();
        Set<String> allowedHosts = "PIXABAY".equals(provider) ? PIXABAY_HOSTS
            : "PEXELS".equals(provider) ? LEGACY_PEXELS_HOSTS : Set.of();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || !allowedHosts.contains(host)
            || uri.getUserInfo() != null || uri.getPort() != -1) {
            throw new IllegalArgumentException("Stock download URL must use a trusted HTTPS CDN for its provider");
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3))
            .header("Accept", "video/mp4").GET().build();
        HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            response.body().close();
            throw new IOException("Stock media download failed with HTTP " + response.statusCode());
        }
        return new StockDownloadResponse(response.body(),
            response.headers().firstValue("Content-Type").orElse(""));
    }
}
