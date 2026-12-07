const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api').replace(/\/+$/, '');
const TOKEN_STORAGE_KEY = 'sarc_auth_token';

export function getAuthToken() {
    try {
        return localStorage.getItem(TOKEN_STORAGE_KEY);
    } catch {
        return null;
    }
}

export function setAuthToken(token) {
    try {
        if (token) {
            localStorage.setItem(TOKEN_STORAGE_KEY, token);
        } else {
            localStorage.removeItem(TOKEN_STORAGE_KEY);
        }
    } catch {
        // Ignorar errores de almacenamiento en navegadores con políticas estrictas
    }
}

export function clearAuthToken() {
    setAuthToken(null);
}

async function solicitar(ruta, opciones = {}) {
    const { skipAuth = false, headers = {}, ...restOpciones } = opciones;
    const token = skipAuth ? null : getAuthToken();

    const respuesta = await fetch(`${API_BASE_URL}${ruta}`, {
        ...restOpciones,
        headers: {
            ...(restOpciones.body ? { 'Content-Type': 'application/json' } : {}),
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
            ...headers
        }
    });

    const texto = await respuesta.text();
    let contenido = null;
    if (texto) {
        try {
            contenido = JSON.parse(texto);
        } catch {
            throw new Error('El API devolvió una respuesta que no es JSON válido.');
        }
    }

    if (!respuesta.ok) {
        const mensaje = contenido?.error || `Error del servidor (${respuesta.status}).`;
        const error = new Error(mensaje);
        error.status = respuesta.status;
        throw error;
    }

    return contenido;
}

function enviarJson(metodo, datos, extra = {}) {
    return {
        method: metodo,
        body: JSON.stringify(datos),
        ...extra
    };
}

export const listarUsuarios = () => solicitar('/usuarios');
export const obtenerUsuarioActual = () => solicitar('/usuarios/me');
export const registrarUsuario = datos => solicitar('/usuarios', enviarJson('POST', datos));
export const iniciarSesion = datos => solicitar('/usuarios/login', enviarJson('POST', datos, { skipAuth: true }));
export const listarCitas = () => solicitar('/citas');
export const crearCita = datos => solicitar('/citas', enviarJson('POST', datos));
export const cancelarCita = id => solicitar(`/citas/${id}/cancelar`, { method: 'PUT' });
export const enviarRecordatorioCita = (id, canal) =>
    solicitar(`/citas/${id}/recordatorio`, enviarJson('POST', { canal }));
export const listarPartesMedicos = () => solicitar('/partes-medicos');
export const guardarParteMedico = (citaId, datos) =>
    solicitar(`/partes-medicos/${citaId}`, enviarJson('PUT', datos));
export const listarEspecialidades = () => solicitar('/especialidades', { skipAuth: true });