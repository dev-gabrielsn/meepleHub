package dev.ifrs.meeplehub.collection.dto;

import java.time.OffsetDateTime;

public class RatingResponse {

    public Long id;
    public Long userId;
    public Long gameId;
    public Integer score;
    public String comment;
    public OffsetDateTime createdAt;
}
