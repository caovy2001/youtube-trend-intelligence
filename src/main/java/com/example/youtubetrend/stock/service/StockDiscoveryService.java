package com.example.youtubetrend.stock.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.assets.service.AssetItem;
import com.example.youtubetrend.stock.dto.StockSelectionResponse;
import com.example.youtubetrend.stock.model.StockSelection;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class StockDiscoveryService {
    private final AssetPlanRepository plans;
    private final StockSelectionRepository selections;
    private final StockVideoProvider provider;
    private final ObjectMapper mapper;
    public StockDiscoveryService(AssetPlanRepository plans,StockSelectionRepository selections,
        StockVideoProvider provider,ObjectMapper mapper){this.plans=plans;this.selections=selections;this.provider=provider;this.mapper=mapper;}

    public List<StockVideoCandidate> search(UUID planId,int sequence,String query,String orientation,String size,int page,int perPage){
        AssetItem item=item(planId,sequence);
        if(!"B_ROLL".equals(item.category())) throw new IllegalArgumentException("Stock video search is only available for B_ROLL items");
        if(query==null||query.isBlank()||query.length()>200) throw new IllegalArgumentException("Search query must contain 1 to 200 characters");
        if(!Set.of("landscape","portrait","square").contains(orientation)) throw new IllegalArgumentException("Unsupported video orientation");
        if(!Set.of("large","medium","small").contains(size)) throw new IllegalArgumentException("Unsupported video size");
        if(page<1||page>100) throw new IllegalArgumentException("Page must be between 1 and 100");
        if(perPage<1||perPage>20) throw new IllegalArgumentException("perPage must be between 1 and 20");
        return provider.search(query,orientation,size,page,perPage);
    }

    @Transactional
    public StockSelectionResponse select(UUID planId,int sequence,long videoId,long fileId){
        AssetItem item=item(planId,sequence);
        if(!"B_ROLL".equals(item.category())) throw new IllegalArgumentException("Stock video selection is only available for B_ROLL items");
        StockVideoCandidate candidate=provider.getVideo(videoId);
        StockVideoFile file=candidate.files().stream().filter(f->f.id()==fileId).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Selected video file variant was not found"));
        StockSelection saved=selections.save(new StockSelection(planId,sequence,provider.providerName(),candidate.id(),file.id(),
            candidate.pageUrl(),candidate.previewUrl(),candidate.creatorName(),candidate.creatorUrl(),
            file.downloadUrl(),candidate.durationSeconds(),file.width(),file.height(),file.quality(),file.fileType()));
        return StockSelectionResponse.from(saved);
    }

    @Transactional(readOnly=true)
    public List<StockSelectionResponse> list(UUID planId){
        if(!plans.existsById(planId)) throw new IllegalArgumentException("Asset plan not found");
        return selections.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream().map(StockSelectionResponse::from).toList();
    }

    @Transactional
    public StockSelectionResponse review(UUID id,String status,String note){
        StockSelection s=selections.findById(id).orElseThrow(()->new IllegalArgumentException("Stock selection not found"));
        s.review(status,note); return StockSelectionResponse.from(s);
    }

    private AssetItem item(UUID planId,int sequence){
        AssetPlan plan=plans.findById(planId).orElseThrow(()->new IllegalArgumentException("Asset plan not found"));
        try{return mapper.readValue(plan.getAssetsJson(),new TypeReference<List<AssetItem>>(){}).stream()
            .filter(a->a.sequence()==sequence).findFirst().orElseThrow(()->new IllegalArgumentException("Asset item not found"));}
        catch(IllegalArgumentException ex){throw ex;}
        catch(Exception ex){throw new IllegalStateException("Could not read asset plan",ex);}
    }
}