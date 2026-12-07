package dev.ifrs.meeplehub.session.dto;

import java.math.BigDecimal;

public class StatisticsResponse {

    public long sessions;
    public long distinctGames;
    public long wins;
    public long losses;
    public BigDecimal winRate;
    public Long mostPlayedGameId;
    public BigDecimal averageDurationMinutes;
}
