
package com.ifpr.wearostemplate

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.FirebaseDatabase

class MainActivity : ComponentActivity(), LocationListener {

    // =========================================================
    // PERMISSÕES
    // =========================================================

    private val solicitarPermissoesLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            if (verificarPermissoes()) {

                Toast.makeText(
                    this,
                    "Permissões concedidas!",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                Toast.makeText(
                    this,
                    "É necessário permitir a localização.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    // =========================================================
    // GPS
    // =========================================================

    private lateinit var locationManager: LocationManager

    private var ultimaLocalizacao: Location? = null

    // =========================================================
    // DADOS DA CORRIDA
    // =========================================================

    private var distanciaKm = 0.0

    private var corridaIniciada = false

    // =========================================================
    // TEMPO
    // =========================================================

    private var tempoInicio: Long = 0L

    private var tempoDecorridoSegundos: Long = 0L

    private val handler =
        Handler(Looper.getMainLooper())

    private val atualizadorTempo =
        object : Runnable {

            override fun run() {

                if (corridaIniciada) {

                    tempoDecorridoSegundos =
                        (System.currentTimeMillis() - tempoInicio) / 1000L

                    atualizarTempo()

                    atualizarRitmo()

                    handler.postDelayed(
                        this,
                        1000L
                    )
                }
            }
        }

    // =========================================================
    // TEXTOS
    // =========================================================

    private lateinit var txtDistancia: TextView

    private lateinit var txtTempo: TextView

    private lateinit var txtRitmo: TextView

    // =========================================================
    // ON CREATE
    // =========================================================

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_main
        )

        // =====================================================
        // BOTÕES
        // =====================================================

        val btnPlay =
            findViewById<Button>(
                R.id.btnPlay
            )

        val btnStop =
            findViewById<Button>(
                R.id.btnStop
            )

        val btnPerfil =
            findViewById<Button>(
                R.id.btnPerfil
            )

        // =====================================================
        // TEXTOS
        // =====================================================

        txtDistancia =
            findViewById(
                R.id.txtDistancia
            )

        txtTempo =
            findViewById(
                R.id.txtTempo
            )

        txtRitmo =
            findViewById(
                R.id.txtRitmo
            )

        // =====================================================
        // GPS
        // =====================================================

        locationManager =
            getSystemService(
                LOCATION_SERVICE
            ) as LocationManager

        // =====================================================
        // VALORES INICIAIS
        // =====================================================

        txtDistancia.text =
            "0.00 km"

        txtTempo.text =
            "00:00:00"

        txtRitmo.text =
            "--:-- min/km"

        // =====================================================
        // PERFIL
        // =====================================================

        btnPerfil.setOnClickListener {

            val intent =
                Intent(
                    this,
                    MainActivity2::class.java
                )

            startActivity(intent)
        }

        // =====================================================
        // COMEÇAR
        // =====================================================

        btnPlay.setOnClickListener {

            if (!verificarPermissoes()) {

                solicitarPermissoes()

                return@setOnClickListener
            }

            iniciarCorrida()
        }

        // =====================================================
        // PARAR
        // =====================================================

        btnStop.setOnClickListener {

            if (!corridaIniciada) {

                Toast.makeText(
                    this,
                    "Nenhuma corrida em andamento.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            pararCorrida()
        }
    }

    // =========================================================
    // VERIFICAR PERMISSÃO
    // =========================================================

    private fun verificarPermissoes(): Boolean {

        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // =========================================================
    // SOLICITAR PERMISSÃO
    // =========================================================

    private fun solicitarPermissoes() {

        solicitarPermissoesLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    // =========================================================
    // INICIAR CORRIDA
    // =========================================================

    private fun iniciarCorrida() {

        distanciaKm = 0.0

        ultimaLocalizacao = null

        tempoDecorridoSegundos = 0L

        tempoInicio =
            System.currentTimeMillis()

        corridaIniciada = true

        txtDistancia.text =
            "0.00 km"

        txtTempo.text =
            "00:00:00"

        txtRitmo.text =
            "--:-- min/km"

        iniciarGPS()

        handler.post(
            atualizadorTempo
        )

        Toast.makeText(
            this,
            "Corrida iniciada!",
            Toast.LENGTH_SHORT
        ).show()
    }

    // =========================================================
    // GPS
    // =========================================================

    private fun iniciarGPS() {

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        if (
            !locationManager.isProviderEnabled(
                LocationManager.GPS_PROVIDER
            )
        ) {

            Toast.makeText(
                this,
                "Ative o GPS do relógio.",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            1000L,
            1f,
            this
        )
    }

    // =========================================================
    // LOCALIZAÇÃO
    // =========================================================

    override fun onLocationChanged(
        location: Location
    ) {

        if (!corridaIniciada) {
            return
        }

        val localAnterior =
            ultimaLocalizacao

        if (localAnterior != null) {

            val distanciaMetros =
                localAnterior.distanceTo(
                    location
                )

            if (
                distanciaMetros > 0 &&
                distanciaMetros < 100
            ) {

                distanciaKm +=
                    distanciaMetros / 1000.0

                txtDistancia.text =
                    String.format(
                        "%.2f km",
                        distanciaKm
                    )

                atualizarRitmo()
            }
        }

        ultimaLocalizacao =
            location
    }

    // =========================================================
    // TEMPO
    // =========================================================

    private fun atualizarTempo() {

        val horas =
            tempoDecorridoSegundos / 3600

        val minutos =
            (tempoDecorridoSegundos % 3600) / 60

        val segundos =
            tempoDecorridoSegundos % 60

        txtTempo.text =
            String.format(
                "%02d:%02d:%02d",
                horas,
                minutos,
                segundos
            )
    }

    // =========================================================
    // RITMO
    // =========================================================

    private fun atualizarRitmo() {

        if (distanciaKm <= 0.0) {

            txtRitmo.text =
                "--:-- min/km"

            return
        }

        val segundosPorKm =
            tempoDecorridoSegundos /
                    distanciaKm

        val minutos =
            segundosPorKm.toInt() / 60

        val segundos =
            segundosPorKm.toInt() % 60

        txtRitmo.text =
            String.format(
                "%d:%02d min/km",
                minutos,
                segundos
            )
    }

    // =========================================================
    // PARAR CORRIDA
    // =========================================================

    private fun pararCorrida() {

        handler.removeCallbacks(
            atualizadorTempo
        )

        corridaIniciada = false

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            locationManager.removeUpdates(
                this
            )
        }

        salvarCorrida()

        Toast.makeText(
            this,
            "Corrida finalizada!",
            Toast.LENGTH_SHORT
        ).show()
    }

    // =========================================================
    // FIREBASE
    // =========================================================

    private fun salvarCorrida() {

        val database =
            FirebaseDatabase.getInstance()

        val corridasRef =
            database.getReference(
                "corridas"
            )

        val novaCorridaRef =
            corridasRef.push()

        val corridaId =
            novaCorridaRef.key
                ?: return

        val novaCorrida =
            mapOf(
                "id" to corridaId,
                "distancia" to distanciaKm,
                "tempo" to tempoDecorridoSegundos,
                "ritmo" to txtRitmo.text.toString(),
                "timestamp" to
                        System.currentTimeMillis()
            )

        novaCorridaRef
            .setValue(novaCorrida)
            .addOnSuccessListener {

                Toast.makeText(
                    this,
                    "Corrida salva no Firebase!",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { error ->

                Toast.makeText(
                    this,
                    "Erro ao salvar: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================================================
    // CICLO DE VIDA
    // =========================================================

    override fun onPause() {

        super.onPause()

        if (!corridaIniciada) {

            handler.removeCallbacks(
                atualizadorTempo
            )

            if (
                ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {

                locationManager.removeUpdates(
                    this
                )
            }
        }
    }

    override fun onDestroy() {

        super.onDestroy()

        handler.removeCallbacks(
            atualizadorTempo
        )

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            locationManager.removeUpdates(
                this
            )
        }
    }
}

