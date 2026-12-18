package main;

// RULES OF CHESS
public class Rules {

    // PIECE CODES
    // A white piece is stored as a positive number, a black piece as the same number negative, O is empty square
    public static final int EMPTY = 0;
    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;

    public static final int WHITE = 0;
    public static final int BLACK = 1;

    // MOVE TYPES
    // getMoveType() returns one of these, so the caller knows what else has to happen on the board
    public static final int NO_MOVE = 0;       // the piece can't go there
    public static final int NORMAL = 1;        // normal move (captures whatever stands on the target)
    public static final int EN_PASSANT = 2;    // pawn captures the pawn standing next to it
    public static final int CASTLE_SHORT = 3;  // king goes 2 right, rook jumps over it
    public static final int CASTLE_LONG = 4;   // king goes 2 left, rook jumps over it

    // Scratch board used by isLegalMove() to try a move without touching the real board
    static int[][] testBoard = new int[8][8];

    //HELPERS

    // Color of a (non-empty) piece code
    static int colorOf(int code) {
        return (code > 0) ? WHITE : BLACK;
    }

    // Type of a piece code without its color (PAWN ... KING)
    static int typeOf(int code) {
        return Math.abs(code);
    }

    // Builds the code of a piece from its type and color
    static int makePiece(int type, int color) {
        return (color == WHITE) ? type : -type;
    }

    static boolean isWithinBoard(int col, int row) {
        return col >= 0 && col <= 7 && row >= 0 && row <= 7;
    }

    // true if a piece of the other color stands on this code
    static boolean isEnemy(int code, int color) {
        return code != EMPTY && colorOf(code) != color;
    }

    // A piece can land on a square that is empty or holds an enemy piece (never on its own piece)
    static boolean isValidSquare(int[][] b, int col, int row, int color) {
        int target = b[row][col];
        if (target == EMPTY) {
            return true;
        }
        else if (colorOf(target) != color) {
            return true;
        }
        else {
            return false;
        }
    }

    // true if the square exists and nothing stands on it
    static boolean isSquareEmpty(int[][] b, int col, int row) {
        return isWithinBoard(col, row) && b[row][col] == EMPTY;
    }

    // Direction of one step from "from" towards "to": -1, 0 or +1
    static int stepTowards(int from, int to) {
        if (to > from) {
            return 1;
        }
        else if (to < from) {
            return -1;
        }
        else {
            return 0;
        }
    }

    /* recursive ftn: walks from (col,row) one step at a time towards the target.
     Returns true if every square b/w them is empty (the target itself is not checked).
     Works for straight lines and diagonals. Only call it when start and target are different
     squares on the same line, otherwise it would never reach the target.*/
    static boolean isPathClear(int[][] b, int col, int row, int targetCol, int targetRow, int stepCol, int stepRow) {
        int nextCol = col + stepCol;
        int nextRow = row + stepRow;

        if (nextCol == targetCol && nextRow == targetRow) {
            return true;                       // reached the target: nothing was in the way
        }
        if (b[nextRow][nextCol] != EMPTY) {
            return false;                      // a piece blocks the path
        }
        return isPathClear(b, nextCol, nextRow, targetCol, targetRow, stepCol, stepRow);
    }

