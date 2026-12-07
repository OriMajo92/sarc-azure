import { useState } from 'react';
import { useApp } from '../context/AppContext';
import { useToast } from '../context/ToastContext';
import BookingForm from './BookingForm';
import MiniCalendario from './MiniCalendario';
import { generarPDFHistorial, generarPDFParte } from '../utils/pdf';
import { calcularEdad, obtenerFechaActualISO, puedeGenerarParteMedico } from '../utils/helpers';

export default function PatientPanel() {
    const { currentUser, citasGlobales, historialesClinicos, cancelarCita, logout } = useApp();
    const { showToast } = useToast();
    const [fechaSeleccionada, setFechaSeleccionada] = useState(obtenerFechaActualISO());
    const [cancelandoId, setCancelandoId] = useState(null);

    const misCitas = citasGlobales.filter(cita => cita.pacienteId === currentUser.id);
    const citasDelDia = misCitas
        .filter(cita => cita.fecha === fechaSeleccionada)
        .sort((a, b) => a.hora.localeCompare(b.hora));
    const fechasConCitas = [...new Set(misCitas.map(cita => cita.fecha))];
    const miHistorial = historialesClinicos[currentUser.id] || [];

    async function handleCancelarCita(idCita) {
        if (!window.confirm('¿Está seguro de que desea cancelar esta cita médica?')) {
            return;
        }
        setCancelandoId(idCita);
        try {
            await cancelarCita(idCita);
        } finally {
            setCancelandoId(null);
        }
    }

    async function descargarParteIndividual(cita) {
        if (!puedeGenerarParteMedico(cita)) {
            showToast('El parte médico no puede generarse antes de la fecha y hora de la cita.', 'danger');
            return;
        }
        const parte = miHistorial.find(h => h.citaId === cita.idCita);
        if (!parte) {
            showToast('No se encontró parte médico para esta cita.', 'danger');
            return;
        }
        const edad = currentUser.fechaNacimiento ? calcularEdad(currentUser.fechaNacimiento) : 'N/A';
        await generarPDFParte(cita, parte, edad, parte.medicoNombre, parte.medicoId);
    }

    async function descargarMiHistorialPDF() {
        const edad = currentUser.fechaNacimiento ? calcularEdad(currentUser.fechaNacimiento) : 'N/A';
        await generarPDFHistorial(
            currentUser.nombre,
            currentUser.id,
            edad,
            miHistorial,
            currentUser.tipoIdentificacion || 'CEDULA'
        );
    }

    return (
        <section id="panel-paciente" className="glass-card role-panel" style={{ display: 'block' }}>
            <div className="panel-header">
                <h2>Panel del Paciente</h2>
                <div className="user-info-badge">
                    <span>{currentUser.nombre}</span>
                    <button className="btn-logout" onClick={logout}>Cerrar Sesión</button>
                </div>
            </div>

            <div className="panel-grid patient-workspace">
                <div className="panel-col patient-booking-column">
                    <h3>Solicitar Cita Médica</h3>
                    <BookingForm />
                </div>

                <div className="panel-col patient-calendar-column">
                    <div className="patient-calendar-intro">
                        <h3>Mi calendario de citas</h3>
                        <p>Las fechas oscuras indican días con citas asignadas. Selecciona un día para consultar sus detalles.</p>
                    </div>
                    <MiniCalendario
                        fechaSeleccionada={fechaSeleccionada}
                        onChange={setFechaSeleccionada}
                        fechasConCitas={fechasConCitas}
                    />
                    <section className="patient-day-appointments" aria-live="polite">
                        <h4>Citas del {fechaSeleccionada}</h4>
                        {citasDelDia.length > 0 ? (
                            <ul>
                                {citasDelDia.map(cita => {
                                    const tieneParte = miHistorial.some(h => h.citaId === cita.idCita);
                                    const puedeCancelar = cita.estado === 'Confirmada';

                                    return (
                                        <li key={cita.idCita}>
                                            <strong>{cita.hora} · {cita.especialidad}</strong>
                                            <span>{cita.medicoNombre}</span>
                                            <span className={`status-badge ${cita.estado.toLowerCase()}`}>{cita.estado}</span>
                                            {(puedeCancelar || tieneParte) && (
                                                <div style={{ gridColumn: '1 / -1', display: 'flex', gap: '8px', marginTop: '6px', flexWrap: 'wrap' }}>
                                                    {puedeCancelar && (
                                                        <button
                                                            type="button"
                                                            className="btn-action-cancel"
                                                            disabled={cancelandoId === cita.idCita}
                                                            onClick={() => handleCancelarCita(cita.idCita)}
                                                        >
                                                            {cancelandoId === cita.idCita ? 'Cancelando...' : 'Cancelar cita'}
                                                        </button>
                                                    )}
                                                    {tieneParte && (
                                                        <button
                                                            type="button"
                                                            className="btn-action-notify"
                                                            onClick={() => descargarParteIndividual(cita)}
                                                        >
                                                            Descargar Parte PDF
                                                        </button>
                                                    )}
                                                </div>
                                            )}
                                        </li>
                                    );
                                })}
                            </ul>
                        ) : (
                            <p>No tienes citas asignadas para esta fecha.</p>
                        )}
                    </section>
                    <button type="button" className="btn-primary patient-history-download" onClick={descargarMiHistorialPDF}>
                        Descargar Historial Clínico PDF
                    </button>
                </div>
            </div>
        </section>
    );
}