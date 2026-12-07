package dev.ifrs.meeplehub.collection.dto;

import jakarta.validation.constraints.NotNull;

import dev.ifrs.meeplehub.collection.entity.LibraryStatus;

public class LibraryStatusRequest {

    @NotNull(message = "status é obrigatório.")
    public LibraryStatus status;
}
