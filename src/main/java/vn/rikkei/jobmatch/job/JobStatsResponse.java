package vn.rikkei.jobmatch.job;

import java.util.Map;

public record JobStatsResponse(Map<String, LevelStats> byLevel) {

    public record LevelStats(long openJobs, long applications) {
    }
}
