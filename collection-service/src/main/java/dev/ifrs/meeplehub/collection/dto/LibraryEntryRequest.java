package dev.ifrs.meeplehub.collection.dto;

import jakarta.validation.constraints.NotNull;

import dev.ifrs.meeplehub.collection.entity.LibraryStatus;

public class LibraryEntryRequest {

    @NotNull(message = "gameId é obrigatório.")
    public Long gameId;

    @NotNull(message = "status é obrigatório.")
    public LibraryStatus status;
}
