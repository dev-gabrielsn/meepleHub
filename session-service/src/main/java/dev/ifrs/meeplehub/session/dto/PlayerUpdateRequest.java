package dev.ifrs.meeplehub.session.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PlayerUpdateRequest {

    public Integer score;

    @Min(value = 1, message = "position deve ser no mínimo 1.")
    public Integer position;

    @NotNull(message = "winner é obrigatório.")
    public Boolean winner;
}
