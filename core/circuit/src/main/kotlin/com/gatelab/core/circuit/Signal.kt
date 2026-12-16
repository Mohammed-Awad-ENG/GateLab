package com.gatelab.core.circuit

/**
 * Represents a digital logic signal state, matching GateLab' 3-valued logic.
 */
enum class Signal {
    OFF,
    ON,
    METASTABLE;

    val isOn: Boolean get() = this == ON
    val isOff: Boolean get() = this == OFF
    val isMetastable: Boolean get() = this == METASTABLE
    val isStable: Boolean get() = this != METASTABLE

    fun toBoolean(): Boolean = this == ON

    fun invert(): Signal = when (this) {
        ON -> OFF
        OFF -> ON
        METASTABLE -> METASTABLE
    }

    companion object {
        fun fromBoolean(value: Boolean): Signal = if (value) ON else OFF
    }
}
