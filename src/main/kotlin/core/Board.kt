package core

import core.Move.Square
import java.util.*


final class Board {
    private val map: MutableMap<Square?, String?> = HashMap<Move.Square?, String?>()

    fun put(sq: Square?, pieceId: String?) {
        map[sq] = pieceId
    }

    fun get(sq: Square?): String? {
        return map[sq]
    }

    fun remove(sq: Square?): String? {
        return map.remove(sq)
    }

    fun contains(sq: Square?): Boolean {
        return map.containsKey(sq)
    }

    fun entries(): MutableSet<MutableMap.MutableEntry<Square?, String?>> {
        return map.entries
    }

    fun size(): Int {
        return map.size
    }

    fun clear() {
        map.clear()
    }

    /** 모든 좌표-기물ID 쌍을 반환  */
    fun asMap(): Map<in Any, Any?> {
        return Collections.unmodifiableMap<Any?, Any?>(map)
    }
}