package com.sarc.backend.service;

import com.sarc.backend.dto.CitaRequest;
import com.sarc.backend.dto.CitaResponse;
import com.sarc.backend.dto.RecordatorioRequest;
import com.sarc.backend.dto.RecordatorioResponse;
import com.sarc.backend.model.Cita;
import com.sarc.backend.model.Enums;
import com.sarc.backend.model.Usuario;
import com.sarc.backend.repo.CitaRepository;
import com.sarc.backend.security.AuthenticatedUser;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CitaService {
    private final CitaRepository citas;
    private final UsuarioService usuarios;
    private final NotificationService notificaciones;

    public CitaService(
            CitaRepository citas,
            UsuarioService usuarios,
            NotificationService notificaciones
    ) {
        this.citas = citas;
        this.usuarios = usuarios;
        this.notificaciones = notificaciones;
    }

    @Transactional
    public CitaResponse crear(CitaRequest solicitud, AuthenticatedUser authUser) {
        Long pacienteId = Objects.requireNonNull(solicitud.pacienteId(), "pacienteId es obligatorio");
        Long medicoId = Objects.requireNonNull(solicitud.medicoId(), "medicoId es obligatorio");

        if (authUser != null
                && authUser.tipo() == Enums.TipoUsuario.PACIENTE
                && !Objects.equals(authUser.id(), pacienteId)) {
            throw new BusinessException("Un paciente solo puede agendar citas para sí mismo");
        }

        if (solicitud.fecha().atTime(solicitud.hora()).isBefore(LocalDateTime.now())) {
            throw new BusinessException("No se puede agendar una cita pasada");
        }

        Usuario paciente = usuarios.get(pacienteId);
        if (paciente.getTipo() != Enums.TipoUsuario.PACIENTE) {
            throw new BusinessException("El usuario seleccionado no es paciente");
        }

        Usuario medico = usuarios.get(medicoId);
        if (medico.getTipo() != Enums.TipoUsuario.MEDICO) {
            throw new BusinessException("El usuario seleccionado no es médico");
        }
        if (citas.existsByMedicoIdAndFechaAndHoraAndEstadoNot(
                medico.getId(), solicitud.fecha(), solicitud.hora(), Enums.EstadoCita.CANCELADA)) {
            throw new BusinessException("El médico ya tiene una cita activa en ese horario");
        }

        Cita cita = new Cita();
        cita.setPaciente(paciente);
        cita.setMedico(medico);

        Long recepcionistaId = solicitud.recepcionistaId();
        if (recepcionistaId == null
                && authUser != null
                && authUser.tipo() == Enums.TipoUsuario.RECEPCIONISTA) {
            recepcionistaId = authUser.id();
        }
        if (recepcionistaId != null) {
            Usuario recepcionista = usuarios.get(recepcionistaId);
            if (recepcionista.getTipo() != Enums.TipoUsuario.RECEPCIONISTA) {
                throw new BusinessException("El usuario seleccionado no es recepcionista");
            }
            cita.setRecepcionista(recepcionista);
        }

        cita.setFecha(solicitud.fecha());
        cita.setHora(solicitud.hora());
        cita.setMotivo(solicitud.motivo());
        cita.setTelefonoContacto(solicitud.telefono());
        cita.setCorreoContacto(solicitud.correo());
        Cita citaGuardada = citas.save(cita);
        notificaciones.enviarConfirmacionCorreo(citaGuardada);
        return CitaResponse.from(citaGuardada);
    }

    @Transactional
    public CitaResponse cancelar(@NonNull Long id, AuthenticatedUser authUser) {
        Cita cita = get(id);

        if (authUser != null
                && authUser.tipo() == Enums.TipoUsuario.PACIENTE
                && !Objects.equals(cita.getPaciente().getId(), authUser.id())) {
            throw new BusinessException("Solo puede cancelar sus propias citas");
        }

        if (cita.getEstado() == Enums.EstadoCita.COMPLETADA) {
            throw new BusinessException("No se puede cancelar una cita que ya fue completada");
        }

        if (cita.getEstado() != Enums.EstadoCita.CANCELADA) {
            cita.setEstado(Enums.EstadoCita.CANCELADA);
            citas.save(cita);
            notificaciones.enviarCancelacionCorreo(cita);
        }
        return CitaResponse.from(cita);
    }

    @Transactional(readOnly = true)
    public RecordatorioResponse enviarRecordatorio(@NonNull Long id, RecordatorioRequest solicitud) {
        Cita cita = get(id);
        if (cita.getEstado() != Enums.EstadoCita.PROGRAMADA) {
            throw new BusinessException("Solo se pueden enviar recordatorios para citas activas");
        }

        String canal = solicitud.canal().trim().toLowerCase(Locale.ROOT);
        if ("correo".equals(canal) || "email".equals(canal)) {
            return notificaciones.enviarRecordatorioCorreo(cita);
        }
        if ("sms".equals(canal) || "whatsapp".equals(canal)) {
            return notificaciones.generarRecordatorioWhatsApp(cita);
        }
        throw new BusinessException("Canal de recordatorio no soportado. Use 'correo' o 'whatsapp'");
    }

    @Transactional(readOnly = true)
    public Cita get(@NonNull Long id) {
        return citas.findById(id).orElseThrow(() -> new BusinessException("Cita no existe"));
    }

    @Transactional(readOnly = true)
    public List<CitaResponse> all() {
        return citas.findAll().stream().map(CitaResponse::from).toList();
    }
}