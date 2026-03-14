package core

import  dsl.chessembly.AST

class Move private constructor() {
    // ── Square ────────────────────────────────────────
    class Square(
        val x: Int, // 0=a, 7=h
        var y: Int, // 0=1, 7=8
        val z: Int // 0=1, 7=8
    ) {
        init {
            this.y = y
        }

        val isValid: Boolean
            get() = x in 0..<8 && y in 0..<8 && z in 0..<8

        /** 체스 표기법으로 변환  */
        fun toNotation(): String {
            return "" + ('a'.code + x).toChar() + ('1'.code + y).toChar() + ('1'.code + z).toChar()
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Square) return false
            return x == other.x && y == other.y && z == other.z
        }

        override fun hashCode(): Int {
            return x * 64 + y * 8 + z
        }

        override fun toString(): String {
            return toNotation()
        }

        companion object {
            /** "e4" 같은 체스 표기법에서 파싱  */
            fun fromNotation(s: String?): Square? {
                if (s == null || s.length != 3) return null
                val fx = s[0].code - 'a'.code
                val fy = s[1].code - '1'.code
                val fz = s[2].code - '1'.code
                if (fx !in 0..7 || fy !in 0..7 || fz !in 0..7) return null
                return Square(fx, fy, fz)
            }
        }
    }

    // ── GameResult ────────────────────────────────────
    enum class GameResult {
        ONGOING, WHITE_WINS, BLACK_WINS
    }

    // ── LegalMove ─────────────────────────────────────
    class LegalMove(
        from: Square?, to: Square?, moveType: AST.MoveType?,
        isCapture: Boolean, tags: MutableList<AST.ActionTag?>?, catchTo: Square?
    ) {
        val from: Square?
        val to: Square?
        val moveType: AST.MoveType?
        val isCapture: Boolean
        val tags: MutableList<AST.ActionTag?>
        val catchTo: Square? // jump용 잡기 위치

        init {
            this.from = from
            this.to = to
            this.moveType = moveType
            this.isCapture = isCapture
            this.tags = if (tags != null) ArrayList(tags) else ArrayList()
            this.catchTo = catchTo
        }

        override fun toString(): String {
            return from.toString() + "→" + to + " (" + moveType + (if (isCapture) " capture" else "") + ")"
        }
    }

    // ── Action (플레이어 행동) ─────────────────────────
    enum class ActionType {
        PLACE, MOVE, DISGUISE, CROWN, STUN
    }

    class Action private constructor(
        type: ActionType?, pieceId: String?, from: Square?, to: Square?,
        asKind: String?, stunAmount: Int
    ) {
        val type: ActionType?
        val pieceId: String?
        val from: Square? // MOVE 전용
        val to: Square? // MOVE, PLACE 전용
        val asKind: String? // DISGUISE 전용
        val stunAmount: Int // STUN 전용

        init {
            this.type = type
            this.pieceId = pieceId
            this.from = from
            this.to = to
            this.asKind = asKind
            this.stunAmount = stunAmount
        }

        companion object {
            fun place(pieceId: String?, target: Square?): Action {
                return Action(ActionType.PLACE, pieceId, null, target, null, 0)
            }

            fun move(pieceId: String?, from: Square?, to: Square?): Action {
                return Action(ActionType.MOVE, pieceId, from, to, null, 0)
            }

            fun disguise(pieceId: String?, asKind: String?): Action {
                return Action(ActionType.DISGUISE, pieceId, null, null, asKind, 0)
            }

            fun crown(pieceId: String?): Action {
                return Action(ActionType.CROWN, pieceId, null, null, null, 0)
            }

            fun stun(pieceId: String?, amount: Int): Action {
                return Action(ActionType.STUN, pieceId, null, null, null, amount)
            }
        }
    }
}