package com.example.youtubetrend.publishing.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.opportunity.model.ContentOpportunity;
import com.example.youtubetrend.opportunity.repository.ContentOpportunityRepository;
import com.example.youtubetrend.publishing.dto.YouTubeFeedbackResponse;
import com.example.youtubetrend.publishing.model.YouTubeAnalyticsSnapshot;
import com.example.youtubetrend.publishing.model.YouTubeFeedbackReport;
import com.example.youtubetrend.publishing.repository.YouTubeAnalyticsSnapshotRepository;
import com.example.youtubetrend.publishing.repository.YouTubeFeedbackReportRepository;
import com.example.youtubetrend.scoring.model.TopicScore;
import com.example.youtubetrend.scoring.repository.TopicScoreRepository;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.youtubetrend.common.exception.ResourceNotFoundException;

import java.time.LocalDate;
import java.util.*;

@Service
public class YouTubeFeedbackService {
    private static final int WINDOW_DAYS = 7;
    private final VideoProjectRepository projects;
    private final YouTubeAnalyticsSnapshotRepository snapshots;
    private final YouTubeFeedbackReportRepository reports;
    private final AssetPlanRepository plans;
    private final VideoScriptRepository scripts;
    private final ContentOpportunityRepository opportunities;
    private final TopicScoreRepository topicScores;
    private final ObjectMapper mapper;

    public YouTubeFeedbackService(VideoProjectRepository projects,YouTubeAnalyticsSnapshotRepository snapshots,
        YouTubeFeedbackReportRepository reports,AssetPlanRepository plans,VideoScriptRepository scripts,
        ContentOpportunityRepository opportunities,TopicScoreRepository topicScores,ObjectMapper mapper) {
        this.projects=projects;this.snapshots=snapshots;this.reports=reports;this.plans=plans;
        this.scripts=scripts;this.opportunities=opportunities;this.topicScores=topicScores;this.mapper=mapper;
    }

    @Transactional
    public YouTubeFeedbackResponse generate(UUID projectId) {
        VideoProject project=projects.findById(projectId)
            .orElseThrow(()->new ResourceNotFoundException("Video project not found"));
        List<YouTubeAnalyticsSnapshot> data=snapshots.findByVideoProjectIdOrderByReportDateAsc(projectId);
        if(data.isEmpty())throw new IllegalStateException("Refresh YouTube Analytics before generating feedback");

        LocalDate end=data.getLast().getReportDate();
        LocalDate start=end.minusDays((WINDOW_DAYS*2)-1);
        LocalDate recentStart=end.minusDays(WINDOW_DAYS-1);
        LocalDate previousEnd=recentStart.minusDays(1);
        WindowSummary recent=summarize(data,recentStart,end);
        WindowSummary previous=summarize(data,start,previousEnd);
        Integer plannedDuration=null;
        String sourceTitle=null;
        String format=null;
        Double initialTopicScore=null;
        AssetPlan plan=plans.findById(project.getAssetPlanId()).orElse(null);
        if(plan!=null) {
            VideoScript script=scripts.findById(plan.getScriptId()).orElse(null);
            if(script!=null){plannedDuration=script.getTargetDurationSeconds();format=script.getFormat().name();}
            ContentOpportunity opportunity=opportunities.findById(plan.getOpportunityId()).orElse(null);
            if(opportunity!=null) {
                sourceTitle=opportunity.getTitle();
                TopicScore score=topicScores.findById(opportunity.getTopicScoreId()).orElse(null);
                if(score!=null)initialTopicScore=score.getTotalScore();
            }
        }
        Double durationRatio=plannedDuration==null||plannedDuration<=0?null:
            recent.averageViewDurationSeconds()/plannedDuration*100.0;
        FeedbackMetrics metrics=new FeedbackMetrics(recent,previous,percentChange(previous.views(),recent.views()),
            recent.engagementRate()-previous.engagementRate(),
            recent.averageViewDurationSeconds()-previous.averageViewDurationSeconds(),durationRatio);
        boolean enoughData=recent.daysWithData()>=3&&previous.daysWithData()>=3;
        List<FeedbackInsight> insights=new ArrayList<>();
        List<FeedbackRecommendation> recommendations=new ArrayList<>();
        if(enoughData) buildFeedback(metrics,insights,recommendations);
        else recommendations.add(new FeedbackRecommendation("COLLECT_MORE_DATA","INFO",
            "Collect at least three reporting days in each seven-day comparison window before drawing performance conclusions.",
            "Recent window: "+recent.daysWithData()+" days; previous window: "+previous.daysWithData()+" days"));
        recommendations.add(new FeedbackRecommendation("CTR_DATA_LIMITATION","INFO",
            "Do not attribute reach changes to the title or thumbnail yet; organic impressions and thumbnail CTR are not available in this dataset.",
            "YouTube Analytics snapshots contain views and watch metrics, but no organic impression denominator"));
        FeedbackContext context=new FeedbackContext(sourceTitle,format,plannedDuration,initialTopicScore,
            "Average view duration divided by planned script duration is a viewing-duration proxy, not audience-retention curve data.");
        int version=reports.countByVideoProjectId(projectId)+1;
        try {
            YouTubeFeedbackReport saved=reports.save(new YouTubeFeedbackReport(projectId,version,
                enoughData?"READY":"INSUFFICIENT_DATA",start,end,mapper.writeValueAsString(metrics),
                mapper.writeValueAsString(insights),mapper.writeValueAsString(recommendations),
                mapper.writeValueAsString(context)));
            return response(saved);
        } catch(Exception ex) { throw new IllegalStateException("Could not persist YouTube feedback report",ex); }
    }

