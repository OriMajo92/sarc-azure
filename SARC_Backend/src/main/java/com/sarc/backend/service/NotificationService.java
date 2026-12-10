package com.sarc.backend.service;

import com.sarc.backend.dto.RecordatorioResponse;
import com.sarc.backend.model.Cita;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.US);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean mailEnabled;
    private final String mailFrom;

    public NotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${spring.mail.username:}") String mailFrom
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailEnabled = mailEnabled;
        this.mailFrom = mailFrom;
    }

    public RecordatorioResponse enviarRecordatorioCorreo(Cita cita) {
        String destinatario = obtenerCorreoDestino(cita);
        if (destinatario == null || destinatario.isBlank()) {
            throw new BusinessException("La cita no tiene un correo electrónico registrado");
        }

        if (!mailEnabled) {
            return new RecordatorioResponse(
                    false,
                    "correo",
                    destinatario,
                    "El envío de correos está desactivado (MAIL_ENABLED=false). Actívalo en .env para enviar correos reales.",
                    null
            );
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || mailFrom == null || mailFrom.isBlank()) {
            throw new BusinessException("El servidor SMTP no está configurado correctamente en las variables de entorno");
        }

        String especialidad = obtenerEspecialidad(cita);
        String fecha = cita.getFecha().format(FORMATO_FECHA);
        String hora = cita.getHora().format(FORMATO_HORA);

        SimpleMailMessage correo = new SimpleMailMessage();
        correo.setFrom(mailFrom);
        correo.setTo(destinatario);
        correo.setSubject("Recordatorio de Cita Médica - SARC");
        correo.setText(String.format(
                "Hola %s,%n%n"
                        + "Te recordamos tu cita médica programada en P&G Servicios Médicos:%n%n"
                        + "- Especialidad: %s%n"
                        + "- Médico: %s%n"
                        + "- Fecha: %s%n"
                        + "- Hora: %s%n%n"
                        + "Por favor preséntate 15 minutos antes con tu documento de identidad.%n%n"
                        + "Atentamente,%nEquipo SARC",
                cita.getPaciente().getNombre(),
                especialidad,
                cita.getMedico().getNombre(),
                fecha,
                hora
        ));

        try {
            mailSender.send(correo);
            return new RecordatorioResponse(
                    true,
                    "correo",
                    destinatario,
                    "Recordatorio enviado por correo a " + destinatario,
                    null
            );
        } catch (MailException ex) {
            log.warn("Error enviando recordatorio SMTP a {}: {}", destinatario, ex.getMessage());
            throw new BusinessException("No se pudo enviar el correo de recordatorio. Verifica las credenciales SMTP.");
        }
    }

    public RecordatorioResponse generarRecordatorioWhatsApp(Cita cita) {
        String telefono = obtenerTelefonoDestino(cita);
        if (telefono == null || telefono.isBlank()) {
            throw new BusinessException("La cita no tiene un número celular registrado");
        }

        String digitos = telefono.replaceAll("\\D", "");
        if (digitos.length() < 7) {
            throw new BusinessException("El número celular registrado no es válido para WhatsApp");
        }
        String numeroInternacional = digitos.length() == 10 ? "57" + digitos : digitos;

        String especialidad = obtenerEspecialidad(cita);
        String fecha = cita.getFecha().format(FORMATO_FECHA);
        String hora = cita.getHora().format(FORMATO_HORA);

        String texto = String.format(
                "Hola %s, te recordamos tu cita médica en P&G Servicios Médicos: %s con %s el %s a las %s. "
                        + "Por favor llega 15 minutos antes.",
                cita.getPaciente().getNombre(),
                especialidad,
                cita.getMedico().getNombre(),
                fecha,
                hora
        );

        String textoCodificado = URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
        String url = "https://wa.me/" + numeroInternacional + "?text=" + textoCodificado;

        return new RecordatorioResponse(
                true,
                "whatsapp",
                telefono,
                "Enlace de recordatorio por WhatsApp generado para " + telefono,
                url
        );
    }

    public boolean enviarCancelacionCorreo(Cita cita) {
        if (!mailEnabled) {
            return false;
        }

        String destinatario = obtenerCorreoDestino(cita);
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (destinatario == null || destinatario.isBlank()
                || mailSender == null || mailFrom == null || mailFrom.isBlank()) {
            return false;
        }

        String especialidad = obtenerEspecialidad(cita);
        String fecha = cita.getFecha().format(FORMATO_FECHA);
        String hora = cita.getHora().format(FORMATO_HORA);

        SimpleMailMessage correo = new SimpleMailMessage();
        correo.setFrom(mailFrom);
        correo.setTo(destinatario);
        correo.setSubject("Cancelación de Cita Médica - SARC");
        correo.setText(String.format(
                "Hola %s,%n%n"
                        + "Te informamos que tu cita médica ha sido cancelada:%n%n"
                        + "- Especialidad: %s%n"
                        + "- Médico: %s%n"
                        + "- Fecha: %s%n"
                        + "- Hora: %s%n%n"
                        + "Si deseas reprogramarla, ingresa nuevamente a SARC.%n%n"
                        + "Atentamente,%nEquipo SARC",
                cita.getPaciente().getNombre(),
                especialidad,
                cita.getMedico().getNombre(),
                fecha,
                hora
        ));

        try {
            mailSender.send(correo);
            return true;
        } catch (MailException ex) {
            log.warn("No se pudo enviar aviso de cancelación a {}: {}", destinatario, ex.getMessage());
            return false;
        }
    }

    public boolean enviarConfirmacionCorreo(Cita cita) {
        if (!mailEnabled) {
            return false;
        }

        String destinatario = obtenerCorreoDestino(cita);
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (destinatario == null || destinatario.isBlank()
                || mailSender == null || mailFrom == null || mailFrom.isBlank()) {
            return false;
        }

        String especialidad = obtenerEspecialidad(cita);
        String fecha = cita.getFecha().format(FORMATO_FECHA);
        String hora = cita.getHora().format(FORMATO_HORA);

        SimpleMailMessage correo = new SimpleMailMessage();
        correo.setFrom(mailFrom);
        correo.setTo(destinatario);
        correo.setSubject("Confirmación de Cita Médica - SARC");
        correo.setText(String.format(
                "Hola %s,%n%n"
                        + "Tu cita médica ha sido agendada correctamente en P&G Servicios Médicos:%n%n"
                        + "- Especialidad: %s%n"
                        + "- Médico: %s%n"
                        + "- Fecha: %s%n"
                        + "- Hora: %s%n%n"
                        + "Por favor preséntate 15 minutos antes con tu documento de identidad.%n%n"
                        + "Atentamente,%nEquipo SARC",
                cita.getPaciente().getNombre(),
                especialidad,
                cita.getMedico().getNombre(),
                fecha,
                hora
        ));

        try {
            mailSender.send(correo);
            return true;
        } catch (MailException ex) {
            log.warn("No se pudo enviar confirmación de cita a {}: {}", destinatario, ex.getMessage());
            return false;
        }
    }

    private String obtenerCorreoDestino(Cita cita) {
        if (cita.getCorreoContacto() != null && !cita.getCorreoContacto().isBlank()) {
            return cita.getCorreoContacto().trim();
        }
        return cita.getPaciente().getCorreo();
    }

    private String obtenerTelefonoDestino(Cita cita) {
        if (cita.getTelefonoContacto() != null && !cita.getTelefonoContacto().isBlank()) {
            return cita.getTelefonoContacto().trim();
        }
        return cita.getPaciente().getTelefono();
    }

    private String obtenerEspecialidad(Cita cita) {
        if (cita.getMedico() != null && cita.getMedico().getEspecialidad() != null) {
            return cita.getMedico().getEspecialidad().getNombre();
        }
        return cita.getMotivo() != null && !cita.getMotivo().isBlank() ? cita.getMotivo() : "Consulta médica";
    }
}