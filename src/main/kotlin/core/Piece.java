package core;

import java.util.*;

/**
 * Piece — 기물 정의(PieceKind), 기물 스펙(PieceSpec), 기물 데이터(PieceData)
 * 외부에서 기물 이름, 점수, Chessembly 스크립트를 등록 가능하게 만든 버전.
 */
public final class Piece {

    private Piece() {}

    // ── PieceKind ─────────────────────────────────────
    // enum 대신 런타임 등록 가능한 클래스로 변경

    public static final class PieceKind {
        private final String name;
        private final int score;
        private final String Script;
        private final boolean promotable;
        private final List<String> promotionTargets;
        private final int maxPromotionStun;

        public PieceKind(
                String name,
                int score,
                String Script,
                boolean promotable,
                List<String> promotionTargets,
                int maxPromotionStun
        ) {
            this.name = Objects.requireNonNull(name).toLowerCase(Locale.ROOT);
            this.score = score;
            this.Script = Script == null ? "" : Script;
            this.promotable = promotable;
            this.promotionTargets = promotionTargets == null
                    ? Collections.emptyList()
                    : List.copyOf(promotionTargets);
            this.maxPromotionStun = maxPromotionStun;
        }

        public String name() { return name; }
        public int score() { return score; }

        public boolean canPromote() {
            return promotable;
        }

        public List<String> promotionTargets() {
            return promotionTargets;
        }

        public boolean isPromotionSquare(Move.Square sq, boolean isWhite) {
            if (!canPromote()) return false;
            return isWhite ? sq.getY() == 7 : sq.getY() == 0;
        }

        public int distanceToPromotion(Move.Square sq, boolean isWhite) {
            if (!canPromote()) return 0;
            return isWhite ? 7 - sq.getY() : sq.getY();
        }

        public int maxPromotionStun() {
            return maxPromotionStun;
        }

        public String chessemblyScript(boolean isWhite) {
            return Script;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    // ── Piece Registry ────────────────────────────────

    public static final class Registry {
        private static final Map<String, PieceKind> KINDS = new LinkedHashMap<>();

        private Registry() {}

        public static PieceKind register(PieceKind kind) {
            String key = kind.name();
            if (KINDS.containsKey(key)) {
                throw new IllegalArgumentException("Piece kind already registered: " + key);
            }
            KINDS.put(key, kind);
            return kind;
        }

        // This is the corrected register method
        public static PieceKind register(
                String name,
                int score,
                String script,
                boolean promotable,
                List<String> promotionTargets,
                int maxPromotionStun
        ) {
            return register(new PieceKind(
                    name, score, script,
                    promotable, promotionTargets, maxPromotionStun
            ));
        }

        public static PieceKind get(String name) {
            if (name == null) return null;
            return KINDS.get(name.toLowerCase(Locale.ROOT));
        }

        public static PieceKind require(String name) {
            PieceKind kind = get(name);
            if (kind == null) {
                throw new IllegalArgumentException("Unknown piece kind: " + name);
            }
            return kind;
        }

        public static boolean contains(String name) {
            return get(name) != null;
        }

        public static Collection<PieceKind> all() {
            return Collections.unmodifiableCollection(KINDS.values());
        }

        public static void clear() {
            KINDS.clear();
        }
    }

    // ── PieceSpec (포켓용 기물 스펙) ──────────────────

    public static final class PieceSpec {
        public final PieceKind kind;

        public PieceSpec(PieceKind kind) {
            this.kind = Objects.requireNonNull(kind);
        }

        public int score() { return kind.score(); }

        @Override
        public String toString() { return kind.name(); }
    }

    // ── PieceData (보드 위 기물) ──────────────────────

    public static final class PieceData {
        public final String id;
        public PieceKind kind;
        public final int owner; // 0=백, 1=흑
        public Move.Square pos; // null이면 포켓
        public int stun;
        public int moveStack;
        public boolean isRoyal;
        public PieceKind disguise; // nullable

        public PieceData(String id, PieceKind kind, int owner) {
            this.id = Objects.requireNonNull(id);
            this.kind = Objects.requireNonNull(kind);
            this.owner = owner;
            this.pos = null;
            this.stun = 0;
            this.moveStack = 0;
            this.isRoyal = false;
            this.disguise = null;
        }

        /** 실제 행마에 사용되는 기물 종류 (위장 고려) */
        public PieceKind effectiveKind() {
            return disguise != null ? disguise : kind;
        }

        public int score() { return kind.score(); }

        public boolean canMove() {
            return stun == 0 && moveStack > 0;
        }

        public boolean isWhite() {
            return owner == 0;
        }

        /** 깊은 복사 */
        public PieceData copy() {
            PieceData c = new PieceData(id, kind, owner);
            c.pos = pos;
            c.stun = stun;
            c.moveStack = moveStack;
            c.isRoyal = isRoyal;
            c.disguise = disguise;
            return c;
        }

        @Override
        public String toString() {
            return kind.name() + "(" + id + ") @" + pos
                    + " stun=" + stun + " ms=" + moveStack
                    + (isRoyal ? " ROYAL" : "");
        }
    }
}