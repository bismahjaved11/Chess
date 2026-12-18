package main;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;


// Reads the starting position of the game from a text file (res/board.txt).
// Each of the 8 rows of the board is one line of 8 letters:
//   P = pawn, N = knight, B = bishop, R = rook, Q = queen, K = king, . = empty square
//   UPPERCASE = White, lowercase = Black
// Blank lines and lines starting with # are skipped.
// If the file is missing or broken, the standard starting position is used instead.
public class BoardFile {

    static final String BOARD_FILE = "res/board.txt";

    // Standard starting position, used when the file can't be used
    static final String[] DEFAULT_ROWS = {
            "rnbqkbnr",
            "pppppppp",
            "........",
            "........",
            "........",
            "........",
            "PPPPPPPP",
            "RNBQKBNR"
    };

    // Fills the board with the starting position from the file
    static void loadStartPosition(int[][] board) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(BOARD_FILE));
            String[] rows = new String[8];
            int rowCount = 0;
            String line;

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;                              // skip blank and comment lines
                }
                if (rowCount == 8) {
                    throw new IllegalArgumentException("it has more than 8 rows");
                }
                rows[rowCount] = line;
                rowCount++;
            }
            if (rowCount < 8) {
                throw new IllegalArgumentException("it has only " + rowCount + " rows, 8 are needed");
            }
            fillBoard(board, rows);
        }
        catch (FileNotFoundException e) {
            System.out.println(BOARD_FILE + " not found, using the standard starting position");
            fillBoard(board, DEFAULT_ROWS);
        }
        catch (IOException e) {
            System.out.println("Could not read " + BOARD_FILE + " (" + e.getMessage() + "), using the standard starting position");
            fillBoard(board, DEFAULT_ROWS);
        }
        catch (IllegalArgumentException e) {
            System.out.println(BOARD_FILE + " is not valid: " + e.getMessage() + ". Using the standard starting position");
            fillBoard(board, DEFAULT_ROWS);
        }
        finally {
            // Always close the file, whether reading worked or not
            if (reader != null) {
                try {
                    reader.close();
                }
                catch (IOException e) {
                    System.out.println("Could not close " + BOARD_FILE);
                }
            }
        }
    }

    // Turns 8 text rows into piece codes. Throws IllegalArgumentException if a row is wrong.
    static void fillBoard(int[][] board, String[] rows) {
        for (int row = 0; row < 8; row++) {
            String line = rows[row];
            if (line.length() != 8) {
                throw new IllegalArgumentException("row " + (row + 1) + " must have exactly 8 characters");
            }
            for (int col = 0; col < 8; col++) {
                board[row][col] = letterToPiece(line.charAt(col));
            }
        }
    }

    // Converts one letter of the file into a piece code
    static int letterToPiece(char letter) {
        int type;
        switch (Character.toLowerCase(letter)) {
            case '.':
                return Rules.EMPTY;
            case 'p':
                type = Rules.PAWN;
                break;
            case 'n':
                type = Rules.KNIGHT;
                break;
            case 'b':
                type = Rules.BISHOP;
                break;
            case 'r':
                type = Rules.ROOK;
                break;
            case 'q':
                type = Rules.QUEEN;
                break;
            case 'k':
                type = Rules.KING;
                break;
            default:
                throw new IllegalArgumentException("unknown letter '" + letter + "'");
        }

        if (Character.isUpperCase(letter)) {
            return Rules.makePiece(type, Rules.WHITE);
        }
        else {
            return Rules.makePiece(type, Rules.BLACK);
        }
    }
}
