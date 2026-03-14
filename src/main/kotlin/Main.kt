import core.GameState
import core.Move
import core.Piece
import core.PieceScriptLoader
import java.io.IOException

fun main() {
    try {
        PieceScriptLoader.loadAll()
    } catch (e: IOException) {
        println("Failed to load piece scripts: " + e.message)
        return
    }

    val gameState = GameState.newDefault()
    gameState.setupInitialPosition()

    println("Chesstack3D CLI")
    println("Enter 'help' for a list of commands.")

    while (gameState.checkVictory() == Move.GameResult.ONGOING) {
        printState(gameState)
        print("Enter command: ")
        val input = readlnOrNull()?.trim()?.split(" ") ?: continue

        if (input.isEmpty()) continue

        val command = input[0].lowercase()
        val args = input.drop(1)

        try {
            when (command) {
                "help" -> printHelp()
                "board" -> printBoard(gameState)
                "view" -> {
                    if (args.size != 1) {
                        println("Usage: view <layer>")
                        continue
                    }
                    val layer = args[0].toIntOrNull()
                    if (layer == null || layer !in 1..8) {
                        println("Invalid layer number. Please enter a number between 1 and 8.")
                        continue
                    }
                    printBoard(gameState, layer - 1)
                }
                "pocket" -> printPocket(gameState)
                "moves" -> {
                    if (args.size != 1) {
                        println("Usage: moves <square>")
                        continue
                    }
                    val square = Move.Square.fromNotation(args[0])
                    if (square == null) {
                        println("Invalid square notation.")
                        continue
                    }
                    printLegalMoves(gameState, square)
                }
                "place" -> {
                    if (args.size != 2) {
                        println("Usage: place <piece> <square>")
                        continue
                    }
                    val pieceKind = Piece.Registry.get(args[0])
                    if (pieceKind == null) {
                        println("Unknown piece kind.")
                        continue
                    }
                    val square = Move.Square.fromNotation(args[1])
                    if (square == null) {
                        println("Invalid square notation.")
                        continue
                    }
                    gameState.placePiece(gameState.turn, pieceKind, square)
                    gameState.endTurn()
                }
                "move" -> {
                    if (args.size != 2) {
                        println("Usage: move <from> <to>")
                        continue
                    }
                    val from = Move.Square.fromNotation(args[0])
                    val to = Move.Square.fromNotation(args[1])
                    if (from == null || to == null) {
                        println("Invalid square notation.")
                        continue
                    }
                    val pieceId = gameState.board.get(from)
                    if (pieceId == null) {
                        println("No piece at the source square.")
                        continue
                    }
                    val legalMoves = gameState.getLegalMoves(pieceId)
                    val move = legalMoves.find { it.from == from && it.to == to }
                    if (move == null) {
                        println("Invalid move.")
                        continue
                    }
                    gameState.movePieceByLegalMove(move)
                    if (gameState.getPiece(pieceId)?.canMove() == false) {
                        gameState.endTurn()
                    }
                }
                "end" -> {
                    if (gameState.isActionTaken || gameState.activePiece != null) {
                        gameState.endTurn()
                    } else {
                        println("No action taken in this turn.")
                    }
                }
                "quit" -> return
                else -> println("Unknown command. Enter 'help' for a list of commands.")
            }
        } catch (e: IllegalStateException) {
            println("Error: ${e.message}")
        }
    }

    println("Game over: ${gameState.checkVictory()}")
}

fun printState(gameState: GameState) {
    println("Turn: ${if (gameState.turn == 0) "White" else "Black"}")
    if (gameState.activePiece != null) {
        val piece = gameState.getPiece(gameState.activePiece)
        if (piece != null) {
            println("Active piece: ${piece.kind.name()} at ${piece.pos?.toNotation()} with ${piece.moveStack} move stack")
        }
    }
    // Default state does not print the board anymore, only the prompt does.
    // printBoard(gameState) 
    printPocket(gameState)
}

fun printBoard(gameState: GameState, layer: Int? = null) {
    println("Board:")
    val board = Array(8) { Array(8) { Array(8) { " . " } } }
    for ((sq, pieceId) in gameState.board.entries()) {
        val piece = gameState.getPiece(pieceId)
        if (piece != null && sq != null) {
            val notation = (if (piece.isWhite) "W" else "B") + piece.effectiveKind().name().first().uppercase()
            board[sq.z][sq.y][sq.x] = " $notation "
        }
    }

    if (layer != null) {
        printBoardLayer(board, layer)
    } else {
        for (z in 7 downTo 0) {
            printBoardLayer(board, z)
        }
    }
}

fun printBoardLayer(board: Array<Array<Array<String>>>, z: Int) {
    println("Layer ${z + 1}:")
    for (y in 7 downTo 0) {
        print("${y + 1} ")
        for (x in 0..7) {
            print(board[z][y][x])
        }
        println()
    }
    println("   a  b  c  d  e  f  g  h")
}


fun printPocket(gameState: GameState) {
    println("Pockets:")
    for (player in 0..1) {
        val side = if (player == 0) "White" else "Black"
        val pocket = gameState.getPocket(player)
        val pocketStr = pocket.joinToString(", ") { it.kind.name() }
        println("$side: $pocketStr")
    }
}

fun printLegalMoves(gameState: GameState, square: Move.Square) {
    val moves = gameState.getLegalMovesAt(square)
    if (moves.isEmpty()) {
        println("No legal moves for the piece at ${square.toNotation()}")
        return
    }
    println("Legal moves for piece at ${square.toNotation()}:")
    for (move in moves) {
        if (move.to != null) {
            println("- ${move.to}")
        }
    }
}

fun printHelp() {
    println("Available commands:")
    println("  help              - Show this help message.")
    println("  board             - Print the entire board state.")
    println("  view <layer>      - Print a specific layer of the board (e.g., 'view 1').")
    println("  pocket            - Print the pocket contents.")
    println("  moves <square>    - Show legal moves for a piece at the given square (e.g., 'moves e22').")
    println("  place <piece> <square> - Place a piece from the pocket onto the board (e.g., 'place pawn e41').")
    println("  move <from> <to>  - Move a piece on the board (e.g., 'move e22 e42').")
    println("  end               - End the current turn.")
    println("  quit              - Quit the game.")
}
