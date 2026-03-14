package core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

/**
 * ./script/*.cb 파일을 읽어서 Piece.Registry에 자동 등록한다.
 * <p>
 * 파일 형식:
 * 1줄: 이름
 * 2줄: score
 * 3줄~끝: Chessembly 행마 스크립트
 */
public final class PieceScriptLoader {

    private PieceScriptLoader() {
    }

    public static void loadAll() throws IOException {
        loadAll(Paths.get("./script"));
    }

    public static void loadAll(Path scriptDir) throws IOException {
        if (!Files.exists(scriptDir)) {
            Files.createDirectories(scriptDir);
            return;
        }

        if (!Files.isDirectory(scriptDir)) {
            throw new IOException("Script path is not a directory: " + scriptDir.toAbsolutePath());
        }

        try (Stream<Path> stream = Files.list(scriptDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".cb"))
                    .sorted()
                    .forEach(path -> {
                        try {
                            loadOne(path);
                        } catch (Exception e) {
                            throw new RuntimeException("Failed to load piece script: " + path, e);
                        }
                    });
        } catch (RuntimeException e) {
            if (e.getCause() instanceof IOException io) {
                throw io;
            }
            throw e;
        }
    }

    public static Piece.PieceKind loadOne(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);

        if (lines.size() < 4) {
            throw new IOException("Invalid .cb file (need at least 4 lines): " + path);
        }

        String name = lines.get(0).trim();
        if (name.isEmpty()) {
            throw new IOException("Piece name is empty: " + path);
        }

        String scoreLine = lines.get(1).trim();
        int score;
        try {
            score = Integer.parseInt(scoreLine);
        } catch (NumberFormatException e) {
            throw new IOException("Invalid score in " + path + ": " + scoreLine, e);
        }

        int promotableLineIndex = -1;
        boolean promotable = false;

        for (int i = 2; i < lines.size(); i++) {
            String line = lines.get(i).trim().toLowerCase();
            if ("true".equals(line) || "false".equals(line)) {
                promotableLineIndex = i;
                promotable = Boolean.parseBoolean(line);
                break;
            }
        }

        if (promotableLineIndex == -1) {
            throw new IOException("Missing promotable flag (true/false) in " + path);
        }

        String script = String.join("\n", lines.subList(2, promotableLineIndex)).trim();
        if (script.isEmpty()) {
            throw new IOException("Piece script is empty: " + path);
        }

        List<String> promotionTargets = lines.subList(promotableLineIndex + 1, lines.size()).stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        if (promotable && promotionTargets.isEmpty()) {
            throw new IOException("Promotable piece must have at least one promotion target: " + path);
        }

        if (!promotable && !promotionTargets.isEmpty()) {
            throw new IOException("Non-promotable piece cannot have promotion targets: " + path);
        }

        return Piece.Registry.register(
                name,
                score,
                script,
                promotable,
                promotionTargets,
                promotable ? 8 : 0
        );
    }
}