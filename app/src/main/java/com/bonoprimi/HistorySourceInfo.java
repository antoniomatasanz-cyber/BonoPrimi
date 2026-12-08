package com.bonoprimi;

public final class HistorySourceInfo {
    public final String source;
    public final int recentDrawCount;
    public final RecentLotteryStatistics recentStatistics;

    public HistorySourceInfo(
            String source, int recentDrawCount, RecentLotteryStatistics recentStatistics) {
        this.source = source;
        this.recentDrawCount = recentDrawCount;
        this.recentStatistics = recentStatistics;
    }
}
