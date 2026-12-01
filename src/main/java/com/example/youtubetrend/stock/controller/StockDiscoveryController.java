package com.example.youtubetrend.stock.controller;

import com.example.youtubetrend.stock.dto.StockIngestionResponse;
import com.example.youtubetrend.stock.dto.StockSelectionResponse;
import com.example.youtubetrend.stock.service.StockDiscoveryService;
import com.example.youtubetrend.stock.service.StockMediaIngestionService;
import com.example.youtubetrend.stock.service.StockVideoCandidate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class StockDiscoveryController {
    private final StockDiscoveryService service;
    private final StockMediaIngestionService ingestion;
    public StockDiscoveryController(StockDiscoveryService service, StockMediaIngestionService ingestion){
        this.service=service; this.ingestion=ingestion;
    }

    @GetMapping("/asset-plans/{planId}/items/{sequence}/stock-videos")
    public List<StockVideoCandidate> search(@PathVariable UUID planId,@PathVariable int sequence,
        @RequestParam String query,@RequestParam(defaultValue="landscape") String orientation,
        @RequestParam(defaultValue="medium") String size,@RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="10") int perPage){
        return service.search(planId,sequence,query,orientation,size,page,perPage);
    }

    @PostMapping("/asset-plans/{planId}/items/{sequence}/stock-selections")
    @ResponseStatus(HttpStatus.CREATED)
    public StockSelectionResponse select(@PathVariable UUID planId,@PathVariable int sequence,@RequestBody SelectRequest request){
        return service.select(planId,sequence,request.videoId(),request.fileId());
    }

    @GetMapping("/asset-plans/{planId}/stock-selections")
    public List<StockSelectionResponse> list(@PathVariable UUID planId){return service.list(planId);}

    @PostMapping("/stock-selections/{selectionId}/review")
    public StockSelectionResponse review(@PathVariable UUID selectionId,@RequestBody ReviewRequest request){
        return service.review(selectionId,request.status(),request.note());
    }

    @PostMapping("/stock-selections/{selectionId}/download")
    public StockIngestionResponse download(@PathVariable UUID selectionId){return ingestion.download(selectionId);}

    public record SelectRequest(long videoId,long fileId){}
    public record ReviewRequest(String status,String note){}
}
