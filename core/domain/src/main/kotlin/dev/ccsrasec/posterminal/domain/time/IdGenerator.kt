package dev.ccsrasec.posterminal.domain.time

import java.util.UUID

fun interface IdGenerator {
    fun newId(): String

    companion object {
        val Random = IdGenerator { UUID.randomUUID().toString() }
    }
}
