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
    static int dragX, dragY;                 // where the held piece is drawn (top left corner) (follows the mouse whose position is centre)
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
                g.setColor(Color.red);                          // red cross (exit) in the top right corner
                g.setFont(new Font("Arial", Font.BOLD, 30));
                g.drawString("X", getWidth() - 40, 40);
                g.translate((getWidth() - Main.WIDTH) / 2, (getHeight() - Main.HEIGHT) / 2);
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
                if (e.getX() > panel.getWidth() - 50 && e.getY() < 50) {   // clicked the red cross
                    System.exit(0);
                }
                mousePressed = true;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                mousePressed = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {  // button down
                mouseX = e.getX() - (panel.getWidth() - WIDTH) / 2;
                mouseY = e.getY() - (panel.getHeight() - HEIGHT) / 2;
            }

            @Override
            public void mouseMoved(MouseEvent e) {  //button up
                mouseX = e.getX() - (panel.getWidth() - WIDTH) / 2;
                mouseY = e.getY() - (panel.getHeight() - HEIGHT) / 2;
            }
        };
        panel.addMouseListener(mouse); // for press and release 
        panel.addMouseMotionListener(mouse);  // for move drag events

        window.add(panel);
        window.setUndecorated(true);
        window.setExtendedState(JFrame.MAXIMIZED_BOTH);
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
        // floorDiv rounds down, so a mouse left of / above the board gives -1, not 0 (/ jumps the whole no closer to zero)
        int col = Math.floorDiv(mouseX, SQUARE_SIZE); // to go from dot to square
        int row = Math.floorDiv(mouseY, SQUARE_SIZE);

        if (Rules.isWithinBoard(col, row)) {
            int code = simBoard[row][col];   // what is on the clicked square -> code
            if (code != Rules.EMPTY && Rules.colorOf(code) == currentColor) {  // colorOf gives black for empty squares as well so ==currentColor is needed ( WHITE=0, BLACK=1)
                heldCol = col;                                                 // and the empty case will still never happen regardless bec that check is acded before && which causes short circuit
                heldRow = row;
                heldCode = code;
                hoverCol = col;  // hovering over its own square first
                hoverRow = row;
                dragX = col * SQUARE_SIZE;
                dragY = row * SQUARE_SIZE;
                // Clear the result left over from the previous move, so a click
                // shorter than one frame can't "confirm" a move that never happened. 
                // bec update runs once every 16ms (bec 1 second/ 1000ms = 60 frames, so one frame=16ms), which looks at mousePressed, it recalculates validSquare when the button is
                // pressed for several frames
                // but, if the button releases within the same frame, then simulate never ran and validSquare was never recalculated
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
        dragX = mouseX - HALF_SQUARE_SIZE;  // for mouse to end up in the middle of the picture
        dragY = mouseY - HALF_SQUARE_SIZE;
        hoverCol = Math.floorDiv(dragX + HALF_SQUARE_SIZE, SQUARE_SIZE); /*dragX+ 50= mouseX-50+50= mouseX 
                                                                          so basically (mouseX,100) which gives the 
                                                                          square under the mouse which is also the 
                                                                          centre of the piece */
        hoverRow = Math.floorDiv(dragY + HALF_SQUARE_SIZE, SQUARE_SIZE);

        // Is the hovered square reachable?
        moveType = Rules.getMoveType(board, heldCol, heldRow, hoverCol, hoverRow);
        if (moveType != Rules.NO_MOVE) {
            canMove = true;
            Rules.applyMove(simBoard, heldCol, heldRow, hoverCol, hoverRow, moveType, true); // changes simBoard only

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
            capturedCode = board[hoverRow][hoverCol];// we use board not simboard bec on
                                                     // simboard, our own piece already overwrote it
        }
        else if (moveType == Rules.EN_PASSANT) {
            capturedCode = board[heldRow][hoverCol]; // same row, target column
        }
        if (capturedCode != Rules.EMPTY) {
            addCaptured(capturedCode);
        }

        Rules.copyBoard(simBoard, board); // commit: to make the preview the real position
        updateFlags();
        dragX = hoverCol * SQUARE_SIZE; // snap the picture neatly onto the square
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
        boolean pawnTwoStep = Rules.typeOf(heldCode) == Rules.PAWN && Math.abs(hoverRow - heldRow) == 2; // it's a pawn and it moved two rows
         // held shows King's position
        moved[heldRow][heldCol] = false;        // the square it left is now empty
        twoStepped[heldRow][heldCol] = false;  // a pawn which just moved two squares, so it can be captures en passant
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
        moved[row][fromCol] = false;  // fromCol= which row the rook starts in, toCol= which row the rook lands in 
        twoStepped[row][fromCol] = false;  // it's not relevant to rook, so keep it false, exists for en passant only
        moved[row][toCol] = true;   // moved=true can never castle again
        twoStepped[row][toCol] = false;  // only pawns-two step
    }

    // The mouse was released on a square the piece can't go to: put everything back
    static void cancelMove() {
        Rules.copyBoard(board, simBoard);
        heldCol = -1;
        heldRow = -1;
    }

    // Puts a captured piece in the list of the player who took it
    static void addCaptured(int code) {
        if (Rules.colorOf(code) == Rules.WHITE) {  // white piece died, black took it
            if (capturedByBlackCount < capturedByBlack.length) {
                capturedByBlack[capturedByBlackCount] = code; // put it in the next free box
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
        if (Rules.isKingInDanger(board, opponent)) {  // Did the player's move put opponent in check
            int[] king = Rules.findKing(board, opponent); // returns { col, row}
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
