package main;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;


public class Main {

    //  WINDOW 
    static final int WIDTH = 1100;
    static final int HEIGHT = 800;
    static final int FPS = 60;
    static final int SQUARE_SIZE = 100;
    static final int HALF_SQUARE_SIZE = SQUARE_SIZE / 2;

    static JPanel panel;

    // BOARD 
    static int[][] board = new int[8][8];       // the real position (confirmed moves only)
    static int[][] simBoard = new int[8][8];    // the position while a piece is being dragged (what is drawn)
    static boolean[][] moved = new boolean[8][8];       // has the piece on this square moved yet? (castling, pawn 2-step)
    static boolean[][] twoStepped = new boolean[8][8];  // pawn that just moved 2 squares (en passant)

    static int currentColor = Rules.WHITE;

    // MOUSE
    static int mouseX, mouseY;
    static boolean mousePressed;

    //PIECE BEING HELD 
    static int heldCol = -1, heldRow = -1;   // square the piece was picked up from (-1 = nothing held)
    static int heldCode = Rules.EMPTY;       // which piece it is
    static int hoverCol, hoverRow;           // square under the held piece right now
    static int dragX, dragY;                 // where the held piece is drawn (follows the mouse)
    static int moveType = Rules.NO_MOVE;     // what kind of move the hovered square would be
    static boolean canMove;                  // the piece can reach the hovered square
    static boolean validSquare;              // ...and it doesn't leave its own king in check

    // CAPTURED PIECES
    static int[] capturedByWhite = new int[16];   // black pieces taken by White
    static int capturedByWhiteCount = 0;
    static int[] capturedByBlack = new int[16];   // white pieces taken by Black
    static int capturedByBlackCount = 0;

    //PROMOTION 
    static final int[] PROMO_TYPES = {Rules.ROOK, Rules.KNIGHT, Rules.BISHOP, Rules.QUEEN};
    static final int PROMO_COL = 9;          // the choices are shown in column 9 (right panel)...
    static final int PROMO_FIRST_ROW = 2;    // ...in rows 2 to 5
    static boolean promotion;                // waiting for the player to pick a piece

    //MENU
    static boolean gameStarted = false;
    static final int START_X = 400, START_Y = 400, START_W = 300, START_H = 80;  // Start Game button

    //CHECK, CHECKMATE, STALEMATE
    static int checkedKingCol = -1, checkedKingRow = -1;   // king that is in check (-1 = none)
    static boolean gameover;     // true after checkmate or stalemate: the board stops accepting moves
    static boolean stalemate;

