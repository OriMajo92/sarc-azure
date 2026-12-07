package com.sarc.backend.dto;

public record AuthResponse(
        String token,
        String tokenType,
        UsuarioResponse usuario
) {
    public static AuthResponse of(String token, UsuarioResponse usuario) {
        return new AuthResponse(token, "Bearer", usuario);
    }
}