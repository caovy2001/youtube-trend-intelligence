package com.example.youtubetrend.channel.controller;

import com.example.youtubetrend.channel.dto.*;
import com.example.youtubetrend.channel.service.ChannelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/channels")
public class ChannelController {
    private final ChannelService service;
    public ChannelController(ChannelService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChannelResponse create(@Valid @RequestBody ChannelRequest request) { return service.create(request); }

    @GetMapping
    public List<ChannelResponse> list() { return service.list(); }

    @GetMapping("/{id}")
    public ChannelResponse get(@PathVariable UUID id) { return service.get(id); }

    @PutMapping("/{id}")
    public ChannelResponse update(@PathVariable UUID id, @Valid @RequestBody ChannelRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { service.delete(id); }
}
