package dev.ifrs.meeplehub.collection.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class RatingRequest {

    @NotNull(message = "gameId é obrigatório.")
    public Long gameId;

    @NotNull(message = "A nota é obrigatória.")
    @Min(value = 1, message = "A nota deve ser no mínimo 1.")
    @Max(value = 10, message = "A nota deve ser no máximo 10.")
    public Integer score;

    @Size(max = 2000, message = "O comentário deve ter no máximo 2000 caracteres.")
    public String comment;
}
