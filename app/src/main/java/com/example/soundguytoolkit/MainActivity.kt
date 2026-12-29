package com.example.soundguytoolkit

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private class Tool(val name: Int, val description: Int, val icon: Int, val screen: Class<out Activity>)

    private class Group(val name: Int, val color: Int, val tools: List<Tool>)

    private val groups = listOf(
        Group(
            R.string.grupo_medir, R.color.tape_medir, listOf(
                Tool(R.string.sonometro, R.string.sonometro_desc, R.drawable.ic_sonometro, SonometroActivity::class.java),
                Tool(R.string.espectro, R.string.espectro_desc, R.drawable.ic_espectro, EspectroActivity::class.java),
                Tool(R.string.registro, R.string.registro_desc, R.drawable.ic_registro, RegistroActivity::class.java),
                Tool(R.string.generador, R.string.generador_desc, R.drawable.ic_generador, GeneradorActivity::class.java)
            )
        ),
        Group(
            R.string.grupo_calcular, R.color.tape_calcular, listOf(
                Tool(R.string.suma, R.string.suma_desc, R.drawable.ic_suma, SumaActivity::class.java),
                Tool(R.string.distancia, R.string.distancia_desc, R.drawable.ic_distancia, DistanciaActivity::class.java),
                Tool(R.string.retardo, R.string.retardo_desc, R.drawable.ic_retardo, RetardoActivity::class.java),
                Tool(R.string.tempo, R.string.tempo_desc, R.drawable.ic_tempo, TempoActivity::class.java),
                Tool(R.string.impedancia, R.string.impedancia_desc, R.drawable.ic_impedancia, ImpedanciaActivity::class.java)
            )
        ),
        Group(
            R.string.grupo_luces, R.color.tape_luces, listOf(
                Tool(R.string.dmx, R.string.dmx_desc, R.drawable.ic_dmx, DipswitchActivity::class.java),
                Tool(R.string.patch, R.string.patch_desc, R.drawable.ic_patch, PatchActivity::class.java)
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val container = findViewById<LinearLayout>(R.id.groups)
        groups.forEach { addGroup(container, it) }
    }

    private fun addGroup(container: LinearLayout, group: Group) {
        val color = ContextCompat.getColor(this, group.color)
        val tape = layoutInflater.inflate(R.layout.item_group, container, false) as TextView
        tape.setText(group.name)
        tape.backgroundTintList = ColorStateList.valueOf(color)
        container.addView(tape)

        for (pair in group.tools.chunked(COLUMNS)) {
            val row = LinearLayout(this)
            row.isBaselineAligned = false
            pair.forEachIndexed { column, tool -> row.addView(createTile(row, tool, color, column)) }
            // Una herramienta suelta ocupa su columna, no toda la fila
            repeat(COLUMNS - pair.size) {
                row.addView(Space(this), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginStart = gap() })
            }
            container.addView(row, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun createTile(row: ViewGroup, tool: Tool, color: Int, column: Int): View {
        val tile = layoutInflater.inflate(R.layout.item_tool, row, false)
        tile.findViewById<TextView>(R.id.tv_name).setText(tool.name)
        tile.findViewById<TextView>(R.id.tv_description).setText(tool.description)
        tile.findViewById<ImageView>(R.id.iv_icon).apply {
            setImageResource(tool.icon)
            imageTintList = ColorStateList.valueOf(color)
        }
        tile.setOnClickListener { startActivity(Intent(this, tool.screen)) }
        if (column > 0) (tile.layoutParams as ViewGroup.MarginLayoutParams).marginStart = gap()
        return tile
    }

    private fun gap() = resources.getDimensionPixelSize(R.dimen.tile_gap)

    private companion object {
        const val COLUMNS = 2
    }
}
