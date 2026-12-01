package com.example.youtubetrend.stock.service;

import java.io.InputStream;

public record StockDownloadResponse(InputStream body, String contentType) implements AutoCloseable {
    @Override public void close() throws java.io.IOException { body.close(); }
}
