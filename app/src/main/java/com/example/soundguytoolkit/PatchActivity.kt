package com.example.soundguytoolkit

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputLayout

class PatchActivity : AppCompatActivity() {

    private lateinit var count: TextInputLayout
    private lateinit var channels: TextInputLayout
    private lateinit var start: TextInputLayout
    private lateinit var summary: TextView

    private var fixtures: List<DmxPatch.Fixture> = emptyList()
    private val adapter = FixturesAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_patch)

        count = findViewById(R.id.til_count)
        channels = findViewById(R.id.til_channels)
        start = findViewById(R.id.til_start)
        summary = findViewById(R.id.tv_summary)

        val list = findViewById<RecyclerView>(R.id.rv_fixtures)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        list.addItemDecoration(DividerItemDecoration(this, DividerItemDecoration.VERTICAL))

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        for (field in listOf(count, channels, start)) field.editText?.doAfterTextChanged { update() }
    }

    override fun onResume() {
        super.onResume()
        update()
    }

    private fun update() {
        val fixtureCount = read(count, MAX_FIXTURES)
        val channelCount = read(channels, DmxPatch.UNIVERSE_SIZE)
        val first = read(start, DmxPatch.UNIVERSE_SIZE)

        fixtures = if (fixtureCount != null && channelCount != null && first != null) {
            DmxPatch.build(fixtureCount, channelCount, first)
        } else {
            emptyList()
        }
        adapter.notifyDataSetChanged()

        val last = fixtures.lastOrNull()
        summary.text = if (last == null || channelCount == null) {
            getString(R.string.patch_vacio)
        } else {
            getString(R.string.patch_resumen, last.address + channelCount - 1, last.universe)
        }
    }

    private fun read(field: TextInputLayout, max: Int): Int? {
        val text = field.editText?.text.toString()
        val value = text.toIntOrNull()?.takeIf { it in 1..max }
        field.error = if (text.isEmpty() || value != null) null else getString(R.string.patch_rango, max)
        return value
    }

    private inner class FixturesAdapter : RecyclerView.Adapter<ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            ViewHolder(layoutInflater.inflate(R.layout.item_fixture, parent, false))

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val fixture = fixtures[position]
            holder.name.text = getString(R.string.patch_foco, fixture.number)
            holder.address.text = getString(R.string.patch_direccion, fixture.universe, fixture.address)

            // Con 9 interruptores solo se llega a la dirección 511
            val fits = fixture.address <= DipswitchActivity.MAX_ADDRESS
            holder.switches.text = if (fits) {
                getString(R.string.dmx_activos, DmxPatch.switchesOn(fixture.address).joinToString(", "))
            } else {
                getString(R.string.patch_sin_interruptores)
            }
            holder.itemView.setOnClickListener(if (fits) View.OnClickListener { open(fixture.address) } else null)
            holder.itemView.isClickable = fits
        }

        override fun getItemCount() = fixtures.size
    }

    private fun open(address: Int) = startActivity(
        Intent(this, DipswitchActivity::class.java).putExtra(DipswitchActivity.EXTRA_ADDRESS, address)
    )

    private class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.tv_name)
        val address: TextView = view.findViewById(R.id.tv_address)
        val switches: TextView = view.findViewById(R.id.tv_switches)
    }

    private companion object {
        const val MAX_FIXTURES = 512
    }
}
