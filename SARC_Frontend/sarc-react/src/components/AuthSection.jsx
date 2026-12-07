import { useState } from 'react';
import { useApp } from '../context/AppContext';
import { TIPOS_IDENTIFICACION } from '../data/constants';
import { calcularEdad } from '../utils/helpers';

const initialRegData = {
    nombre: '',
    id: '',
    fechaNacimiento: '',
    tipoIdentificacion: '',
    regimen: '',
    password: ''
};

export default function AuthSection() {
    const [tab, setTab] = useState('login');
    const [showLoginPassword, setShowLoginPassword] = useState(false);
    const [showRegPassword, setShowRegPassword] = useState(false);
    const [enviando, setEnviando] = useState(false);
    const { login, registrarPaciente } = useApp();

    const [loginData, setLoginData] = useState({ identificacion: '', password: '' });
    const [regData, setRegData] = useState(initialRegData);

    const edadRegistro = calcularEdad(regData.fechaNacimiento);
    const tiposDocumentoDisponibles = edadRegistro !== null && edadRegistro >= 18
        ? TIPOS_IDENTIFICACION.filter(tipo => tipo.valor === 'CEDULA')
        : TIPOS_IDENTIFICACION;

    async function handleLogin(e) {
        e.preventDefault();
        setEnviando(true);
        try {
            await login({
                identificacion: loginData.identificacion.trim(),
                password: loginData.password
            });
        } finally {
            setEnviando(false);
        }
    }

    async function handleRegister(e) {
        e.preventDefault();
        setEnviando(true);
        try {
            const ok = await registrarPaciente({
                nombre: regData.nombre.trim(),
                id: regData.id.trim(),
                fechaNacimiento: regData.fechaNacimiento,
                tipoIdentificacion: regData.tipoIdentificacion,
                regimen: regData.regimen,
                password: regData.password
            });

            if (ok) {
                setLoginData({ identificacion: regData.id.trim(), password: '' });
                setRegData(initialRegData);
                setTab('login');
            }
        } finally {
            setEnviando(false);
        }
    }

    function renderToggleIcon(visible) {
        return visible ? (
            <>
                <svg viewBox="0 0 24 24" aria-hidden="true">
                    <path d="M3 3l18 18M10.6 10.6a2 2 0 0 0 2.8 2.8M9.9 5.2A10.8 10.8 0 0 1 12 5c5.2 0 8.7 4.2 9.8 7-.4 1-1.2 2.2-2.3 3.3M6.2 6.2C4.6 7.4 3.2 9.2 2.2 12c1.1 2.8 4.6 7 9.8 7 1.1 0 2.1-.2 3-.5" />
                </svg>
                <span>Ocultar</span>
            </>
        ) : (
            <>
                <svg viewBox="0 0 24 24" aria-hidden="true">
                    <path d="M2.2 12C3.3 9.2 6.8 5 12 5s8.7 4.2 9.8 7c-1.1 2.8-4.6 7-9.8 7s-8.7-4.2-9.8-7Z" />
                    <circle cx="12" cy="12" r="2.5" />
                </svg>
                <span>Mostrar</span>
            </>
        );
    }

    return (
        <section id="auth-section" className={`glass-card${tab === 'register' ? ' registration-open' : ''}`}>
            <div className="tabs">
                <button
                    className={`tab-btn${tab === 'login' ? ' active' : ''}`}
                    onClick={() => setTab('login')}
                    type="button"
                >
                    Iniciar Sesión
                </button>
                <button
                    className={`tab-btn${tab === 'register' ? ' active' : ''}`}
                    onClick={() => setTab('register')}
                    type="button"
                >
                    Registrarse
                </button>
            </div>

            <form className={`auth-form${tab === 'login' ? ' active' : ''}`} onSubmit={handleLogin}>
                <h3>Ingreso al Sistema</h3>
                <div className="form-group">
                    <label htmlFor="login-id">Número de Identificación</label>
                    <input
                        type="text"
                        id="login-id"
                        required
                        autoComplete="username"
                        placeholder="Ej: 1000000001"
                        value={loginData.identificacion}
                        onChange={e => setLoginData({ ...loginData, identificacion: e.target.value })}
                    />
                </div>
                <div className="form-group">
                    <label htmlFor="login-password">Contraseña</label>
                    <div className="password-input">
                        <input
                            type={showLoginPassword ? 'text' : 'password'}
                            id="login-password"
                            required
                            autoComplete="current-password"
                            value={loginData.password}
                            onChange={e => setLoginData({ ...loginData, password: e.target.value })}
                        />
                        <button
                            type="button"
                            className="password-toggle"
                            onClick={() => setShowLoginPassword(!showLoginPassword)}
                            aria-label={showLoginPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                            aria-pressed={showLoginPassword}
                            title={showLoginPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                        >
                            {renderToggleIcon(showLoginPassword)}
                        </button>
                    </div>
                </div>
                <button type="submit" className="btn-primary" disabled={enviando}>
                    {enviando ? 'Ingresando...' : 'Acceder al Sistema'}
                </button>
            </form>

            <form className={`auth-form registration-form${tab === 'register' ? ' active' : ''}`} onSubmit={handleRegister}>
                <h3>Registrarse</h3>
                <div className="form-group">
                    <label htmlFor="reg-name">Nombre Completo</label>
                    <input
                        type="text"
                        id="reg-name"
                        required
                        autoComplete="name"
                        value={regData.nombre}
                        onChange={e => setRegData({ ...regData, nombre: e.target.value })}
                    />
                </div>
                <div className="form-group">
                    <label htmlFor="reg-id">Número de Identificación</label>
                    <input
                        type="text"
                        id="reg-id"
                        required
                        autoComplete="off"
                        value={regData.id}
                        onChange={e => setRegData({ ...regData, id: e.target.value })}
                    />
                </div>
                <div className="form-group">
                    <label htmlFor="reg-dob">Fecha de Nacimiento</label>
                    <input
                        type="date"
                        id="reg-dob"
                        required
                        value={regData.fechaNacimiento}
                        onChange={e => {
                            const fechaNacimiento = e.target.value;
                            const edad = calcularEdad(fechaNacimiento);
                            setRegData(prev => ({
                                ...prev,
                                fechaNacimiento,
                                tipoIdentificacion: edad !== null && edad >= 18
                                    ? 'CEDULA'
                                    : prev.tipoIdentificacion
                            }));
                        }}
                    />
                </div>
                <div className="form-group">
                    <label htmlFor="reg-document-type">Tipo de Documento de Identificación</label>
                    <select
                        id="reg-document-type"
                        required
                        value={regData.tipoIdentificacion}
                        onChange={e => setRegData({ ...regData, tipoIdentificacion: e.target.value })}
                    >
                        <option value="" disabled>Seleccione una opción...</option>
                        {tiposDocumentoDisponibles.map(tipo => (
                            <option key={tipo.valor} value={tipo.valor}>
                                {tipo.valor === 'CEDULA' ? 'Cédula' : tipo.etiqueta}
                            </option>
                        ))}
                    </select>
                </div>
                <div className="form-group">
                    <label htmlFor="reg-regimen">Tipo de Régimen</label>
                    <select
                        id="reg-regimen"
                        required
                        value={regData.regimen}
                        onChange={e => setRegData({ ...regData, regimen: e.target.value })}
                    >
                        <option value="" disabled>Seleccione una opción...</option>
                        <option value="Contributivo">Contributivo</option>
                        <option value="Subsidiado">Subsidiado</option>
                    </select>
                </div>
                <div className="form-group">
                    <label htmlFor="reg-password">Contraseña (mín. 6 caracteres)</label>
                    <div className="password-input">
                        <input
                            type={showRegPassword ? 'text' : 'password'}
                            id="reg-password"
                            required
                            minLength={6}
                            autoComplete="new-password"
                            value={regData.password}
                            onChange={e => setRegData({ ...regData, password: e.target.value })}
                        />
                        <button
                            type="button"
                            className="password-toggle"
                            onClick={() => setShowRegPassword(!showRegPassword)}
                            aria-label={showRegPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                            aria-pressed={showRegPassword}
                            title={showRegPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                        >
                            {renderToggleIcon(showRegPassword)}
                        </button>
                    </div>
                </div>
                <button type="submit" className="btn-primary" disabled={enviando}>
                    {enviando ? 'Registrando...' : 'Finalizar Registro'}
                </button>
            </form>
        </section>
    );
}