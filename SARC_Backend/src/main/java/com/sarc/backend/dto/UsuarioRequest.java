package com.sarc.backend.dto;

import com.sarc.backend.model.Enums;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UsuarioRequest(
        @NotBlank(message = "La identificación es obligatoria") String identificacion,
        @NotBlank(message = "El nombre es obligatorio") String nombre,
        @NotNull(message = "El tipo de usuario es obligatorio") Enums.TipoUsuario tipo,
        LocalDate fechaNacimiento,
        String tipoIdentificacion,
        String regimen,
        String telefono,
        @Email(message = "El correo no tiene un formato válido") String correo,
        Long especialidadId,
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
        String password
) {}