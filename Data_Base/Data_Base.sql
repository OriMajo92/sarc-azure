-- ============================================================
-- BASE DE DATOS: Proyecto SARC
-- Alineada 100% con Spring Boot 3.3 / Hibernate 6 (JPA)
-- ============================================================

CREATE DATABASE IF NOT EXISTS proyecto_sarc_api
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE proyecto_sarc_api;

SET NAMES utf8mb4;

-- ============================================================
-- 1. ESPECIALIDADES MÉDICAS (Especialidad.java)
-- ============================================================
CREATE TABLE IF NOT EXISTS especialidades (
    id_especialidad BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre_especialidad VARCHAR(100) NOT NULL UNIQUE,
    descripcion VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 2. USUARIOS DEL SISTEMA (Usuario.java)
-- ============================================================
CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    identificacion VARCHAR(50) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    password_hash VARCHAR(255) NULL,
    tipo ENUM('PACIENTE', 'MEDICO', 'RECEPCIONISTA') NOT NULL,
    estado ENUM('ACTIVO', 'INACTIVO', 'VACACIONES') DEFAULT 'ACTIVO',
    fecha_nacimiento DATE NULL,
    tipo_identificacion VARCHAR(50) NULL,
    regimen VARCHAR(50) NULL,
    genero ENUM('MASCULINO', 'FEMENINO', 'OTRO', 'PREFIERE_NO_DECIR') NULL,
    telefono VARCHAR(30) NULL,
    correo VARCHAR(150) NULL,
    direccion VARCHAR(255) NULL,
    ciudad VARCHAR(100) NULL,
    especialidad_id_especialidad BIGINT NULL,
    turno ENUM('MANANA', 'TARDE', 'NOCHE', 'ROTATIVO') NULL,

    CONSTRAINT uk_usuario_identificacion UNIQUE (identificacion),
    CONSTRAINT fk_usuarios_especialidad FOREIGN KEY (especialidad_id_especialidad)
        REFERENCES especialidades(id_especialidad)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_usuarios_tipo ON usuarios(tipo);
CREATE INDEX idx_usuarios_correo ON usuarios(correo);

-- ============================================================
-- 3. CITAS MÉDICAS (Cita.java)
-- ============================================================
CREATE TABLE IF NOT EXISTS citas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paciente_id BIGINT NOT NULL,
    medico_id BIGINT NOT NULL,
    recepcionista_id BIGINT NULL,
    fecha DATE NOT NULL,
    hora TIME(6) NOT NULL,
    motivo VARCHAR(255) NULL,
    observaciones VARCHAR(255) NULL,
    telefono_contacto VARCHAR(30) NULL,
    correo_contacto VARCHAR(150) NULL,
    estado ENUM('PROGRAMADA', 'COMPLETADA', 'CANCELADA', 'NOSHOW') DEFAULT 'PROGRAMADA',

    CONSTRAINT fk_citas_paciente FOREIGN KEY (paciente_id)
        REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_citas_medico FOREIGN KEY (medico_id)
        REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_citas_recepcionista FOREIGN KEY (recepcionista_id)
        REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_citas_fecha ON citas(fecha, hora);
CREATE INDEX idx_citas_medico ON citas(medico_id, fecha);
CREATE INDEX idx_citas_paciente ON citas(paciente_id, fecha);

-- ============================================================
-- 4. PARTES MÉDICOS / HCE (ParteMedico.java)
-- ============================================================
CREATE TABLE IF NOT EXISTS partes_medicos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cita_id BIGINT NOT NULL,
    medico_id BIGINT NOT NULL,
    diagnostico TEXT NULL,
    tratamiento TEXT NULL,
    observaciones TEXT NULL,
    emitido_en DATETIME(6) NULL,

    CONSTRAINT uk_parte_cita UNIQUE (cita_id),
    CONSTRAINT fk_partes_cita FOREIGN KEY (cita_id)
        REFERENCES citas(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_partes_medico FOREIGN KEY (medico_id)
        REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 5. MEDICAMENTOS FORMULADOS (Medicamento.java)
-- ============================================================
CREATE TABLE IF NOT EXISTS parte_medicamentos (
    parte_id BIGINT NOT NULL,
    posicion INT NOT NULL,
    nombre VARCHAR(255) NULL,
    cantidad VARCHAR(255) NULL,

    PRIMARY KEY (parte_id, posicion),
    CONSTRAINT fk_medicamentos_parte FOREIGN KEY (parte_id)
        REFERENCES partes_medicos(id) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 6. ESPECIALIDADES INICIALES
-- (Los usuarios demo con hash BCrypt los crea DemoDataInitializer)
-- ============================================================
INSERT INTO especialidades (nombre_especialidad, descripcion) VALUES
('Medicina General', 'Atención primaria de salud y diagnóstico general.'),
('Cirugía General', 'Procedimientos quirúrgicos y valoración preoperatoria.'),
('Pediatría', 'Atención médica infantil y del adolescente.'),
('Odontología', 'Salud bucal y tratamiento dental.'),
('Neurocirugía', 'Atención especializada del sistema nervioso.')
ON DUPLICATE KEY UPDATE descripcion = VALUES(descripcion);

-- ============================================================
-- 7. VISTA DE CONSULTA RÁPIDA DE CITAS
-- ============================================================
CREATE OR REPLACE VIEW vista_citas_resumen AS
SELECT
    c.id AS id_cita,
    c.fecha,
    c.hora,
    c.estado,
    p.nombre AS paciente_nombre,
    p.identificacion AS paciente_cedula,
    m.nombre AS medico_nombre,
    e.nombre_especialidad AS especialidad
FROM citas c
INNER JOIN usuarios p ON c.paciente_id = p.id
INNER JOIN usuarios m ON c.medico_id = m.id
LEFT JOIN especialidades e ON m.especialidad_id_especialidad = e.id_especialidad;