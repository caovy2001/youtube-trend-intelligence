package com.example.youtubetrend.stock.service;

import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class PexelsStockDownloadProvider implements StockDownloadProvider {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NEVER).build();

    @Override
    public StockDownloadResponse download(String url) throws IOException, InterruptedException {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
            || !(host.equals("pexels.com") || host.endsWith(".pexels.com"))) {
            throw new IllegalArgumentException("Stock download URL must use a trusted Pexels HTTPS host");
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3))
            .header("Accept", "video/mp4").GET().build();
        HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            response.body().close();
            throw new IOException("Pexels media download failed with HTTP " + response.statusCode());
        }
        return new StockDownloadResponse(response.body(),
            response.headers().firstValue("Content-Type").orElse(""));
    }
}
