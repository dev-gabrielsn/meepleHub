package dev.ifrs.meeplehub.collection.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UserRequest {

    @NotBlank(message = "O username é obrigatório.")
    @Size(max = 80, message = "O username deve ter no máximo 80 caracteres.")
    public String username;

    @NotBlank(message = "O email é obrigatório.")
    @Email(message = "O email é inválido.")
    @Size(max = 200, message = "O email deve ter no máximo 200 caracteres.")
    public String email;

    @NotBlank(message = "A senha é obrigatória.")
    @Size(max = 72, message = "A senha deve ter no máximo 72 caracteres.")
    public String password;

    public String role;
}
