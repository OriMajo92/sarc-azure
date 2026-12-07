package com.example.sarcmovil

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun loginCamposVaciosRetornaError() {
        assertNotNull(SarcValidator.validarLogin("", "1012456781"))
        assertNotNull(SarcValidator.validarLogin("Ana", ""))
        assertNull(SarcValidator.validarLogin("Carlos Andres Medina", "1116543809"))
    }

    @Test
    fun filtraCitasPorPacienteCorrectamente() {
        val citas = listOf(
            CitaResponse(1, 10, "1001", "Ana", 20, "2001", "Dr. Torres", "Medicina General", "2026-11-20", "09:00:00", "PROGRAMADA", "Control"),
            CitaResponse(2, 11, "1002", "Luis", 20, "2001", "Dr. Torres", "Medicina General", "2026-11-20", "10:00:00", "PROGRAMADA", "Control")
        )
        val resultado = SarcValidator.filtrarCitasPorRol(citas, "PACIENTE", "1001")
        assertEquals(1, resultado.size)
        assertEquals("Ana", resultado.first().pacienteNombre)
    }
}