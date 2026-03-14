package dsl.chessembly


/**
 * BuiltinOps — Chessembly 실행에 필요한 보드 상태(BoardState) 및 유틸리티.
 * Rust의 BoardState 구조체를 1:1 포팅.
 */
class BuiltinOps private constructor() {
    /** 보드 위 기물 정보  */
    class PieceInfo(val name: String, val isWhite: Boolean)

    /** 보드 상태 — 인터프리터가 행마법을 계산할 때 참조하는 외부 상태  */
    class BoardState(
        var boardWidth: Int, var boardHeight: Int, var boardDepth: Int, var pieceX: Int, var pieceY: Int, var pieceZ: Int,
        var pieceName: String?, var isWhite: Boolean,
    ) {
        /** (x,y,z) → PieceInfo  */
        val pieces = HashMap<Long?, PieceInfo?>()

        /** 전역 상태  */
        val state = HashMap<String?, Int?>()

        /** 위협 칸  */
        val dangerSquares = HashSet<Long?>()

        /** 체크 상태  */
        var inCheck: Boolean = false


        fun putPiece(x: Int, y: Int, z: Int, name: String, white: Boolean) {
            pieces[key(x, y, z)] = PieceInfo(name, white)
        }

        fun inBounds(x: Int, y: Int, z: Int): Boolean {
            return x in 0..<boardWidth && y in 0..< boardHeight && z in 0..< boardDepth
        }

        fun isEmpty(x: Int, y: Int, z: Int): Boolean {
            return inBounds(x, y, z) && !pieces.containsKey(key(x, y, z))
        }

        fun hasEnemy(x: Int, y: Int, z: Int): Boolean {
            val info = pieces[key(x, y, z)]
            return info != null && info.isWhite != this.isWhite
        }

        fun hasFriendly(x: Int, y: Int, z: Int): Boolean {
            val info = pieces[key(x, y, z)]
            return info != null && info.isWhite == this.isWhite
        }

        fun hasPiece(x: Int, y: Int, z: Int, pieceName: String?): Boolean {
            val info = pieces[key(x, y, z)]
            return info != null && info.name == pieceName
        }

        fun getState(k: String?): Int {
            return state.getOrDefault(k, 0)!!
        }

        fun isDanger(x: Int, y: Int, z: Int): Boolean {
            return dangerSquares.contains(key(x, y, z))
        }

        companion object {
            fun key(x: Int, y: Int, z: Int): Long {
                return (x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL)
            }
        }
    }
}