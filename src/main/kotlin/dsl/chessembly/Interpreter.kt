package dsl.chessembly

import dsl.chessembly.AST.*
import dsl.chessembly.BuiltinOps.BoardState
import java.util.*
import java.util.function.Consumer


/**
 * Interpreter — Chessembly 토큰 리스트를 실행하여 Activation 목록을 생성한다.
 * Rust의 Interpreter::execute()를 1:1 포팅.
 *
 * 핵심 동작:
 * - 앵커(Anchor): 식 연쇄 내 누적 오프셋. 세미콜론(;)에서 초기화.
 * - 종료(Termination): 일반 식이 false → 현재 체인 스킵.
 * - 스코프({ }): 앵커 저장/복원 + 실패 격리.
 * - 제어식(while, jmp, jne, not, label): false여도 체인 종료하지 않음.
 */
class Interpreter {
    private var tokens: MutableList<Token> = ArrayList<Token>()
    private var debug = false

    /** 디버그 로그 수신자. null이면 System.out 사용  */
    private var logger: Consumer<String?>? = null

    fun setDebug(enabled: Boolean) {
        this.debug = enabled
    }

    /** 디버그 로그를 받을 콜백 설정. null 설정 시 System.out으로 폴백.  */
    fun setLogger(logger: Consumer<String?>?) {
        this.logger = logger
    }

    private fun log(msg: String?) {
        if (logger != null) logger!!.accept(msg)
        else println(msg)
    }

    /** 스크립트 파싱 (토큰화)  */
    fun parse(input: String) {
        tokens = Parser.parse(input)
    }

    /** 행마법 계산 실행  */
    fun execute(board: BoardState): MutableList<Activation?> {
        val activations: MutableList<Activation?> = ArrayList<Activation?>()
        var pc = 0

        // ── 라벨 사전 처리: 체인 인덱스 → (라벨명 → pc) ──
        val labels: MutableMap<Int?, MutableMap<String?, Int?>?> = HashMap<Int?, MutableMap<String?, Int?>?>()
        run {
            var chainIdx = 0
            var i = 0
            while (i < tokens.size) {
                val t = tokens[i]
                i++
                if (t.type == TokenType.SEMICOLON) {
                    chainIdx++
                } else if (t.type == TokenType.LABEL) {
                    labels.computeIfAbsent(chainIdx) { k: Int? -> HashMap<String?, Int?>() }!![t.strArg] = i
                }
            }
        }

        var chainIndex = 0
        var numOpenBrace = 0

        // 앵커 (기물 위치 기준 누적 오프셋)
        var anchorX = 0
        var anchorY = 0
        var anchorZ = 0

        // 실행 상태
        var lastValue = true

        // 펜딩 액션 태그
        val pendingTags: MutableList<ActionTag?> = ArrayList<ActionTag?>()

        // do...while 시작 위치
        var doIndex = -1

        // { } 스코프 스택: [anchorX, anchorY, anchorZ]
        val scopeStack: Deque<IntArray> = ArrayDeque<IntArray>()

        // 마지막 take 위치 (jump용)
        var lastTakePos: IntArray? = null // [dx, dy]

        while (pc < tokens.size) {
            val token = tokens[pc]

            if (debug) {
                log(
                    String.format(
                        "  [PC:%d] %s | Anchor(%d,%d,%d) | last=%b",
                        pc - 1, token, anchorX, anchorY, anchorZ, lastValue
                    )
                )
            }

            pc++

            // ── 종료 규칙: 일반 식이 false면 체인 스킵 ──
            val isExempt: Boolean
            when (token.type) {
                TokenType.WHILE, TokenType.JMP, TokenType.JNE, TokenType.NOT, TokenType.LABEL, TokenType.SEMICOLON, TokenType.CLOSE_BRACE -> isExempt =
                    true

                else -> isExempt = false
            }

            if (!lastValue && !isExempt) {
                // 현재 체인(;) 또는 스코프(}) 까지 스킵
                while (pc < tokens.size) {
                    val tt = tokens[pc].type
                    if (tt == TokenType.SEMICOLON) {
                        anchorX = 0
                        anchorY = 0
                        anchorZ = 0
                        pendingTags.clear()
                        doIndex = -1
                        lastTakePos = null
                        pc++
                        chainIndex++
                        break
                    } else if (tt == TokenType.CLOSE_BRACE) {
                        if (numOpenBrace > 0) {
                            numOpenBrace--
                            pc++
                            continue
                        }
                        if (!scopeStack.isEmpty()) {
                            val saved = scopeStack.pop()
                            anchorX = saved[0]
                            anchorY = saved[1]
                            anchorZ = saved[2]
                        }
                        pc++
                        break
                    } else if (tt == TokenType.OPEN_BRACE) {
                        numOpenBrace++
                        pc++
                    } else {
                        pc++
                    }
                }
                lastValue = true
                continue
            }

            when (token.type) {
                TokenType.SEMICOLON -> {
                    anchorX = 0
                    anchorY = 0
                    anchorZ = 0
                    lastValue = true
                    pendingTags.clear()
                    doIndex = -1
                    lastTakePos = null
                    chainIndex++
                }

                TokenType.OPEN_BRACE -> {
                    scopeStack.push(intArrayOf(anchorX, anchorY))
                    lastValue = true
                }

                TokenType.CLOSE_BRACE -> {
                    if (!scopeStack.isEmpty()) {
                        val saved = scopeStack.pop()
                        anchorX = saved[0]
                        anchorY = saved[1]
                        anchorZ = saved[2]
                    }
                    lastValue = true
                }

                TokenType.TAKE_MOVE -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (!board.inBounds(tx, ty, tz) || board.hasFriendly(tx, ty, tz)) {
                        lastValue = false
                    } else if (board.hasEnemy(tx, ty, tz)) {
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.TAKE_MOVE, pendingTags, null
                        )
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = false // 적 잡으면 체인 중단 신호
                    } else {
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.TAKE_MOVE, pendingTags, null
                        )
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = true
                    }
                }

