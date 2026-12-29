package com.example.soundguytoolkit

/** Reparto de direcciones DMX para varios focos iguales. */
object DmxPatch {

    const val UNIVERSE_SIZE = 512

    class Fixture(val number: Int, val universe: Int, val address: Int)

    /** Un foco que no cabe entero en el universo pasa a la dirección 1 del siguiente. */
    fun build(count: Int, channels: Int, start: Int): List<Fixture> {
        require(count > 0 && channels in 1..UNIVERSE_SIZE && start in 1..UNIVERSE_SIZE)
        var universe = 1
        var address = start
        return List(count) { index ->
            if (address + channels - 1 > UNIVERSE_SIZE) {
                universe++
                address = 1
            }
            Fixture(index + 1, universe, address).also { address += channels }
        }
    }

    /** Interruptores que hay que subir a ON, empezando por el 1. */
    fun switchesOn(address: Int): List<Int> = (0..9).filter { address and (1 shl it) != 0 }.map { it + 1 }
}
