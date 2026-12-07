package dev.ifrs.meeplehub.catalog.dto;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GameRequest {

    @NotBlank(message = "O título é obrigatório.")
    @Size(max = 200, message = "O título deve ter no máximo 200 caracteres.")
    public String title;

    @Size(max = 4000, message = "A descrição deve ter no máximo 4000 caracteres.")
    public String description;

    @Min(value = 1800, message = "O ano deve ser no mínimo 1800.")
    @Max(value = 2100, message = "O ano deve ser no máximo 2100.")
    public Integer year;

    @NotNull(message = "minPlayers é obrigatório.")
    @Min(value = 1, message = "minPlayers deve ser no mínimo 1.")
    public Integer minPlayers;

    @NotNull(message = "maxPlayers é obrigatório.")
    @Min(value = 1, message = "maxPlayers deve ser no mínimo 1.")
    public Integer maxPlayers;

    @NotNull(message = "minPlayTime é obrigatório.")
    @Min(value = 1, message = "minPlayTime deve ser no mínimo 1.")
    public Integer minPlayTime;

    @NotNull(message = "maxPlayTime é obrigatório.")
    @Min(value = 1, message = "maxPlayTime deve ser no mínimo 1.")
    public Integer maxPlayTime;

    @Min(value = 0, message = "ageRating deve ser no mínimo 0.")
    public Integer ageRating;

    @Size(max = 200, message = "A editora deve ter no máximo 200 caracteres.")
    public String publisher;

    public List<@NotBlank(message = "O nome da categoria é obrigatório.") @Size(min = 1, max = 80, message = "O nome da categoria deve ter de 1 a 80 caracteres.") String> categories;
}
