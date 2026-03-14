package dsl.chessembly

import java.util.*


/**
 * AST — Chessembly DSL의 모든 토큰 타입, 액션 태그, 활성화 정보를 정의한다.
 */
class AST private constructor() {
    // ── MoveType ──────────────────────────────────────
    enum class MoveType {
        TAKE_MOVE,  // 이동 또는 잡기
        MOVE,  // 이동만 (빈 칸)
        TAKE,  // 잡기만 (적 있을 때)
        CATCH,  // 제자리에서 잡기 (원거리)
        SHIFT,  // 자리 바꾸기
        JUMP // take 후 점프
    }

    // ── ActionTagType ─────────────────────────────────
    enum class ActionTagType {
        TRANSITION,  // 기물 변환
        SET_STATE // 전역 상태 설정
    }

    // ── ActionTag ─────────────────────────────────────
    class ActionTag(
        val tagType: ActionTagType?, val key: String?, val value: Int, // nullable
        var pieceName: String?
    ) {
        init {
            this.pieceName = pieceName
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ActionTag) return false
            return tagType == other.tagType && key == other.key
                    && value == other.value && pieceName == other.pieceName
        }

        override fun hashCode(): Int {
            return Objects.hash(tagType, key, value, pieceName)
        }

        override fun toString(): String {
            return ("ActionTag{" + tagType + ", key='" + key + "', val=" + value
                    + (if (pieceName != null) ", piece=$pieceName" else "") + "}")
        }
    }

    // ── Activation ────────────────────────────────────
    class Activation(val dx: Int, val dy: Int, val dz: Int,
                     val moveType: MoveType?, tags: MutableList<ActionTag?>?, // null이면 해당 없음, [dx, dy] offsets
                     val catchTo: IntArray?
    ) {
        val tags: MutableList<ActionTag?> = if (tags != null) ArrayList<ActionTag?>(tags) else ArrayList<ActionTag?>()

        override fun toString(): String {
            return "Activation{dx=$dx, dy=$dy, dz=$dz, $moveType}"
        }
    }

    // ── TokenType ─────────────────────────────────────
    enum class TokenType {
        // 행마식
        TAKE_MOVE, MOVE, TAKE, CATCH, SHIFT, JUMP, ANCHOR,

        // 조건식
        OBSERVE, PEEK, ENEMY, FRIENDLY, PIECE_ON, DANGER, CHECK,
        BOUND, EDGE, EDGE_TOP, EDGE_BOTTOM, EDGE_LEFT, EDGE_RIGHT, EDGE_UP, EDGE_DOWN,
        CORNER, CORNER_UP_TOP_LEFT, CORNER_UP_TOP_RIGHT, CORNER_UP_BOTTOM_LEFT, CORNER_UP_BOTTOM_RIGHT, CORNER_DOWN_TOP_LEFT, CORNER_DOWN_TOP_RIGHT, CORNER_DOWN_BOTTOM_LEFT, CORNER_DOWN_BOTTOM_RIGHT,

        // 상태
        PIECE, IF_STATE, SET_STATE, SET_STATE_RESET, TRANSITION,

        // 제어
        REPEAT, DO, WHILE, JMP, JNE, LABEL, NOT, END, IS_WHITE, IS_BLACK,

        // 구조
        OPEN_BRACE, CLOSE_BRACE, SEMICOLON,

        // 헤더
        NAME, SCORE
    }

    // ── Token ─────────────────────────────────────────
    class Token @JvmOverloads constructor(
        val type: TokenType?,
        val dx: Int = 0,
        val dy: Int = 0,
        val dz: Int = 0,
        // 기물 이름, 라벨, 상태 키 등
        val strArg: String? = null,
        // repeat 횟수, 상태 값 등
        val intArg: Int = 0
    ) {

        constructor(type: TokenType?, strArg: String?) : this(type, 0, 0, 0, strArg, 0)

        constructor(type: TokenType?, strArg: String?, intArg: Int) : this(type, 0, 0, 0, strArg, intArg)

        override fun toString(): String {
            val sb = StringBuilder("Token{").append(type)
            if (dx != 0 || dy != 0) sb.append(", dx=").append(dx).append(", dy=").append(dy).append(", dz=").append(dz)
            if (strArg != null) sb.append(", str='").append(strArg).append("'")
            if (intArg != 0) sb.append(", int=").append(intArg)
            return sb.append('}').toString()
        }

        companion object {
            /** piece-on(name, dx, dy, dz) 전용 팩토리  */
            fun pieceOn(pieceName: String?, dx: Int, dy: Int, dz: Int): Token {
                return Token(TokenType.PIECE_ON, dx, dy, dz, pieceName, 0)
            }
        }
    }
}