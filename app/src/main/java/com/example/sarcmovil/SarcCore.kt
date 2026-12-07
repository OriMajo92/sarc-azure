package com.example.sarcmovil

import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

data class LoginRequest(
    val nombre: String,
    val identificacion: String
)

data class UsuarioResponse(
    val id: Long,
    val identificacion: String,
    val nombre: String,
    val tipo: String,
    val especialidad: String?
)

data class CitaResponse(
    val id: Long,
    val pacienteId: Long,
    val pacienteIdentificacion: String,
    val pacienteNombre: String,
    val medicoId: Long,
    val medicoIdentificacion: String,
    val medicoNombre: String,
    val especialidad: String,
    val fecha: String,
    val hora: String,
    val estado: String,
    val motivo: String?
)

interface SarcApiService {
    @POST("api/usuarios/login")
    suspend fun login(@Body request: LoginRequest): Response<UsuarioResponse>

    @GET("api/citas")
    suspend fun listarCitas(): Response<List<CitaResponse>>

    @PUT("api/citas/{id}/cancelar")
    suspend fun cancelarCita(@Path("id") id: Long): Response<CitaResponse>
}

object ApiClient {
    val service: SarcApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SarcApiService::class.java)
    }
}

object SarcValidator {
    fun validarLogin(nombre: String, identificacion: String): String? {
        if (nombre.isBlank()) return "Ingresa tu nombre completo."
        if (identificacion.isBlank()) return "Ingresa tu número de identificación."
        if (identificacion.trim().length < 5) return "La identificación debe tener al menos 5 caracteres."
        return null
    }

    fun filtrarCitasPorRol(
        citas: List<CitaResponse>,
        tipoUsuario: String,
        identificacion: String
    ): List<CitaResponse> {
        return when (tipoUsuario.uppercase()) {
            "PACIENTE" -> citas.filter { it.pacienteIdentificacion == identificacion }
            "MEDICO" -> citas.filter { it.medicoIdentificacion == identificacion }
            else -> citas
        }
    }
}