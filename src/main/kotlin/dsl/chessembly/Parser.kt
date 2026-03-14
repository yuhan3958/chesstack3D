package dsl.chessembly


/**
 * Parser — Lexer를 감싸서 스크립트 문자열 → 토큰 리스트 변환 제공.
 * Chessembly는 플랫한 토큰 기반 언어이므로 별도 AST 트리 구성 없이 토큰 리스트를 그대로 사용한다.
 */
object Parser {
    /**
     * 스크립트 문자열을 파싱하여 토큰 리스트를 반환한다.
     */
    fun parse(script: String): MutableList<AST.Token> {
        return Lexer(script).tokenizeAll();
    }
}