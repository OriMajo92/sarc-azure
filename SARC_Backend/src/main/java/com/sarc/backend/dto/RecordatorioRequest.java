package com.sarc.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record RecordatorioRequest(
        @NotBlank(message = "El canal de notificación es obligatorio") String canal
) {}