    // Copies every square of one board into another 
    static void copyBoard(int[][] source, int[][] target) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                target[row][col] = source[row][col];
            }
        }
    }

    //MOVEMENT OF EACH PIECE

    // Can the piece on (fromCol,fromRow) go to (toCol,toRow)? Returns the move type (NO_MOVE if not).
    // A switch on the piece type picks the right rule.
    static int getMoveType(int[][] b, int fromCol, int fromRow, int toCol, int toRow) {
        int code = b[fromRow][fromCol];
        if (code == EMPTY) {
            return NO_MOVE;
        }
        int color = colorOf(code);

        switch (typeOf(code)) {
            case PAWN:
                return pawnMove(b, fromCol, fromRow, toCol, toRow, color);
            case KNIGHT:
                return knightMove(b, fromCol, fromRow, toCol, toRow, color);
            case BISHOP:
                return bishopMove(b, fromCol, fromRow, toCol, toRow, color);
            case ROOK:
                return rookMove(b, fromCol, fromRow, toCol, toRow, color);
            case QUEEN:
                return queenMove(b, fromCol, fromRow, toCol, toRow, color);
            case KING:
                return kingMove(b, fromCol, fromRow, toCol, toRow, color);
            default:
                return NO_MOVE;
        }
    }

    static int pawnMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        if (isWithinBoard(toCol, toRow) == false || (toCol == fromCol && toRow == fromRow)) {
            return NO_MOVE;
        }

        // White pawns move up the screen (row - 1), black pawns move down (row + 1)
        int moveValue = (color == WHITE) ? -1 : 1;
        int target = b[toRow][toCol];

        // 1 square forward, only onto an empty square
        if (toCol == fromCol && toRow == fromRow + moveValue && target == EMPTY) {
            return NORMAL;
        }

        // 2 squares forward on its first move, if both squares are empty
        if (toCol == fromCol && toRow == fromRow + moveValue * 2 && target == EMPTY
                && Main.moved[fromRow][fromCol] == false
                && isPathClear(b, fromCol, fromRow, toCol, toRow, 0, moveValue)) {
            return NORMAL;
        }

        // Diagonal capture of an enemy piece
        if (Math.abs(toCol - fromCol) == 1 && toRow == fromRow + moveValue && isEnemy(target, color)) {
            return NORMAL;
        }

        // En passant: the enemy pawn next to us has just moved two squares
        if (Math.abs(toCol - fromCol) == 1 && toRow == fromRow + moveValue) {
            int besideCode = b[fromRow][toCol];
            if (isEnemy(besideCode, color) && Main.twoStepped[fromRow][toCol]) {
                return EN_PASSANT;
            }
        }
        return NO_MOVE;
    }

    static int knightMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        if (isWithinBoard(toCol, toRow)) {
            // A knight jumps in an L: 1 and 2 squares, so the product of the distances is 2
            if (Math.abs(toCol - fromCol) * Math.abs(toRow - fromRow) == 2) {
                if (isValidSquare(b, toCol, toRow, color)) {
                    return NORMAL;
                }
            }
        }
        return NO_MOVE;
    }

    static int bishopMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        if (isWithinBoard(toCol, toRow) && (toCol != fromCol || toRow != fromRow)) {
            // Diagonal: moves the same distance in columns and rows
            if (Math.abs(toCol - fromCol) == Math.abs(toRow - fromRow)) {
                if (isValidSquare(b, toCol, toRow, color)
                        && isPathClear(b, fromCol, fromRow, toCol, toRow,
                                       stepTowards(fromCol, toCol), stepTowards(fromRow, toRow))) {
                    return NORMAL;
                }
            }
        }
        return NO_MOVE;
    }

    static int rookMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        if (isWithinBoard(toCol, toRow) && (toCol != fromCol || toRow != fromRow)) {
            // Straight line: either the column or the row stays the same
            if (toCol == fromCol || toRow == fromRow) {
                if (isValidSquare(b, toCol, toRow, color)
                        && isPathClear(b, fromCol, fromRow, toCol, toRow,
                                       stepTowards(fromCol, toCol), stepTowards(fromRow, toRow))) {
                    return NORMAL;
                }
            }
        }
        return NO_MOVE;
    }

    static int queenMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        // A queen moves like a rook or like a bishop
        if (rookMove(b, fromCol, fromRow, toCol, toRow, color) == NORMAL) {
            return NORMAL;
        }
        if (bishopMove(b, fromCol, fromRow, toCol, toRow, color) == NORMAL) {
            return NORMAL;
        }
        return NO_MOVE;
    }

    static int kingMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int color) {
        if (isWithinBoard(toCol, toRow) == false) {
            return NO_MOVE;
        }
        int colDiff = Math.abs(toCol - fromCol);
        int rowDiff = Math.abs(toRow - fromRow);

        // One step straight or one step diagonal
        if (colDiff + rowDiff == 1 || colDiff * rowDiff == 1) {
            if (isValidSquare(b, toCol, toRow, color)) {
                return NORMAL;
            }
        }

        // Castling: only if the king has never moved
        if (Main.moved[fromRow][fromCol] == false && toRow == fromRow) {
            // Short castle: the 2 squares to the right are empty, unmoved rook on the 3rd
            if (toCol == fromCol + 2
                    && isSquareEmpty(b, fromCol + 1, fromRow) && isSquareEmpty(b, fromCol + 2, fromRow)
                    && isUnmovedRook(b, fromCol + 3, fromRow, color)) {
                return CASTLE_SHORT;
            }
            // Long castle: the 3 squares to the left are empty, unmoved rook on the 4th
            if (toCol == fromCol - 2
                    && isSquareEmpty(b, fromCol - 1, fromRow) && isSquareEmpty(b, fromCol - 2, fromRow)
                    && isSquareEmpty(b, fromCol - 3, fromRow)
                    && isUnmovedRook(b, fromCol - 4, fromRow, color)) {
                return CASTLE_LONG;
            }
        }
        return NO_MOVE;
    }

    // Is there a rook of this color on the square that has never moved? (needed for castling)
    static boolean isUnmovedRook(int[][] b, int col, int row, int color) {
        return isWithinBoard(col, row)
                && b[row][col] == makePiece(ROOK, color)
                && Main.moved[row][col] == false;
    }

    // Makes a move on the given board.
    // moveRook = false is used when only testing a move: the rook stays where it is then.
    static void applyMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow, int moveType, boolean moveRook) {
        int code = b[fromRow][fromCol];

        switch (moveType) {
            case EN_PASSANT:
                b[fromRow][toCol] = EMPTY;              // the captured pawn is beside us, not on the target
                break;
            case CASTLE_SHORT:
                if (moveRook) {
                    b[fromRow][fromCol + 1] = b[fromRow][fromCol + 3];
                    b[fromRow][fromCol + 3] = EMPTY;
                }
                break;
            case CASTLE_LONG:
                if (moveRook) {
                    b[fromRow][fromCol - 1] = b[fromRow][fromCol - 4];
                    b[fromRow][fromCol - 4] = EMPTY;
                }
                break;
            default:
                break;                                   // NORMAL: a captured piece is simply overwritten
        }

        b[fromRow][fromCol] = EMPTY;
        b[toRow][toCol] = code;
    }

    // CHECK, CHECKMATE, STALEMATE

    // Finds the king of a color. Returns {col, row}, or null if there is no such king.
    static int[] findKing(int[][] b, int color) {
        int kingCode = makePiece(KING, color);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (b[row][col] == kingCode) {
                    int[] position = {col, row};
                    return position;
                }
            }
        }
        return null;
    }

    // Can any enemy piece reach this color's king on board b?
    static boolean isKingInDanger(int[][] b, int color) {
        int[] king = findKing(b, color);
        if (king == null) {
            return false;
        }
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (isEnemy(b[row][col], color)
                        && getMoveType(b, col, row, king[0], king[1]) != NO_MOVE) {
                    return true;
                }
            }
        }
        return false;
    }

    // Legal = the piece can move there AND its own king is not in check afterwards.
    // The move is tried on a copy of the board, so b itself never changes.
    static boolean isLegalMove(int[][] b, int fromCol, int fromRow, int toCol, int toRow) {
        int moveType = getMoveType(b, fromCol, fromRow, toCol, toRow);
        if (moveType == NO_MOVE) {
            return false;
        }
        int color = colorOf(b[fromRow][fromCol]);

        copyBoard(b, testBoard);
        applyMove(testBoard, fromCol, fromRow, toCol, toRow, moveType, false);
        return isKingInDanger(testBoard, color) == false;
    }

    // Does this color have at least one legal move? Tries every piece on every square.
    static boolean hasLegalMove(int[][] b, int color) {
        for (int fromRow = 0; fromRow < 8; fromRow++) {
            for (int fromCol = 0; fromCol < 8; fromCol++) {
                int code = b[fromRow][fromCol];
                if (code == EMPTY || colorOf(code) != color) {
                    continue;                            // not one of this color's pieces
                }
                for (int toRow = 0; toRow < 8; toRow++) {
                    for (int toCol = 0; toCol < 8; toCol++) {
                        if (isLegalMove(b, fromCol, fromRow, toCol, toRow)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    // Stalemate: not in check, but no legal move at all -> draw
    static boolean isStalemate(int[][] b, int color) {
        return isKingInDanger(b, color) == false && hasLegalMove(b, color) == false;
    }
}
