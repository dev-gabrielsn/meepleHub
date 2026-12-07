package dev.ifrs.meeplehub.collection.dto;

import java.time.OffsetDateTime;

public class LibraryEntryResponse {

    public Long id;
    public Long userId;
    public Long gameId;
    public String status;
    public OffsetDateTime addedAt;
}
