package dsl.chessembly

/**
 * Lexer — Chessembly 스크립트를 토큰 스트림으로 변환한다.
 * Rust의 Lexer 구조체를 1:1 포팅.
 */
class Lexer(private val input: String?) { // Make input nullable
    private var pos = 0

    // ── 스캔 유틸 ────────────────────────────────────
    private fun skipWhitespace() {
        if (input == null) return
        while (pos < input.length && Character.isWhitespace(input[pos])) {
            pos++
        }
    }

    private fun skipComment() {
        if (input == null) return
        if (pos < input.length && input[pos] == '#') {
            while (pos < input.length && input[pos] != '\n') {
                pos++
            }
        }
    }

    private fun readWord(): String {
        if (input == null) return ""
        val start = pos
        while (pos < input.length) {
            val ch = input[pos]
            if (Character.isWhitespace(ch) || ";{}(),#".indexOf(ch) >= 0) break
            pos++
        }
        return input.substring(start, pos)
    }

    /**
     * `readArgs` 함수는 괄호로 묶인 인자 목록을 파싱한다.
     */

    private fun readArgs(): MutableList<String?> {
        skipWhitespace()
        if (input == null || pos >= input.length || input[pos] != '(') {
            return mutableListOf()
        }
        pos++ // consume '('
        val args: MutableList<String?> = ArrayList()
        val current = StringBuilder()
        var depth = 0

        while (pos < input.length) {
            val ch = input[pos]
            pos++
            if (ch == '(') {
                depth++
                current.append(ch)
            } else if (ch == ')') {
                if (depth == 0) {
                    val trimmed = current.toString().trim { it <= ' ' }
                    if (trimmed.isNotEmpty()) args.add(trimmed)
                    return args
                }
                depth--
                current.append(ch)
            } else if (ch == ',') {
                if (depth == 0) {
                    val trimmed = current.toString().trim { it <= ' ' }
                    if (trimmed.isNotEmpty()) args.add(trimmed)
                    current.setLength(0)
                } else {
                    current.append(ch)
                }
            } else {
                current.append(ch)
            }
        }
        return args
    }

    // ── 토큰 읽기 ───────────────────────────────────
    fun nextToken(): AST.Token? {
        if (input == null) return null
        while (true) {
            skipWhitespace()
            skipComment()
            skipWhitespace()
            if (pos >= input.length) return null

            val ch = input[pos]
            if (ch == ';') {
                pos++
                return AST.Token(AST.TokenType.SEMICOLON)
            }
            if (ch == '{') {
                pos++
                return AST.Token(AST.TokenType.OPEN_BRACE)
            }
            if (ch == '}') {
                pos++
                return AST.Token(AST.TokenType.CLOSE_BRACE)
            }
            if (ch == '#') {
                skipComment()
                continue
            }

            val word = readWord()
            if (word.isEmpty()) {
                pos++
                continue
            }

            val args = readArgs()
            return buildToken(word, args)
        }
    }

    /** 모든 토큰을 리스트로 반환  */
    fun tokenizeAll(): MutableList<AST.Token> {
        if (input.isNullOrBlank()) {
            return mutableListOf()
        }
        val tokens: MutableList<AST.Token> = ArrayList()
        var token: AST.Token?
        while (nextToken().also { token = it } != null) {
            tokens.add(token!!) // token is guaranteed non-null here by the while condition
        }
        return tokens
    }

    private fun buildToken(word: String, args: MutableList<String?>): AST.Token {
        val p: IntArray
        when (word) {
            "take-move" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.TAKE_MOVE, p[0], p[1], p[2])
            }

