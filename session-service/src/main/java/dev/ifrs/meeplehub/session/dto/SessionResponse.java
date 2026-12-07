package dev.ifrs.meeplehub.session.dto;

import java.time.OffsetDateTime;
import java.util.List;

public class SessionResponse {

    public Long id;
    public Long gameId;
    public Long ownerId;
    public OffsetDateTime playedAt;
    public Integer duration;
    public String location;
    public String notes;
    public List<PlayerResponse> players;
}
