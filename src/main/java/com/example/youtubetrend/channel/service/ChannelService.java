package com.example.youtubetrend.channel.service;

import com.example.youtubetrend.channel.dto.*;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional
public class ChannelService {
    private final ChannelRepository repository;
    public ChannelService(ChannelRepository repository) { this.repository = repository; }

    public ChannelResponse create(ChannelRequest r) {
        Channel c = new Channel(r.name().trim(), r.niche().trim(), r.description(),
            r.targetAgeMin(), r.targetAgeMax(), r.targetLanguage().trim(), r.targetMarket().trim(),
            r.targetDurationMin(), r.targetDurationMax(), r.contentPillars(), r.videoFormats());
        return ChannelResponse.from(repository.save(c));
    }

    @Transactional(readOnly = true)
    public ChannelResponse get(UUID id) { return ChannelResponse.from(find(id)); }

    @Transactional(readOnly = true)
    public List<ChannelResponse> list() {
        return repository.findAll().stream().map(ChannelResponse::from).toList();
    }

    public ChannelResponse update(UUID id, ChannelRequest r) {
        Channel c = find(id);
        c.update(r.name().trim(), r.niche().trim(), r.description(), r.targetAgeMin(),
            r.targetAgeMax(), r.targetLanguage().trim(), r.targetMarket().trim(),
            r.targetDurationMin(), r.targetDurationMax(), r.contentPillars(), r.videoFormats());
        return ChannelResponse.from(repository.save(c));
    }

    public void delete(UUID id) { repository.delete(find(id)); }

    private Channel find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Channel not found: " + id));
    }
}
