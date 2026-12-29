package com.khooeee.shoji.pairing

/** Why a device and a machine couldn't pair, in words for the user. Nothing is saved after any of these. */
class PairingProblem(override val message: String) : Exception(message)
