import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
    cancelarCita as cancelarCitaApi,
    clearAuthToken,
    crearCita,
    enviarRecordatorioCita,
    getAuthToken,
    guardarParteMedico as guardarParteMedicoApi,
    iniciarSesion,
    listarCitas,
    listarEspecialidades,
    listarPartesMedicos,
    listarUsuarios,
    obtenerUsuarioActual,
    registrarUsuario,
    setAuthToken
} from '../services/api';
import { useToast } from './ToastContext';
import { TIPOS_IDENTIFICACION } from '../data/constants';
import { calcularEdad, convertirHoraCitaAMomento, puedeAgendarseLaCita, puedeGenerarParteMedico } from '../utils/helpers';

const AppContext = createContext(null);

const ESTADOS_CITA = {
    PROGRAMADA: 'Confirmada',
    COMPLETADA: 'Terminada',
    CANCELADA: 'Cancelada',
    NOSHOW: 'No asistió'
};

function mapUsuario(usuario) {
    return {
        apiId: usuario.id,
        id: usuario.identificacion,
        nombre: usuario.nombre,
        tipo: usuario.tipo.toLowerCase(),
        fechaNacimiento: usuario.fechaNacimiento || '',
        tipoIdentificacion: usuario.tipoIdentificacion || '',
        regimen: usuario.regimen || '',
        celular: usuario.telefono || '',
        correo: usuario.correo || '',
        especialidadId: usuario.especialidadId,
        especialidad: usuario.especialidad || ''
    };
}

function mapCita(cita) {
    return {
        idCita: cita.id,
        pacienteApiId: cita.pacienteId,
        pacienteId: cita.pacienteIdentificacion,
        pacienteNombre: cita.pacienteNombre,
        tipoIdentificacion: cita.tipoIdentificacion || '',
        medicoApiId: cita.medicoId,
        medicoId: cita.medicoIdentificacion,
        medicoNombre: cita.medicoNombre,
        especialidad: cita.especialidad,
        recepcionistaApiId: cita.recepcionistaId,
        fecha: cita.fecha,
        hora: formatearHora(cita.hora),
        estado: ESTADOS_CITA[cita.estado] || cita.estado,
        celular: cita.telefono || '',
        correo: cita.correo || ''
    };
}

function formatearHora(hora) {
    const coincidencia = hora.match(/^(\d{1,2}):(\d{2})/);
    if (!coincidencia) return hora;
    const hora24 = Number(coincidencia[1]);
    const periodo = hora24 >= 12 ? 'PM' : 'AM';
    const hora12 = hora24 % 12 || 12;
    return `${String(hora12).padStart(2, '0')}:${coincidencia[2]} ${periodo}`;
}

function convertirHoraApi(hora) {
    const coincidencia = hora.match(/^(\d{1,2}):(\d{2})\s*([AP]M)$/i);
    if (!coincidencia) throw new Error('Seleccione una hora válida para la cita.');
    let hora24 = Number(coincidencia[1]) % 12;
    if (coincidencia[3].toUpperCase() === 'PM') hora24 += 12;
    return `${String(hora24).padStart(2, '0')}:${coincidencia[2]}:00`;
}

function mapParte(parte) {
    return {
        citaId: parte.citaId,
        fechaAtencion: parte.fechaAtencion,
        horaAtencion: formatearHora(parte.horaAtencion),
        fechaEmision: parte.fechaEmision,
        diagnostico: parte.diagnostico,
        evolucion: parte.evolucion,
        medicoNombre: parte.medicoNombre,
        medicoId: parte.medicoId,
        medicamentos: parte.medicamentos || []
    };
}

function crearHistorial(partes, citas) {
    const citaPorId = new Map(citas.map(cita => [cita.idCita, cita]));
    return partes.reduce((historiales, parteApi) => {
        const parte = mapParte(parteApi);
        const cita = citaPorId.get(parte.citaId);
        if (cita) {
            historiales[cita.pacienteId] = [...(historiales[cita.pacienteId] || []), parte];
        }
        return historiales;
    }, {});
}

