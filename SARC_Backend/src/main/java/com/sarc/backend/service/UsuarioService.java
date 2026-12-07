package com.sarc.backend.service;

import com.sarc.backend.dto.AuthResponse;
import com.sarc.backend.dto.LoginRequest;
import com.sarc.backend.dto.UsuarioRequest;
import com.sarc.backend.dto.UsuarioResponse;
import com.sarc.backend.model.Enums;
import com.sarc.backend.model.Especialidad;
import com.sarc.backend.model.Usuario;
import com.sarc.backend.repo.EspecialidadRepository;
import com.sarc.backend.repo.UsuarioRepository;
import com.sarc.backend.security.JwtService;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final EspecialidadRepository especialidades;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UsuarioService(
            UsuarioRepository usuarios,
            EspecialidadRepository especialidades,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.usuarios = usuarios;
        this.especialidades = especialidades;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public UsuarioResponse crear(UsuarioRequest solicitud) {
        String identificacion = solicitud.identificacion().trim();
        String nombre = solicitud.nombre().trim();

        if (solicitud.tipo() != Enums.TipoUsuario.PACIENTE && !esRecepcionistaAutenticado()) {
            throw new BusinessException("Solo un recepcionista autenticado puede registrar médicos o recepcionistas");
        }

        if (usuarios.existsByIdentificacion(identificacion)) {
            throw new BusinessException("La identificación ya está registrada");
        }

        if (solicitud.tipo() == Enums.TipoUsuario.PACIENTE) {
            validarDatosPaciente(solicitud);
        }

        Usuario usuario = new Usuario();
        usuario.setIdentificacion(identificacion);
        usuario.setNombre(nombre);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        usuario.setTipo(solicitud.tipo());
        usuario.setFechaNacimiento(solicitud.fechaNacimiento());
        usuario.setTipoIdentificacion(solicitud.tipoIdentificacion());
        usuario.setRegimen(solicitud.regimen());
        usuario.setTelefono(solicitud.telefono());
        usuario.setCorreo(solicitud.correo());

        Long especialidadId = solicitud.especialidadId();
        if (especialidadId != null) {
            Especialidad especialidad = especialidades.findById(especialidadId)
                    .orElseThrow(() -> new BusinessException("Especialidad no existe"));
            usuario.setEspecialidad(especialidad);
        }

        return UsuarioResponse.from(usuarios.save(usuario));
    }

    private boolean esRecepcionistaAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_RECEPCIONISTA".equals(a.getAuthority()));
    }

    private void validarDatosPaciente(UsuarioRequest solicitud) {
        if (solicitud.fechaNacimiento() == null
                || solicitud.tipoIdentificacion() == null
                || solicitud.regimen() == null
                || solicitud.regimen().isBlank()) {
            throw new BusinessException("Fecha de nacimiento, tipo de documento y régimen son obligatorios");
        }
        if (solicitud.fechaNacimiento().isAfter(LocalDate.now())) {
            throw new BusinessException("La fecha de nacimiento no puede ser futura");
        }
        if (!List.of("REGISTRO_CIVIL", "TARJETA_IDENTIDAD", "CEDULA").contains(solicitud.tipoIdentificacion())) {
            throw new BusinessException("Tipo de documento inválido");
        }
        int edad = Period.between(solicitud.fechaNacimiento(), LocalDate.now()).getYears();
        if (edad >= 18 && !"CEDULA".equals(solicitud.tipoIdentificacion())) {
            throw new BusinessException("Las personas de 18 años o más deben registrarse con cédula");
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest solicitud) {
        Usuario usuario = usuarios.findByIdentificacion(solicitud.identificacion().trim())
                .orElseThrow(() -> new BusinessException("Identificación o contraseña incorrectas"));

        if (usuario.getEstado() != null && usuario.getEstado() != Enums.EstadoUsuario.ACTIVO) {
            throw new BusinessException("El usuario no se encuentra activo");
        }

        if (usuario.getPasswordHash() == null
                || !passwordEncoder.matches(solicitud.password(), usuario.getPasswordHash())) {
            throw new BusinessException("Identificación o contraseña incorrectas");
        }

        String token = jwtService.generarToken(usuario);
        return AuthResponse.of(token, UsuarioResponse.from(usuario));
    }

    @Transactional(readOnly = true)
    public UsuarioResponse perfil(@NonNull Long id) {
        return UsuarioResponse.from(get(id));
    }

    @Transactional(readOnly = true)
    public Usuario get(@NonNull Long id) {
        return usuarios.findById(id).orElseThrow(() -> new BusinessException("Usuario no existe"));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> all(Enums.TipoUsuario tipo) {
        List<Usuario> resultado = tipo == null ? usuarios.findAll() : usuarios.findAllByTipo(tipo);
        return resultado.stream().map(UsuarioResponse::from).toList();
    }
}