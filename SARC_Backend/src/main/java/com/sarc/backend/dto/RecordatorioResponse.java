package com.sarc.backend.dto;

public record RecordatorioResponse(
        boolean enviado,
        String canal,
        String destinatario,
        String mensaje,
        String whatsappUrl
) {}