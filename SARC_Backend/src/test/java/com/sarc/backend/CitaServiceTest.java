package com.sarc.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sarc.backend.dto.CitaRequest;
import com.sarc.backend.dto.RecordatorioRequest;
import com.sarc.backend.dto.RecordatorioResponse;
import com.sarc.backend.model.Cita;
import com.sarc.backend.model.Enums;
import com.sarc.backend.model.Usuario;
import com.sarc.backend.repo.CitaRepository;
import com.sarc.backend.security.AuthenticatedUser;
import com.sarc.backend.service.BusinessException;
import com.sarc.backend.service.CitaService;
import com.sarc.backend.service.NotificationService;
import com.sarc.backend.service.UsuarioService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

class CitaServiceTest {

    @Mock
    CitaRepository repo;

    @Mock
    UsuarioService users;

    @Mock
    NotificationService notificaciones;

    CitaService service;

    @BeforeEach
    void init() {
        MockitoAnnotations.openMocks(this);
        service = new CitaService(repo, users, notificaciones);
    }

    @Test
    void rechazaPasado() {
        var solicitud = new CitaRequest(1L, 2L, null, LocalDate.now().minusDays(1), LocalTime.NOON, "");
        assertThrows(BusinessException.class, () -> service.crear(solicitud, null));
    }

    @Test
    void evitaDobleReserva() {
        Usuario paciente = crearUsuario(1L, "1001", "Paciente Demo", Enums.TipoUsuario.PACIENTE);
        Usuario medico = crearUsuario(2L, "2002", "Dr. Demo", Enums.TipoUsuario.MEDICO);

        when(users.get(1L)).thenReturn(paciente);
        when(users.get(2L)).thenReturn(medico);
        when(repo.existsByMedicoIdAndFechaAndHoraAndEstadoNot(
                eq(2L), any(), any(), eq(Enums.EstadoCita.CANCELADA)))
                .thenReturn(true);

        var solicitud = new CitaRequest(1L, 2L, null, LocalDate.now().plusDays(1), LocalTime.NOON, "");
        assertThrows(BusinessException.class, () -> service.crear(solicitud, null));
    }

    @Test
    void pacienteNoPuedeCancelarCitaAjena() {
        Cita cita = crearCitaActiva(10L, 1L, 2L);
        when(repo.findById(10L)).thenReturn(Optional.of(cita));

        var otroPaciente = new AuthenticatedUser(99L, "9999", "Otro Paciente", Enums.TipoUsuario.PACIENTE);
        assertThrows(BusinessException.class, () -> service.cancelar(10L, otroPaciente));
    }

    @Test
    void pacienteCancelaSuPropiaCitaYDisparaAviso() {
        Cita cita = crearCitaActiva(10L, 1L, 2L);
        when(repo.findById(10L)).thenReturn(Optional.of(cita));
        when(repo.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        var dueno = new AuthenticatedUser(1L, "1001", "Paciente Demo", Enums.TipoUsuario.PACIENTE);
        var respuesta = service.cancelar(10L, dueno);

        assertEquals("CANCELADA", respuesta.estado());
        verify(notificaciones).enviarCancelacionCorreo(cita);
    }

    @Test
    void recordatorioWhatsAppEnCitaActiva() {
        Cita cita = crearCitaActiva(10L, 1L, 2L);
        when(repo.findById(10L)).thenReturn(Optional.of(cita));
        when(notificaciones.generarRecordatorioWhatsApp(cita)).thenReturn(
                new RecordatorioResponse(true, "whatsapp", "3001112233", "Enlace generado", "https://wa.me/573001112233")
        );

        var respuesta = service.enviarRecordatorio(10L, new RecordatorioRequest("whatsapp"));

        assertEquals("whatsapp", respuesta.canal());
        verify(notificaciones).generarRecordatorioWhatsApp(cita);
    }

    private Usuario crearUsuario(Long id, String identificacion, String nombre, Enums.TipoUsuario tipo) {
        Usuario u = new Usuario();
        ReflectionTestUtils.setField(u, "id", id);
        u.setIdentificacion(identificacion);
        u.setNombre(nombre);
        u.setTipo(tipo);
        return u;
    }

    private Cita crearCitaActiva(Long citaId, Long pacienteId, Long medicoId) {
        Cita cita = new Cita();
        ReflectionTestUtils.setField(cita, "id", citaId);
        cita.setPaciente(crearUsuario(pacienteId, "1001", "Paciente Demo", Enums.TipoUsuario.PACIENTE));
        cita.setMedico(crearUsuario(medicoId, "2002", "Dr. Demo", Enums.TipoUsuario.MEDICO));
        cita.setFecha(LocalDate.now().plusDays(2));
        cita.setHora(LocalTime.of(9, 0));
        cita.setEstado(Enums.EstadoCita.PROGRAMADA);
        return cita;
    }
}