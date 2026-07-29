/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.ifpr.wearostemplate.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.database.FirebaseDatabase
import com.ifpr.wearostemplate.R
import com.ifpr.wearostemplate.presentation.baseclasses.Corrida
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity(), SensorEventListener {

    // --- Views ---
    private lateinit var tvTempo: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvRitmo: TextView
    private lateinit var tvBpm: TextView
    private lateinit var btnAcao: Button
    private lateinit var btnPerfil: Button

    // --- Estado da corrida ---
    private val handler = Handler(Looper.getMainLooper())
    private var segundosDecorridos: Long = 0
    private var correndo = false
    private var distanciaKm = 0.0
    private var ultimaLocalizacao: Location? = null

    // --- GPS ---
    private lateinit var locationManager: LocationManager
    private val locationListener = object : LocationListener {
        override fun onLocationChanged(novaLocalizacao: Location) {
            if (!correndo) return

            ultimaLocalizacao?.let { ultima ->
                // Calcula distância em metros entre o ponto anterior e o atual
                val metros = ultima.distanceTo(novaLocalizacao)
                // Só conta se moveu mais de 3 metros (filtra ruído do GPS)
                if (metros > 3f) {
                    distanciaKm += metros / 1000.0
                    tvDistancia.text = String.format("%.2f km", distanciaKm)
                }
            }
            ultimaLocalizacao = novaLocalizacao
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    // --- Sensor de frequência cardíaca ---
    private lateinit var sensorManager: SensorManager
    private var sensorBpm: Sensor? = null

    // --- Cronômetro ---
    private val cronometroRunnable = object : Runnable {
        override fun run() {
            if (correndo) {
                segundosDecorridos++
                val min = segundosDecorridos / 60
                val seg = segundosDecorridos % 60
                tvTempo.text = String.format("%02d:%02d", min, seg)

                // Atualiza o ritmo na tela
                val ritmoAtual = calcularRitmo(distanciaKm, segundosDecorridos)
                tvRitmo.text = "$ritmoAtual /km"

                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setTheme(android.R.style.Theme_DeviceDefault)
        setContentView(R.layout.activity_main)

        // Inicializa views
        tvTempo     = findViewById(R.id.tvTempo)
        tvDistancia = findViewById(R.id.tvDistancia)
        tvRitmo     = findViewById(R.id.tvRitmo)
        tvBpm       = findViewById(R.id.tvBpm)
        btnAcao     = findViewById(R.id.btnAcao)
        btnPerfil   = findViewById(R.id.btnPerfil)

        // GPS e sensor BPM
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        sensorManager   = getSystemService(SENSOR_SERVICE) as SensorManager
        sensorBpm       = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

        // Botão único INICIAR ↔ PARAR
        btnAcao.setOnClickListener {
            if (!correndo) {
                iniciarCorrida()
            } else {
                pararCorrida()
            }
        }

        // Botão PERFIL
        btnPerfil.setOnClickListener {
            startActivity(android.content.Intent(this, PerfilActivity::class.java))
        }
    }

    private fun iniciarCorrida() {
        // Verifica permissão de localização
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                1001
            )
            Toast.makeText(this, "Permissão de localização necessária", Toast.LENGTH_SHORT).show()
            return
        }

        correndo = true
        segundosDecorridos = 0
        distanciaKm = 0.0
        ultimaLocalizacao = null
        tvTempo.text = "00:00"
        tvDistancia.text = "0.00 km"
        tvRitmo.text = "0:00 /km"
        tvBpm.text = "-- bpm"

        // Inicia cronômetro
        handler.post(cronometroRunnable)

        // Liga GPS — atualiza a cada 2 segundos ou 5 metros
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            2000L,
            5f,
            locationListener
        )

        // Liga sensor BPM
        sensorBpm?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        // Muda botão para PARAR (vermelho)
        btnAcao.text = "PARAR"
        btnAcao.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#CC0000"))
        )
        btnAcao.setTextColor(android.graphics.Color.WHITE)
    }

    private fun pararCorrida() {
        correndo = false
        handler.removeCallbacks(cronometroRunnable)
        locationManager.removeUpdates(locationListener)
        sensorManager.unregisterListener(this)

        salvarCorrida(distanciaKm, segundosDecorridos)
        Toast.makeText(this, "Corrida salva!", Toast.LENGTH_SHORT).show()

        // Volta botão para INICIAR CORRIDA (branco)
        btnAcao.text = "INICIAR CORRIDA"
        btnAcao.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE)
        )
        btnAcao.setTextColor(android.graphics.Color.BLACK)
    }

    // Callback da permissão
    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty()
            && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            iniciarCorrida()
        }
    }

    // --- Callbacks do sensor BPM ---
    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_HEART_RATE) {
            val bpm = event.values[0].toInt()
            tvBpm.text = "$bpm bpm"
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onPause() {
        super.onPause()
        if (!correndo) sensorManager.unregisterListener(this)
    }

    override fun onResume() {
        super.onResume()
        if (correndo) {
            sensorBpm?.also {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
    }

    // --- Firebase ---
    private fun salvarCorrida(distanciaKm: Double, tempoSegundos: Long) {
        val database = FirebaseDatabase.getInstance()
        val referencia = database.getReference("corridas")
        val id = referencia.push().key ?: return
        val data = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        val ritmo = calcularRitmo(distanciaKm, tempoSegundos)
        val corrida = Corrida(distanciaKm, tempoSegundos, ritmo, data)
        
        referencia.child(id).setValue(corrida).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Toast.makeText(this, "Corrida salva no Firebase!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Erro ao salvar: ${task.exception?.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun calcularRitmo(distanciaKm: Double, tempoSegundos: Long): String {
        if (distanciaKm <= 0.0) return "0:00"
        val segundosPorKm = (tempoSegundos / distanciaKm).toInt()
        val minutos = segundosPorKm / 60
        val segundos = segundosPorKm % 60
        return "$minutos:" + segundos.toString().padStart(2, '0')
    }
}