    public static void main(String[] args) {
        BoardFile.loadStartPosition(board);
        Rules.copyBoard(board, simBoard);
        Draw.loadImages();

        JFrame window = new JFrame("Chess");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // The drawing area: Swing calls paintComponent whenever the screen must be redrawn
        panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Draw.drawScreen((Graphics2D) g);
            }
        };
        panel.setPreferredSize(new Dimension(WIDTH, HEIGHT));
        panel.setBackground(Color.black);

        // Mouse: only remembers where it is and whether the button is down.
        // update() reads these values every frame.
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                mousePressed = true;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                mousePressed = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                mouseX = e.getX();
                mouseY = e.getY();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                mouseX = e.getX();
                mouseY = e.getY();
            }
        };
        panel.addMouseListener(mouse);
        panel.addMouseMotionListener(mouse);

        window.add(panel);
        window.pack();
        window.setResizable(false);
        window.setLocationRelativeTo(null);
        window.setVisible(true);

        runGameLoop();
    }

    // About 60 times a second: update the game, then ask Swing to redraw the screen
    static void runGameLoop() {
        boolean running = true;
        do {
            // Lock so the screen is never drawn while the board is being changed
            synchronized (Main.class) {
                update();
            }
            panel.repaint();

            try {
                Thread.sleep(1000 / FPS);
            }
            catch (InterruptedException e) {
                System.out.println("Game loop stopped");
                running = false;
            }
        } while (running);
    }

    // ONE FRAME OF THE GAME

    static void update() {
        if (gameStarted == false) {
            if (mousePressed && isInside(mouseX, mouseY, START_X, START_Y, START_W, START_H)) {
                gameStarted = true;
            }
            return;                                   // don't run the game while on the menu
        }

        // After checkmate or stalemate the game is over, so ignore all mouse input
        if (gameover) {
            return;
        }

        if (promotion) {
            promoting();
        }
        else {
            // MOUSE BUTTON IS PRESSED
            if (mousePressed) {
                if (heldCol == -1) {
                    pickUpPiece();                    // not holding anything yet
                }
                else {
                    simulate();                       // holding a piece: try the move under the mouse
                }
            }
            // MOUSE BUTTON IS RELEASED
            if (mousePressed == false && heldCol != -1) {
                if (validSquare) {
                    confirmMove();
                }
                else {
                    cancelMove();
                }
            }
        }
    }

    // If the mouse is on one of the current player's pieces, pick it up
    static void pickUpPiece() {
        // floorDiv rounds down, so a mouse left of / above the board gives -1, not 0
        int col = Math.floorDiv(mouseX, SQUARE_SIZE);
        int row = Math.floorDiv(mouseY, SQUARE_SIZE);

        if (Rules.isWithinBoard(col, row)) {
            int code = simBoard[row][col];
            if (code != Rules.EMPTY && Rules.colorOf(code) == currentColor) {
                heldCol = col;
                heldRow = row;
                heldCode = code;
                hoverCol = col;
                hoverRow = row;
                dragX = col * SQUARE_SIZE;
                dragY = row * SQUARE_SIZE;
                // Clear the result left over from the previous move, so a click
                // shorter than one frame can't "confirm" a move that never happened
                validSquare = false;
                canMove = false;
            }
        }
    }

    // Tries the move to the square under the mouse on simBoard (the real board is not touched)
    static void simulate() {
        canMove = false;
        validSquare = false;

        // Start again from the real position every frame, so a piece that was
        // "captured" or a rook that was moved while hovering comes back
        Rules.copyBoard(board, simBoard);

        // The held piece follows the mouse
        dragX = mouseX - HALF_SQUARE_SIZE;
        dragY = mouseY - HALF_SQUARE_SIZE;
        hoverCol = Math.floorDiv(dragX + HALF_SQUARE_SIZE, SQUARE_SIZE);
        hoverRow = Math.floorDiv(dragY + HALF_SQUARE_SIZE, SQUARE_SIZE);

        // Is the hovered square reachable?
        moveType = Rules.getMoveType(board, heldCol, heldRow, hoverCol, hoverRow);
        if (moveType != Rules.NO_MOVE) {
            canMove = true;
            Rules.applyMove(simBoard, heldCol, heldRow, hoverCol, hoverRow, moveType, true);

            // The move is only legal if it doesn't leave your own king in check
            // (covers moving into check, moving a pinned piece, and ignoring a check)
            if (Rules.isKingInDanger(simBoard, Rules.colorOf(heldCode)) == false) {
                validSquare = true;
            }
        }
    }

    // The mouse was released on a legal square: make the move for real
    static void confirmMove() {
        // Which piece (if any) was captured?
        int capturedCode = Rules.EMPTY;
        if (moveType == Rules.NORMAL) {
            capturedCode = board[hoverRow][hoverCol];
        }
        else if (moveType == Rules.EN_PASSANT) {
            capturedCode = board[heldRow][hoverCol];
        }
        if (capturedCode != Rules.EMPTY) {
            addCaptured(capturedCode);
        }

        Rules.copyBoard(simBoard, board);
        updateFlags();
        dragX = hoverCol * SQUARE_SIZE;
        dragY = hoverRow * SQUARE_SIZE;

        // A legal move never leaves your own king in check, so the old red square (if any) can go
        checkedKingCol = -1;
        checkedKingRow = -1;

        if (canPromote()) {
            promotion = true;                         // wait for the choice; promoting() calls finishTurn()
        }
        else {
            finishTurn();
        }
    }

    // The flags belong to the piece, so they move along with it
    static void updateFlags() {
        boolean pawnTwoStep = Rules.typeOf(heldCode) == Rules.PAWN && Math.abs(hoverRow - heldRow) == 2;

        moved[heldRow][heldCol] = false;              // the square it left is now empty
        twoStepped[heldRow][heldCol] = false;
        moved[hoverRow][hoverCol] = true;
        twoStepped[hoverRow][hoverCol] = pawnTwoStep;

        switch (moveType) {
            case Rules.EN_PASSANT:                    // the captured pawn's square is now empty
                moved[heldRow][hoverCol] = false;
                twoStepped[heldRow][hoverCol] = false;
                break;
            case Rules.CASTLE_SHORT:                  // the rook moved from 3 right to 1 right of the king
                moveFlags(heldCol + 3, heldCol + 1, heldRow);
                break;
            case Rules.CASTLE_LONG:                   // the rook moved from 4 left to 1 left of the king
                moveFlags(heldCol - 4, heldCol - 1, heldRow);
                break;
            default:
                break;
        }
    }

    static void moveFlags(int fromCol, int toCol, int row) {
        moved[row][fromCol] = false;
        twoStepped[row][fromCol] = false;
        moved[row][toCol] = true;
        twoStepped[row][toCol] = false;
    }

    // The mouse was released on a square the piece can't go to: put everything back
    static void cancelMove() {
        Rules.copyBoard(board, simBoard);
        heldCol = -1;
        heldRow = -1;
    }

    // Puts a captured piece in the list of the player who took it
    static void addCaptured(int code) {
        if (Rules.colorOf(code) == Rules.WHITE) {
            if (capturedByBlackCount < capturedByBlack.length) {
                capturedByBlack[capturedByBlackCount] = code;
                capturedByBlackCount++;
            }
        }
        else {
            if (capturedByWhiteCount < capturedByWhite.length) {
                capturedByWhite[capturedByWhiteCount] = code;
                capturedByWhiteCount++;
            }
        }
    }

    // A pawn that reaches the last row gets promoted
    static boolean canPromote() {
        if (Rules.typeOf(heldCode) == Rules.PAWN) {
            if (currentColor == Rules.WHITE && hoverRow == 0 || currentColor == Rules.BLACK && hoverRow == 7) {
                return true;
            }
        }
        return false;
    }

    // Waits for a click on one of the promotion choices, then swaps the pawn for that piece
    static void promoting() {
        if (mousePressed) {
            int col = mouseX / SQUARE_SIZE;
            int row = mouseY / SQUARE_SIZE;

            if (col == PROMO_COL) {
                int newType;
                switch (row) {
                    case 2:
                        newType = Rules.ROOK;
                        break;
                    case 3:
                        newType = Rules.KNIGHT;
                        break;
                    case 4:
                        newType = Rules.BISHOP;
                        break;
                    case 5:
                        newType = Rules.QUEEN;
                        break;
                    default:
                        newType = Rules.EMPTY;        // clicked next to the choices
                        break;
                }

                if (newType != Rules.EMPTY) {
                    board[hoverRow][hoverCol] = Rules.makePiece(newType, currentColor);
                    moved[hoverRow][hoverCol] = false;   // a brand-new piece
                    twoStepped[hoverRow][hoverCol] = false;
                    Rules.copyBoard(board, simBoard);
                    promotion = false;
                    finishTurn();                        // the new piece might give check or checkmate
                }
            }
        }
    }

    // Runs after every completed move (for a promotion: after the new piece is chosen).
    // Did the move put the opponent in check, checkmate or stalemate? If not, hand over the turn.
    static void finishTurn() {
        int opponent = (currentColor == Rules.WHITE) ? Rules.BLACK : Rules.WHITE;

        checkedKingCol = -1;
        checkedKingRow = -1;
        if (Rules.isKingInDanger(board, opponent)) {
            int[] king = Rules.findKing(board, opponent);
            checkedKingCol = king[0];
            checkedKingRow = king[1];
        }

        if (checkedKingCol != -1 && Rules.hasLegalMove(board, opponent) == false) {
            // In check and no legal move to escape = checkmate (currentColor wins)
            gameover = true;
            heldCol = -1;
            heldRow = -1;
        }
        else if (Rules.isStalemate(board, opponent)) {
            // Not in check but no legal move = stalemate (draw)
            stalemate = true;
            gameover = true;
            heldCol = -1;
            heldRow = -1;
        }
        else {
            changePlayer();
        }
    }

    // Hand the turn to the other side after a confirmed move
    static void changePlayer() {
        if (currentColor == Rules.WHITE) {
            currentColor = Rules.BLACK;
        }
        else {
            currentColor = Rules.WHITE;
        }

        // En passant is only allowed right after the 2-square move, so the new player's
        // pawns lose their "just moved two squares" mark now
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int code = board[row][col];
                if (code != Rules.EMPTY && Rules.colorOf(code) == currentColor) {
                    twoStepped[row][col] = false;
                }
            }
        }
        heldCol = -1;
        heldRow = -1;
    }

    //HELPERS

    // Is the point (x,y) inside the rectangle? (left and top edges count, right and bottom don't)
    static boolean isInside(int x, int y, int rectX, int rectY, int rectW, int rectH) {
        return x >= rectX && x < rectX + rectW && y >= rectY && y < rectY + rectH;
    }

    // Is this the square of simBoard where the held piece currently stands?
    // (on the hovered square if the move is possible, otherwise still on its own square)
    static boolean isHeldPieceSquare(int col, int row) {
        if (heldCol == -1) {
            return false;
        }
        if (canMove) {
            return col == hoverCol && row == hoverRow;
        }
        else {
            return col == heldCol && row == heldRow;
        }
    }
}
