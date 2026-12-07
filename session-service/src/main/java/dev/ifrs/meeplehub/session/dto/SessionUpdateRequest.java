package dev.ifrs.meeplehub.session.dto;

import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SessionUpdateRequest {

    @NotNull(message = "playedAt é obrigatório.")
    public OffsetDateTime playedAt;

    @NotNull(message = "duration é obrigatório.")
    @Min(value = 0, message = "duration deve ser maior ou igual a zero.")
    public Integer duration;

    @Size(max = 200, message = "location deve ter no máximo 200 caracteres.")
    public String location;

    @Size(max = 2000, message = "notes deve ter no máximo 2000 caracteres.")
    public String notes;
}
