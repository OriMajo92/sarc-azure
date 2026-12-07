package com.example.sarcmovil

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class CitaAdapter(
    private var citas: List<CitaResponse>,
    private val onCancelarClick: (CitaResponse) -> Unit
) : RecyclerView.Adapter<CitaAdapter.CitaViewHolder>() {

    class CitaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitulo: TextView = view.findViewById(R.id.tvCitaTitulo)
        val tvDetalle: TextView = view.findViewById(R.id.tvCitaDetalle)
        val tvEstado: TextView = view.findViewById(R.id.tvCitaEstado)
        val btnCancelar: Button = view.findViewById(R.id.btnCancelarCita)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CitaViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_cita, parent, false)
        return CitaViewHolder(view)
    }

    override fun onBindViewHolder(holder: CitaViewHolder, position: Int) {
        val cita = citas[position]
        holder.tvTitulo.text = "${cita.fecha} · ${cita.hora} — ${cita.especialidad}"
        holder.tvDetalle.text = "Paciente: ${cita.pacienteNombre}\nMédico: ${cita.medicoNombre}"
        holder.tvEstado.text = "Estado: ${cita.estado}"

        val cancelable = cita.estado == "PROGRAMADA"
        holder.btnCancelar.visibility = if (cancelable) View.VISIBLE else View.GONE
        holder.btnCancelar.setOnClickListener { onCancelarClick(cita) }
    }

    override fun getItemCount(): Int = citas.size

    fun actualizar(nuevas: List<CitaResponse>) {
        citas = nuevas
        notifyDataSetChanged()
    }
}

class CitasActivity : AppCompatActivity() {

    private lateinit var adapter: CitaAdapter
    private lateinit var progress: ProgressBar
    private lateinit var tvEstado: TextView
    private var tipoUsuario = ""
    private var identificacion = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_citas)

        val nombre = intent.getStringExtra("NOMBRE") ?: "Usuario"
        identificacion = intent.getStringExtra("IDENTIFICACION") ?: ""
        tipoUsuario = intent.getStringExtra("TIPO") ?: ""

        findViewById<TextView>(R.id.tvBienvenida).text = "$nombre ($tipoUsuario)"
        progress = findViewById(R.id.progressCitas)
        tvEstado = findViewById(R.id.tvEstadoCitas)

        val rv = findViewById<RecyclerView>(R.id.rvCitas)
        rv.layoutManager = LinearLayoutManager(this)
        adapter = CitaAdapter(emptyList()) { cita -> cancelarCita(cita) }
        rv.adapter = adapter

        findViewById<Button>(R.id.btnRecargar).setOnClickListener { cargarCitas() }
        cargarCitas()
    }

    private fun cargarCitas() {
        progress.visibility = View.VISIBLE
        tvEstado.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = ApiClient.service.listarCitas()
                if (response.isSuccessful && response.body() != null) {
                    val filtradas = SarcValidator.filtrarCitasPorRol(
                        response.body()!!, tipoUsuario, identificacion
                    )
                    adapter.actualizar(filtradas)
                    if (filtradas.isEmpty()) {
                        tvEstado.text = "No tienes citas registradas."
                        tvEstado.visibility = View.VISIBLE
                    }
                } else {
                    tvEstado.text = "Error al consultar citas (${response.code()})."
                    tvEstado.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                tvEstado.text = "Error de conexión: ${e.localizedMessage}"
                tvEstado.visibility = View.VISIBLE
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private fun cancelarCita(cita: CitaResponse) {
        progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.cancelarCita(cita.id)
                if (response.isSuccessful) {
                    Toast.makeText(this@CitasActivity, "Cita #${cita.id} cancelada", Toast.LENGTH_SHORT).show()
                    cargarCitas()
                } else {
                    Toast.makeText(this@CitasActivity, "No se pudo cancelar (${response.code()})", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@CitasActivity, "Error de red: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            } finally {
                progress.visibility = View.GONE
            }
        }
    }
}