            "move" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.MOVE, p[0], p[1], p[2])
            }

            "take" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.TAKE, p[0], p[1], p[2])
            }

            "catch" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CATCH, p[0], p[1], p[2])
            }

            "shift" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.SHIFT, p[0], p[1], p[2])
            }

            "jump" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.JUMP, p[0], p[1], p[2])
            }

            "anchor" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.ANCHOR, p[0], p[1], p[2])
            }

            "observe" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.OBSERVE, p[0], p[1], p[2])
            }

            "peek" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.PEEK, p[0], p[1], p[2])
            }

            "enemy" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.ENEMY, p[0], p[1], p[2])
            }

            "friendly" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.FRIENDLY, p[0], p[1], p[2])
            }

            "piece-on" -> {
                if (args.size >= 3) return AST.Token.pieceOn(
                    args[0],
                    Companion.parseInt(args[1]), // x
                    Companion.parseInt(args[2]), // y
                    Companion.parseInt(args[3])  // z
                )
                return AST.Token(AST.TokenType.END)
            }

            "danger" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.DANGER, p[0], p[1], p[2])
            }

            "is-white" -> {
                return AST.Token(AST.TokenType.IS_WHITE)
            }

            "is-black" -> {
                return AST.Token(AST.TokenType.IS_BLACK)
            }

            "check" -> return AST.Token(AST.TokenType.CHECK)
            "bound" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.BOUND, p[0], p[1], p[2])
            }

            "edge" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.EDGE, p[0], p[1], p[2])
            }

            "edge-top" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.EDGE_TOP, p[0], p[1], p[2])
            }

            "edge-bottom" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.EDGE_BOTTOM, p[0], p[1], p[2])
            }

            "edge-left" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.EDGE_LEFT, p[0], p[1], p[2])
            }

            "edge-right" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.EDGE_RIGHT, p[0], p[1], p[2])
            }

            "corner" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER, p[0], p[1], p[2])
            }

            "corner-up-top-left" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_UP_TOP_LEFT, p[0], p[1], p[2])
            }

            "corner-up-top-right" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_UP_TOP_RIGHT, p[0], p[1], p[2])
            }

            "corner-up-bottom-left" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_UP_BOTTOM_LEFT, p[0], p[1], p[2])
            }

            "corner-up-bottom-right" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_UP_BOTTOM_RIGHT, p[0], p[1], p[2])
            }

            "corner-down-top-left" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_DOWN_TOP_LEFT, p[0], p[1], p[2])
            }

            "corner-down-top-right" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_DOWN_TOP_RIGHT, p[0], p[1], p[2])
            }

            "corner-down-bottom-left" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_DOWN_BOTTOM_LEFT, p[0], p[1], p[2])
            }

            "corner-down-bottom-right" -> {
                p = xyz(args)
                return AST.Token(AST.TokenType.CORNER_DOWN_BOTTOM_RIGHT, p[0], p[1], p[2])
            }

            "piece" -> {
                if (args.isNotEmpty()) return AST.Token(AST.TokenType.PIECE, args[0])
                return AST.Token(AST.TokenType.END)
            }

            "if-state" -> {
                if (args.size >= 2) return AST.Token(
                    AST.TokenType.IF_STATE,
                    args[0],
                    Companion.parseInt(args[1])
                )
                return AST.Token(AST.TokenType.END)
            }

            "set-state" -> {
                if (args.size >= 2) return AST.Token(
                    AST.TokenType.SET_STATE,
                    args[0],
                    Companion.parseInt(args[1])
                )
                return AST.Token(AST.TokenType.SET_STATE_RESET)
            }

            "transition" -> {
                if (args.isNotEmpty()) return AST.Token(AST.TokenType.TRANSITION, args[0])
                return AST.Token(AST.TokenType.END)
            }

            "repeat" -> return AST.Token(
                AST.TokenType.REPEAT, 0, 0, 0, null,
                if (args.isNotEmpty()) Companion.parseInt(args[0]) else 1
            )

            "do" -> return AST.Token(AST.TokenType.DO)
            "while" -> return AST.Token(AST.TokenType.WHILE)
            "jmp" -> {
                if (args.isNotEmpty()) return AST.Token(AST.TokenType.JMP, args[0])
                return AST.Token(AST.TokenType.END)
            }

            "jne" -> {
                if (args.isNotEmpty()) return AST.Token(AST.TokenType.JNE, args[0])
                return AST.Token(AST.TokenType.END)
            }

            "label" -> {
                if (args.isNotEmpty()) return AST.Token(AST.TokenType.LABEL, args[0])
                return AST.Token(AST.TokenType.END)
            }


            "not" -> return AST.Token(AST.TokenType.NOT)
            "end" -> return AST.Token(AST.TokenType.END)
            else -> return AST.Token(AST.TokenType.END)
        }
    }

    companion object {
        // ── 토큰 빌드 ───────────────────────────────────
        private fun parseInt(s: String?): Int { // Changed to String?
            if (s == null) return 0 // Handle null input
            try {
                return s.trim { it <= ' ' }.toInt()
            } catch (e: NumberFormatException) {
                return 0
            }
        }

        private fun xyz(args: MutableList<String?>): IntArray {
            // Access args safely, provide default 0 if index out of bounds or element is null
            val x = if (args.size > 0) parseInt(args[0]) else 0
            val y = if (args.size > 1) parseInt(args[1]) else 0
            val z = if (args.size > 2) parseInt(args[2]) else 0
            return intArrayOf(x, y, z)
        }
    }
}