    @Transactional(readOnly=true)
    public YouTubeFeedbackResponse latest(UUID projectId) {
        if(!projects.existsById(projectId))throw new ResourceNotFoundException("Video project not found");
        YouTubeFeedbackReport report=reports.findFirstByVideoProjectIdOrderByGeneratedAtDesc(projectId)
            .orElseThrow(()->new ResourceNotFoundException("No feedback report exists for this video project"));
        return response(report);
    }

    @Transactional(readOnly=true)
    public List<YouTubeFeedbackResponse> history(UUID projectId) {
        if(!projects.existsById(projectId))throw new ResourceNotFoundException("Video project not found");
        return reports.findByVideoProjectIdOrderByGeneratedAtDesc(projectId).stream().map(this::response).toList();
    }

    private WindowSummary summarize(List<YouTubeAnalyticsSnapshot> rows,LocalDate start,LocalDate end) {
        List<YouTubeAnalyticsSnapshot> window=rows.stream()
            .filter(row->!row.getReportDate().isBefore(start)&&!row.getReportDate().isAfter(end)).toList();
        long views=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getViews).sum();
        long likes=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getLikes).sum();
        long comments=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getComments).sum();
        long shares=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getShares).sum();
        long gained=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getSubscribersGained).sum();
        long lost=window.stream().mapToLong(YouTubeAnalyticsSnapshot::getSubscribersLost).sum();
        double minutes=window.stream().mapToDouble(YouTubeAnalyticsSnapshot::getEstimatedMinutesWatched).sum();
        double weightedDuration=views==0?0:window.stream()
            .mapToDouble(row->row.getAverageViewDurationSeconds()*row.getViews()).sum()/views;
        double engagement=views==0?0:(likes+comments+shares)*100.0/views;
        return new WindowSummary(window.size(),views,likes,comments,shares,minutes,weightedDuration,
            gained,lost,gained-lost,engagement);
    }

    private Double percentChange(long previous,long current) {
        return previous==0?null:(current-previous)*100.0/previous;
    }

    private void buildFeedback(FeedbackMetrics metrics,List<FeedbackInsight> insights,
        List<FeedbackRecommendation> recommendations) {
        WindowSummary recent=metrics.recent(),previous=metrics.previous();
        if(metrics.viewsChangePercent()!=null) {
            if(metrics.viewsChangePercent()>=20) insights.add(new FeedbackInsight("VIEW_MOMENTUM","POSITIVE",
                "Views increased meaningfully compared with the previous seven-day window.",
                String.format(Locale.ROOT,"Views: %d vs %d (%.1f%%)",recent.views(),previous.views(),metrics.viewsChangePercent())));
            else if(metrics.viewsChangePercent()<=-20) {
                insights.add(new FeedbackInsight("VIEW_MOMENTUM","NEGATIVE",
                    "Views declined meaningfully compared with the previous seven-day window.",
                    String.format(Locale.ROOT,"Views: %d vs %d (%.1f%%)",recent.views(),previous.views(),metrics.viewsChangePercent())));
                recommendations.add(new FeedbackRecommendation("DISTRIBUTION_REVIEW","MEDIUM",
                    "Review topic demand and publishing cadence before deciding whether to repeat this format.",
                    String.format(Locale.ROOT,"Seven-day views changed by %.1f%%",metrics.viewsChangePercent())));
            }
        }
        if(recent.views()>0) {
            if(recent.engagementRate()>=5) insights.add(new FeedbackInsight("ENGAGEMENT","POSITIVE",
                "Viewers are interacting at a relatively strong rate in the recent window.",
                String.format(Locale.ROOT,"Likes, comments and shares: %.2f%% of views",recent.engagementRate())));
            else if(recent.engagementRate()<1.5) {
                insights.add(new FeedbackInsight("ENGAGEMENT","NEEDS_ATTENTION",
                    "Interactions are low relative to recent views.",
                    String.format(Locale.ROOT,"Likes, comments and shares: %.2f%% of views",recent.engagementRate())));
                recommendations.add(new FeedbackRecommendation("AUDIENCE_PROMPT","MEDIUM",
                    "Review whether the script gives viewers a clear reason to comment, share or respond.",
                    String.format(Locale.ROOT,"Recent engagement rate: %.2f%%",recent.engagementRate())));
            }
        }
        if(metrics.averageViewDurationVsPlannedPercent()!=null) {
            double ratio=metrics.averageViewDurationVsPlannedPercent();
            if(ratio>=40) insights.add(new FeedbackInsight("WATCH_DURATION","POSITIVE",
                "Average view duration is a substantial share of the planned video duration.",
                String.format(Locale.ROOT,"Average view duration is %.1f%% of planned duration",ratio)));
            else if(ratio<20) {
                insights.add(new FeedbackInsight("WATCH_DURATION","NEEDS_ATTENTION",
                    "Average view duration is a small share of the planned video duration.",
                    String.format(Locale.ROOT,"Average view duration is %.1f%% of planned duration",ratio)));
                recommendations.add(new FeedbackRecommendation("HOOK_AND_PACING","HIGH",
                    "Review the opening hook, time-to-value and pacing; consider a tighter cut for the next version.",
                    String.format(Locale.ROOT,"Average view duration: %.1f seconds against %d planned seconds",
                        recent.averageViewDurationSeconds(),recentDuration(metrics))));
            }
        }
        if(recent.netSubscribers()>0) insights.add(new FeedbackInsight("SUBSCRIBER_CONVERSION","POSITIVE",
            "The video generated a net subscriber gain in the recent window.",
            "Net subscribers: "+recent.netSubscribers()));
        else if(recent.netSubscribers()<0) recommendations.add(new FeedbackRecommendation("AUDIENCE_FIT","MEDIUM",
            "Review whether the topic and promise match the audience that watched the video.",
            "Net subscribers: "+recent.netSubscribers()));
        if(insights.isEmpty()) insights.add(new FeedbackInsight("MIXED_PERFORMANCE","NEUTRAL",
            "No strong positive or negative signal crossed the initial feedback thresholds.",
            "Thresholds are heuristic and should be calibrated as more channel history accumulates"));
    }

    private int recentDuration(FeedbackMetrics metrics) {
        return metrics.averageViewDurationVsPlannedPercent()==null?0:
            (int)Math.round(metrics.recent().averageViewDurationSeconds()*100.0/
                metrics.averageViewDurationVsPlannedPercent());
    }

    private YouTubeFeedbackResponse response(YouTubeFeedbackReport report) {
        try {
            return YouTubeFeedbackResponse.from(report,mapper.readTree(report.getMetricsJson()),
                mapper.readTree(report.getInsightsJson()),mapper.readTree(report.getRecommendationsJson()),
                mapper.readTree(report.getContextJson()));
        } catch(Exception ex) { throw new IllegalStateException("Could not read stored feedback report",ex); }
    }

    private record WindowSummary(int daysWithData,long views,long likes,long comments,long shares,
        double estimatedMinutesWatched,double averageViewDurationSeconds,long subscribersGained,
        long subscribersLost,long netSubscribers,double engagementRate) {}
    private record FeedbackMetrics(WindowSummary recent,WindowSummary previous,Double viewsChangePercent,
        double engagementRateDeltaPoints,double averageViewDurationDeltaSeconds,
        Double averageViewDurationVsPlannedPercent) {}
    private record FeedbackInsight(String code,String sentiment,String summary,String evidence) {}
    private record FeedbackRecommendation(String code,String priority,String action,String evidence) {}
    private record FeedbackContext(String sourceTopicTitle,String videoFormat,Integer plannedDurationSeconds,
        Double originalTopicScore,String measurementNote) {}
}
