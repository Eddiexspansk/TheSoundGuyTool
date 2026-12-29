package com.example.soundguytoolkit

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputLayout
import kotlin.math.log10
import kotlin.math.pow

class SumaActivity : AppCompatActivity() {

    private lateinit var field: TextInputLayout
    private lateinit var result: TextView
    private lateinit var list: RecyclerView
    private lateinit var header: View
    private lateinit var count: TextView
    private lateinit var empty: View

    private val levels = mutableListOf<Double>()
    private val adapter = LevelsAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_suma)

        field = findViewById(R.id.til_db)
        result = findViewById(R.id.res_db)
        list = findViewById(R.id.rv_levels)
        header = findViewById(R.id.list_header)
        count = findViewById(R.id.tv_count)
        empty = findViewById(R.id.tv_empty)

        savedInstanceState?.getDoubleArray(STATE_LEVELS)?.let { levels.addAll(it.toList()) }

        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        list.addItemDecoration(DividerItemDecoration(this, DividerItemDecoration.VERTICAL))

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.btn_suma).setOnClickListener { addLevel() }
        field.editText?.doAfterTextChanged { field.error = null }
        field.editText?.setOnEditorActionListener { _, _, event ->
            // event solo llega con la tecla Intro de un teclado físico, al pulsar y al soltar.
            // Devolver true deja el teclado abierto para añadir varias fuentes seguidas.
            if (event == null || event.action == KeyEvent.ACTION_DOWN) addLevel()
            true
        }
        findViewById<View>(R.id.btn_clear_all).setOnClickListener {
            val size = levels.size
            levels.clear()
            adapter.notifyItemRangeRemoved(0, size)
            update()
        }
        update()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDoubleArray(STATE_LEVELS, levels.toDoubleArray())
    }

    private fun addLevel() {
        val level = field.readDecimal()
        if (level == null) {
            if (field.error == null) field.error = getString(R.string.numero_no_valido)
            return
        }
        levels.add(0, level)
        adapter.notifyItemInserted(0)
        list.scrollToPosition(0)
        field.editText?.text?.clear()
        update()
    }

    private fun update() {
        val hasLevels = levels.isNotEmpty()
        header.isVisible = hasLevels
        empty.isVisible = !hasLevels
        count.text = resources.getQuantityString(R.plurals.fuentes, levels.size, levels.size)
        result.text = if (hasLevels) {
            getString(R.string.suma_total_valor, 10.0 * log10(levels.sumOf { 10.0.pow(it / 10.0) }))
        } else {
            getString(R.string.sin_lectura)
        }
    }

    private inner class LevelsAdapter : RecyclerView.Adapter<ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_db_level, parent, false)
        )

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val level = levels[position]
            holder.value.text = getString(R.string.nivel_db, level)
            holder.delete.contentDescription = getString(R.string.quitar, level)
            holder.delete.setOnClickListener {
                val index = holder.adapterPosition
                if (index != RecyclerView.NO_POSITION) {
                    levels.removeAt(index)
                    notifyItemRemoved(index)
                    update()
                }
            }
        }

        override fun getItemCount() = levels.size
    }

    private class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val value: TextView = view.findViewById(R.id.tv_level_value)
        val delete: View = view.findViewById(R.id.btn_delete_level)
    }

    private companion object {
        const val STATE_LEVELS = "levels"
    }
}