                TokenType.MOVE -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (board.isEmpty(tx, ty, tz)) {
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.MOVE, pendingTags, null
                        )
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = true
                    } else {
                        lastValue = false
                    }
                }

                TokenType.TAKE -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (board.hasEnemy(tx, ty, tz)) {
                        lastTakePos = intArrayOf(anchorX + token.dx, anchorY + token.dy)
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.TAKE, pendingTags, null
                        )
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = true
                    } else {
                        // 적이 없으면 앵커만 이동
                        if (board.inBounds(tx, ty, tz) && !board.hasFriendly(tx, ty, tz)) {
                            anchorX += token.dx
                            anchorY += token.dy
                            anchorZ += token.dz
                            lastValue = true
                        } else {
                            lastValue = false
                        }
                    }
                }

                TokenType.JUMP -> {
                    // 앞의 take가 있으면 pop
                    if (!activations.isEmpty()
                        && activations.get(activations.size - 1)!!.moveType == MoveType.TAKE
                    ) {
                        activations.removeAt(activations.size - 1)
                    }
                    if (lastTakePos != null) {
                        val tx = board.pieceX + anchorX + token.dx
                        val ty = board.pieceY + anchorY + token.dy
                        val tz = board.pieceZ + anchorZ + token.dz
                        if (board.isEmpty(tx, ty, tz)) {
                            addActivation(
                                activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                                MoveType.JUMP, pendingTags, lastTakePos
                            )
                            anchorX += token.dx
                            anchorY += token.dy
                            anchorZ += token.dz
                            lastValue = true
                        } else {
                            lastValue = false
                        }
                    } else {
                        lastValue = false
                    }
                }

                TokenType.CATCH -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (board.hasEnemy(tx, ty, tz)) {
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.CATCH, pendingTags, null
                        )
                        lastValue = true
                    } else {
                        lastValue = false
                    }
                }

                TokenType.SHIFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (board.inBounds(tx, ty, tz) && !board.isEmpty(tx, ty, tz)) {
                        addActivation(
                            activations, anchorX + token.dx, anchorY + token.dy, anchorZ + token.dz,
                            MoveType.SHIFT, pendingTags, null
                        )
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = true
                    } else {
                        lastValue = false
                    }
                }

                TokenType.ANCHOR -> {
                    anchorX += token.dx
                    anchorY += token.dy
                    anchorZ += token.dz
                    lastValue = true
                }

                TokenType.OBSERVE -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = board.isEmpty(tx, ty, tz)
                }

                TokenType.PEEK -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    if (!board.inBounds(tx, ty, tz)) {
                        lastValue = false
                    } else {
                        // peek: 비어있든 기물이 있든 앵커 이동, 비어있으면 true
                        anchorX += token.dx
                        anchorY += token.dy
                        anchorZ += token.dz
                        lastValue = board.isEmpty(tx, ty, tz)
                    }
                }

                TokenType.ENEMY -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = board.hasEnemy(tx, ty, tz)
                }

                TokenType.FRIENDLY -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = board.hasFriendly(tx, ty, tz)
                }

                TokenType.PIECE_ON -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = board.hasPiece(tx, ty, tz, token.strArg)
                }

                TokenType.DANGER -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = board.isDanger(tx, ty, tz)
                }

                TokenType.IS_WHITE ->
                    lastValue = board.isWhite

                TokenType.IS_BLACK ->
                    lastValue = !board.isWhite

                TokenType.CHECK -> lastValue = board.inCheck
                TokenType.BOUND -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = !board.inBounds(tx, ty, tz)
                }

                TokenType.EDGE -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx < 0 || tx >= board.boardWidth || ty < 0 || ty >= board.boardHeight || tz<0 || tz>=board.boardDepth
                }

                TokenType.EDGE_UP -> {
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tz >= board.boardDepth
                }

                TokenType.EDGE_DOWN -> {
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tz < 0
                }

                TokenType.EDGE_TOP -> {
                    val ty = board.pieceY + anchorY + token.dy
                    lastValue = ty >= board.boardHeight
                }

                TokenType.EDGE_BOTTOM -> {
                    val ty = board.pieceY + anchorY + token.dy
                    lastValue = ty < 0
                }

                TokenType.EDGE_LEFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    lastValue = tx < 0
                }

                TokenType.EDGE_RIGHT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    lastValue = tx >= board.boardWidth
                }

                TokenType.CORNER -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = (tx < 0 || tx >= board.boardWidth)
                            && (ty < 0 || ty >= board.boardHeight)
                            && (tz < 0 || tz>=board.boardDepth)
                }

                TokenType.CORNER_UP_TOP_LEFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx < 0 && ty >= board.boardHeight && tz >= board.boardDepth
                }

                TokenType.CORNER_DOWN_TOP_LEFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx < 0 && ty >= board.boardHeight && tz < 0
                }

                TokenType.CORNER_UP_TOP_RIGHT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx >= board.boardWidth && ty >= board.boardHeight && tz >= board.boardDepth
                }

                TokenType.CORNER_DOWN_TOP_RIGHT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx >= board.boardWidth && ty >= board.boardHeight && tz < 0
                }

                TokenType.CORNER_UP_BOTTOM_LEFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx < 0 && ty < 0 && tz >= board.boardDepth
                }

                TokenType.CORNER_DOWN_BOTTOM_LEFT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx < 0 && ty < 0 && tz < 0
                }

                TokenType.CORNER_UP_BOTTOM_RIGHT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx >= board.boardWidth && ty < 0 && tz >= board.boardDepth
                }

                TokenType.CORNER_DOWN_BOTTOM_RIGHT -> {
                    val tx = board.pieceX + anchorX + token.dx
                    val ty = board.pieceY + anchorY + token.dy
                    val tz = board.pieceZ + anchorZ + token.dz
                    lastValue = tx >= board.boardWidth && ty < 0 && tz < 0
                }

                TokenType.PIECE -> lastValue = board.pieceName == token.strArg
                TokenType.IF_STATE -> {
                    val actual = board.getState(token.strArg)
                    lastValue = actual == token.intArg
                }

                TokenType.SET_STATE -> {
                    pendingTags.add(
                        ActionTag(
                            AST.ActionTagType.SET_STATE, token.strArg, token.intArg, null
                        )
                    )
                    lastValue = true
                }

                TokenType.SET_STATE_RESET -> {
                    if (!pendingTags.isEmpty()) pendingTags.removeAt(pendingTags.size - 1)
                    lastValue = true
                }

                TokenType.TRANSITION -> {
                    pendingTags.add(
                        ActionTag(
                            AST.ActionTagType.TRANSITION, "", 0, token.strArg
                        )
                    )
                    lastValue = true
                }

                TokenType.REPEAT -> {
                    val n = token.intArg
                    if (lastValue && n > 0) {
                        val target = if (pc > n) pc - n - 1 else 0
                        pc = target
                    }
                }

                TokenType.DO -> {
                    if (lastValue) {
                        doIndex = pc
                    }
                }

                TokenType.WHILE -> {
                    if (lastValue && doIndex >= 0) {
                        pc = doIndex
                    }
                    lastValue = true
                }

                TokenType.JMP -> {
                    if (lastValue) {
                        val chainLabels = labels.get(chainIndex)
                        if (chainLabels != null && chainLabels.containsKey(token.strArg)) {
                            pc = chainLabels.get(token.strArg)!!
                        }
                    }
                    lastValue = true
                }

                TokenType.JNE -> {
                    if (!lastValue) {
                        val chainLabels = labels.get(chainIndex)
                        if (chainLabels != null && chainLabels.containsKey(token.strArg)) {
                            pc = chainLabels.get(token.strArg)!!
                        }
                    }
                    lastValue = true
                }

                TokenType.LABEL -> {}
                TokenType.NOT -> lastValue = !lastValue
                TokenType.END -> lastValue = false
                else -> {}
            }
        }

        return activations
    }

    // ── 유틸 ──────────────────────────────────────────
    private fun addActivation(
        list: MutableList<Activation?>,
        dx: Int, dy: Int, dz: Int, moveType: MoveType,
        tags: MutableList<ActionTag?>?, catchTo: IntArray?
    ) {
        if (debug) {
            log(String.format("    → Activation(%d, %d, %d) %s", dx, dy, dz, moveType))
        }
        list.add(Activation(dx, dy, dz, moveType, tags, catchTo))
    }
}