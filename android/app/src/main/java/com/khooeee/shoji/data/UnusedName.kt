package com.khooeee.shoji.data

/** Returns [base] if unused, or `[base] 2`, `[base] 3`, … ignoring case. */
fun unusedName(base: String, taken: Iterable<String>): String =
    (sequenceOf(base) + generateSequence(2) { it + 1 }.map { "$base $it" })
        .first { candidate -> taken.none { it.equals(candidate, ignoreCase = true) } }