export function AppProvider({ children }) {
    const [usuariosRegistrados, setUsuariosRegistrados] = useState([]);
    const [citasGlobales, setCitasGlobales] = useState([]);
    const [historialesClinicos, setHistorialesClinicos] = useState({});
    const [especialidades, setEspecialidades] = useState([]);
    const [currentUser, setCurrentUser] = useState(null);
    const [cargandoSesion, setCargandoSesion] = useState(true);
    const [welcomeName, setWelcomeName] = useState('');
    const welcomeTimerRef = useRef(null);
    const { showToast } = useToast();

    const limpiarDatosSesion = useCallback(() => {
        clearAuthToken();
        setCurrentUser(null);
        setUsuariosRegistrados([]);
        setCitasGlobales([]);
        setHistorialesClinicos({});
        setWelcomeName('');
        if (welcomeTimerRef.current) {
            window.clearTimeout(welcomeTimerRef.current);
            welcomeTimerRef.current = null;
        }
    }, []);

    const mostrarBienvenida = useCallback(nombre => {
        if (welcomeTimerRef.current) {
            window.clearTimeout(welcomeTimerRef.current);
        }
        setWelcomeName(nombre);
        welcomeTimerRef.current = window.setTimeout(() => {
            setWelcomeName('');
            welcomeTimerRef.current = null;
        }, 3200);
    }, []);

    const cargarDatosAutenticados = useCallback(async () => {
        const [usuariosApi, citasApi, partesApi, especialidadesApi] = await Promise.all([
            listarUsuarios(),
            listarCitas(),
            listarPartesMedicos(),
            listarEspecialidades()
        ]);

        const usuarios = usuariosApi.map(mapUsuario);
        const citas = citasApi.map(mapCita);
        setUsuariosRegistrados(usuarios);
        setCitasGlobales(citas);
        setHistorialesClinicos(crearHistorial(partesApi, citas));
        setEspecialidades(especialidadesApi.map(especialidad => especialidad.nombre));
    }, []);

    useEffect(() => {
        let activo = true;

        async function restaurarSesion() {
            const token = getAuthToken();
            if (!token) {
                if (activo) setCargandoSesion(false);
                return;
            }

            try {
                const usuarioApi = await obtenerUsuarioActual();
                if (!activo) return;
                setCurrentUser(mapUsuario(usuarioApi));
                await cargarDatosAutenticados();
            } catch (error) {
                if (!activo) return;
                limpiarDatosSesion();
                if (error.status !== 401) {
                    showToast(`No se pudo conectar con el API: ${error.message}`, 'danger');
                }
            } finally {
                if (activo) setCargandoSesion(false);
            }
        }

        restaurarSesion();
        return () => {
            activo = false;
            if (welcomeTimerRef.current) {
                window.clearTimeout(welcomeTimerRef.current);
            }
        };
    }, [cargarDatosAutenticados, limpiarDatosSesion, showToast]);

    useEffect(() => {
        const intervalId = window.setInterval(() => {
            const limiteTerminada = Date.now() - 30 * 60 * 1000;
            setCitasGlobales(citas => citas.map(cita => {
                if (cita.estado !== 'Confirmada') return cita;
                const momentoCita = convertirHoraCitaAMomento(cita.fecha, cita.hora);
                return momentoCita && momentoCita.getTime() <= limiteTerminada
                    ? { ...cita, estado: 'Terminada' }
                    : cita;
            }));
        }, 60 * 1000);
        return () => window.clearInterval(intervalId);
    }, []);

    const medicos = useMemo(
        () => usuariosRegistrados.filter(usuario => usuario.tipo === 'medico'),
        [usuariosRegistrados]
    );

    const citasPorFecha = useMemo(
        () => citasGlobales.reduce((agenda, cita) => {
            agenda[cita.fecha] = [...(agenda[cita.fecha] || []), cita];
            return agenda;
        }, {}),
        [citasGlobales]
    );

    async function registrarPaciente({
        nombre,
        id,
        fechaNacimiento = '',
        tipoIdentificacion = '',
        regimen = '',
        password = ''
    }) {
        if (!nombre || !id) {
            showToast('El nombre completo y la identificación son obligatorios.', 'danger');
            return false;
        }
        if (!password || password.length < 6) {
            showToast('La contraseña debe tener al menos 6 caracteres.', 'danger');
            return false;
        }
        if (!fechaNacimiento || !tipoIdentificacion || !regimen) {
            showToast('Para registrar un paciente, debe diligenciar fecha de nacimiento, tipo de documento y régimen.', 'danger');
            return false;
        }

        const edad = calcularEdad(fechaNacimiento);
        if (edad === null || edad < 0) {
            showToast('Ingrese una fecha de nacimiento válida que no sea futura.', 'danger');
            return false;
        }
        if (!TIPOS_IDENTIFICACION.some(tipo => tipo.valor === tipoIdentificacion)) {
            showToast('Seleccione un tipo de documento válido.', 'danger');
            return false;
        }
        if (edad >= 18 && tipoIdentificacion !== 'CEDULA') {
            showToast('Las personas de 18 años o más deben registrarse con cédula.', 'danger');
            return false;
        }

        try {
            await registrarUsuario({
                identificacion: id,
                nombre,
                tipo: 'PACIENTE',
                fechaNacimiento,
                tipoIdentificacion,
                regimen,
                password
            });
            showToast('Registro exitoso. Ahora inicia sesión con tu identificación y contraseña.', 'success');
            return true;
        } catch (error) {
            showToast(error.message, 'danger');
            return false;
        }
    }

    async function login({ identificacion, id, password }) {
        const documento = (identificacion ?? id ?? '').trim();
        if (!documento || !password) {
            showToast('Ingrese su número de identificación y contraseña.', 'danger');
            return null;
        }

        try {
            const auth = await iniciarSesion({ identificacion: documento, password });
            setAuthToken(auth.token);
            const usuario = mapUsuario(auth.usuario);
            setCurrentUser(usuario);
            mostrarBienvenida(usuario.nombre);
            await cargarDatosAutenticados();
            return usuario;
        } catch (error) {
            limpiarDatosSesion();
            showToast(error.message, 'danger');
            return null;
        }
    }

    function logout() {
        limpiarDatosSesion();
        showToast('Sesión cerrada correctamente.', 'success');
    }

    async function agendarCita(datos) {
        if (!puedeAgendarseLaCita(datos.fecha, datos.hora)) {
            showToast('No se puede agendar una cita en una fecha u hora anterior a la actual.', 'danger');
            return false;
        }

        const medico = medicos.find(usuario => usuario.id === datos.medicoId);
        if (!medico || !currentUser?.apiId) {
            showToast('No se encontró el paciente o el médico en el API.', 'danger');
            return false;
        }

        try {
            const citaApi = await crearCita({
                pacienteId: currentUser.apiId,
                medicoId: medico.apiId,
                fecha: datos.fecha,
                hora: convertirHoraApi(datos.hora),
                motivo: datos.especialidad,
                telefono: datos.celular,
                correo: datos.correo
            });
            setCitasGlobales(prev => [...prev, mapCita(citaApi)]);
            showToast('Cita agendada correctamente.', 'success');
            return true;
        } catch (error) {
            showToast(error.message, 'danger');
            return false;
        }
    }

    async function enviarRecordatorio(idCita, canal = 'sms') {
        try {
            const canalApi = canal === 'sms' ? 'whatsapp' : canal;
            const respuesta = await enviarRecordatorioCita(idCita, canalApi);
            if (respuesta.whatsappUrl) {
                window.open(respuesta.whatsappUrl, '_blank', 'noopener,noreferrer');
            }
            showToast(respuesta.mensaje, respuesta.enviado ? 'success' : 'info');
            return respuesta.enviado;
        } catch (error) {
            showToast(error.message, 'danger');
            return false;
        }
    }

    async function cancelarCita(idCita) {
        try {
            const citaApi = await cancelarCitaApi(idCita);
            const citaActualizada = mapCita(citaApi);
            setCitasGlobales(prev => prev.map(cita =>
                cita.idCita === citaActualizada.idCita ? citaActualizada : cita
            ));
            showToast('Cita cancelada correctamente.', 'success');
            return true;
        } catch (error) {
            showToast(error.message, 'danger');
            return false;
        }
    }

    async function guardarParte(citaId, datosParteMedico) {
        const cita = citasGlobales.find(actual => actual.idCita === citaId);
        if (!cita) {
            showToast('La cita no existe en el API.', 'danger');
            return false;
        }
        if (!puedeGenerarParteMedico(cita)) {
            showToast('No se puede crear el parte médico antes de la fecha y hora programada de la cita.', 'danger');
            return false;
        }

        try {
            const parteApi = await guardarParteMedicoApi(citaId, {
                diagnostico: datosParteMedico.diagnostico,
                evolucion: datosParteMedico.evolucion,
                medicamentos: datosParteMedico.medicamentos,
                medicoId: cita.medicoApiId
            });
            const parte = mapParte(parteApi);
            setHistorialesClinicos(prev => ({
                ...prev,
                [cita.pacienteId]: [
                    ...(prev[cita.pacienteId] || []).filter(actual => actual.citaId !== citaId),
                    parte
                ]
            }));
            setCitasGlobales(prev => prev.map(actual =>
                actual.idCita === citaId ? { ...actual, estado: 'Terminada' } : actual
            ));
            showToast('Parte médico guardado correctamente en el HCE.', 'success');
            return true;
        } catch (error) {
            showToast(error.message, 'danger');
            return false;
        }
    }

    function obtenerPacientePorId(pacienteId) {
        return usuariosRegistrados.find(usuario => usuario.id === pacienteId);
    }

    function obtenerAgendaPorFecha(fecha) {
        return citasPorFecha[fecha] || [];
    }

    const value = {
        usuariosRegistrados,
        medicos,
        especialidades,
        citasGlobales,
        citasPorFecha,
        historialesClinicos,
        currentUser,
        cargandoSesion,
        welcomeName,
        registrarPaciente,
        login,
        logout,
        agendarCita,
        enviarRecordatorio,
        cancelarCita,
        guardarParteMedico: guardarParte,
        obtenerPacientePorId,
        obtenerAgendaPorFecha
    };

    return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp() {
    const ctx = useContext(AppContext);
    if (!ctx) throw new Error('useApp debe usarse dentro de un AppProvider');
    return ctx;
}