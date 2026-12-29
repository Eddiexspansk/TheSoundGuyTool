package com.example.soundguytoolkit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        open(R.id.btn_sonometro_card, SonometroActivity::class.java)
        open(R.id.btn_suma_card, SumaActivity::class.java)
        open(R.id.btn_att_card, DistanciaActivity::class.java)
        open(R.id.btn_dmx_card, DipswitchActivity::class.java)
    }

    private fun open(cardId: Int, screen: Class<out Activity>) {
        findViewById<View>(cardId).setOnClickListener {
            startActivity(Intent(this, screen))
        }
    }
}
