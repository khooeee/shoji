package com.khooeee.shoji.pairing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Looks for a machine that waits to pair, at all the addresses it may have. */
class MachineSearch(
    /** Best first. */
    private val servers: List<TypedServer>,
) {
    sealed interface Outcome {
        data class Ready(val pairing: Pairing) : Outcome

        /** No address leads anywhere from this network. */
        data object NotFound : Outcome

        /** An address leads somewhere, but pairing can't go on there. */
        data class Failed(val message: String) : Outcome
    }

    private sealed interface Event {
        data class Answer(val rank: Int, val result: Result<Pairing>) : Event
        data object WaitedEnough : Event
    }

    /**
     * Asks at all addresses at once. When one is ready, the better ones get a little longer, because
     * Shoji keeps using the address it picks here. When one leads to a machine that can't pair, that
     * may be another machine, so the rest get longer still.
     */
    suspend fun run(): Outcome {
        if (servers.isEmpty()) return Outcome.NotFound

        return coroutineScope {
            val events = Channel<Event>(Channel.UNLIMITED)
            val jobs = mutableListOf<Job>()
            for (rank in servers.indices) {
                jobs += launch {
                    val result = try {
                        Result.success(Pairing.begin(servers[rank]))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: PairingProblem) {
                        Result.failure(e)
                    } catch (e: Exception) {
                        Result.failure(PairingProblem("Couldn't pair: ${e.message ?: e.javaClass.simpleName}"))
                    }
                    events.trySend(Event.Answer(rank, result))
                }
            }

            val ready = mutableMapOf<Int, Pairing>()
            val problems = mutableMapOf<Int, PairingProblem>()
            try {
                for (event in events) {
                    when (event) {
                        is Event.Answer -> {
                            val pairing = event.result.getOrNull()
                            if (pairing != null) {
                                if (ready.isEmpty()) {
                                    jobs += launch {
                                        delay(2_000)
                                        events.trySend(Event.WaitedEnough)
                                    }
                                }
                                ready[event.rank] = pairing
                            } else {
                                val problem = event.result.exceptionOrNull() as? PairingProblem
                                    ?: PairingProblem("Couldn't pair.")
                                if (!problem.isUnreachable) {
                                    jobs += launch {
                                        delay(5_000)
                                        events.trySend(Event.WaitedEnough)
                                    }
                                }
                                problems[event.rank] = problem
                            }
                        }

                        Event.WaitedEnough -> break
                    }

                    // Nothing better can come once every address, or every one before the best, has failed.
                    val cutoff = ready.keys.minOrNull() ?: servers.size
                    if ((0 until cutoff).all { it in problems }) break
                }
            } finally {
                jobs.forEach { it.cancel() }
                events.close()
            }

            val bestReady = ready.minByOrNull { it.key }?.value
            if (bestReady != null) return@coroutineScope Outcome.Ready(bestReady)
            val telling = problems.filterValues { !it.isUnreachable }.minByOrNull { it.key }?.value
            if (telling != null) Outcome.Failed(telling.message) else Outcome.NotFound
        }
    }
}
