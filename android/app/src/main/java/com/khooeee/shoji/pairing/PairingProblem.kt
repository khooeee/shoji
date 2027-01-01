package com.khooeee.shoji.pairing

/** Why a device and a machine couldn't pair, in words for the user. Nothing is saved after any of these. */
class PairingProblem(
    override val message: String,
    /** Whether nothing answered, so another address may still lead to the machine. */
    val isUnreachable: Boolean = false,
) : Exception(message)
