package dev.ifrs.meeplehub.collection.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

    @NotBlank(message = "O email é obrigatório.")
    @Email(message = "O email é inválido.")
    public String email;

    @NotBlank(message = "A senha é obrigatória.")
    public String password;
}
