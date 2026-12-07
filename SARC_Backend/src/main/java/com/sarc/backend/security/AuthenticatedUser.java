package com.sarc.backend.security;

import com.sarc.backend.model.Enums;

public record AuthenticatedUser(
        Long id,
        String identificacion,
        String nombre,
        Enums.TipoUsuario tipo
) {}