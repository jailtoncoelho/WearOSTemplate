package com.ifpr.wearostemplate

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MainActivity2 : ComponentActivity() {

    private lateinit var txtTotalCorridas: TextView
    private lateinit var txtDistanciaTotal: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main2)

        txtTotalCorridas = findViewById(R.id.txtTotalCorridas)
        txtDistanciaTotal = findViewById(R.id.txtDistanciaTotal)
        val btnVoltar = findViewById<Button>(R.id.btnVoltar)

        btnVoltar.setOnClickListener {
            finish()
        }

        carregarEstatisticasFirebase()
    }

    private fun carregarEstatisticasFirebase() {
        val database = FirebaseDatabase.getInstance()
        val corridasRef = database.getReference("corridas")

        corridasRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var qtdCorridas = 0
                var totalDistancia = 0.0

                for (item in snapshot.children) {
                    qtdCorridas++
                    val distancia = item.child("distancia").getValue(Double::class.java) ?: 0.0
                    totalDistancia += distancia
                }

                txtTotalCorridas.text = "$qtdCorridas treino(s)"
                txtDistanciaTotal.text = String.format("%.2f km", totalDistancia)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity2, "Erro ao carregar dados", Toast.LENGTH_SHORT).show()
            }
        })
    }
}