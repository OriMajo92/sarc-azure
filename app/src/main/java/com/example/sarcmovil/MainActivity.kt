package com.example.sarcmovil

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etNombre = findViewById<EditText>(R.id.etNombre)
        val etIdentificacion = findViewById<EditText>(R.id.etIdentificacion)
        val btnIngresar = findViewById<Button>(R.id.btnIngresar)
        val progress = findViewById<ProgressBar>(R.id.progressLogin)
        val tvError = findViewById<TextView>(R.id.tvErrorLogin)

        btnIngresar.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val identificacion = etIdentificacion.text.toString().trim()

            val errorValidacion = SarcValidator.validarLogin(nombre, identificacion)
            if (errorValidacion != null) {
                tvError.text = errorValidacion
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            tvError.visibility = View.GONE
            progress.visibility = View.VISIBLE
            btnIngresar.isEnabled = false

            lifecycleScope.launch {
                try {
                    val response = ApiClient.service.login(LoginRequest(nombre, identificacion))
                    if (response.isSuccessful && response.body() != null) {
                        val user = response.body()!!
                        val intent = Intent(this@MainActivity, CitasActivity::class.java).apply {
                            putExtra("NOMBRE", user.nombre)
                            putExtra("IDENTIFICACION", user.identificacion)
                            putExtra("TIPO", user.tipo)
                        }
                        startActivity(intent)
                    } else {
                        val rawError = response.errorBody()?.string()
                        val msg = try {
                            JSONObject(rawError ?: "{}").optString("error", "Credenciales inválidas")
                        } catch (_: Exception) {
                            "Error del servidor (${response.code()})"
                        }
                        tvError.text = msg
                        tvError.visibility = View.VISIBLE
                    }
                } catch (e: Exception) {
                    tvError.text = "No se pudo conectar con SARC: ${e.localizedMessage}"
                    tvError.visibility = View.VISIBLE
                } finally {
                    progress.visibility = View.GONE
                    btnIngresar.isEnabled = true
                }
            }
        }
    }
}