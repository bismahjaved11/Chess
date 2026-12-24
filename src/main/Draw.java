package main;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

// DRAWING
// Loads all pictures into arrays and draws everything on the screen:
public class Draw {

   
    // Piece picture files are named like "wP.png" (white pawn) or "bQ.png" (black queen)
    static final char[] COLOR_LETTERS = {'w', 'b'};                         // index = WHITE / BLACK
    static final char[] TYPE_LETTERS = {' ', 'P', 'N', 'B', 'R', 'Q', 'K'};  // index = piece type
    static BufferedImage[][] pieceImages = new BufferedImage[2][7];          // [color][type]
    static Image[][] smallImages = new Image[2][7];                          // small copies for the captured list

    // Arbiter pictures
    static final int CALM = 0;
    static final int CHECK = 1;
    static final int CHECKMATE = 2;
    static final String[] ARBITER_FILES = {"calm", "check", "checkmate"};
    static BufferedImage[] arbiterImages = new BufferedImage[3];

    static BufferedImage menuBackground;

    // ---------- SIZES AND COLORS ----------
    static final double PIECE_SCALE = Main.SQUARE_SIZE * 1.0 / 443;  // bigger number = bigger pieces
    static final Color LIGHT_SQUARE = new Color(240, 217, 181);
    static final Color DARK_SQUARE = new Color(181, 136, 99);
    static final Color GOLD = new Color(212, 175, 55);

    // Captured-pieces panel (the black column on the right)
    static final int[] PIECE_VALUES = {0, 1, 3, 3, 5, 9, 0};  // points per piece type (king = 0)
    static final int ICON = 36;       // size of one small piece image
    static final int GAP = 4;         // space between icons
    static final int PER_ROW = 7;     // icons in one row
    static final int PANEL_X = 815;   // left side of the black column

    // Arbiter position
    static final int ARBITER_SIZE = 128;
    static final int ARBITER_X = 885;
    static final int ARBITER_Y = 470;

    // ---------- LOADING ----------

    static void loadImages() {
        for (int color = 0; color < 2; color++) {
            for (int type = Rules.PAWN; type <= Rules.KING; type++) {
                String fileName = "res/pieces/" + COLOR_LETTERS[color] + TYPE_LETTERS[type] + ".png";
                pieceImages[color][type] = loadImage(fileName);
            }
        }
        for (int i = 0; i < ARBITER_FILES.length; i++) {
            arbiterImages[i] = loadImage("res/arbiter/" + ARBITER_FILES[i] + ".png");
        }
        menuBackground = loadImage("res/menu/background.png");
    }

    // Reads one picture file. Returns null (and the picture is just not drawn) if it can't be read.
    static BufferedImage loadImage(String fileName) {
        try {
            return ImageIO.read(new File(fileName));
        }
        catch (IOException e) {
            System.out.println("Could not load " + fileName);
            return null;
        }
    }

    //WHOLE SCREEN 
    static void drawScreen(Graphics2D g2) {
        if (Main.gameStarted == false) {
            drawMenu(g2);
            return;                                     // don't draw the board yet
        }

        drawBoard(g2);

        // Same lock as update() in the game loop, so the board can't change halfway through drawing
        synchronized (Main.class) {
            drawCheckSquare(g2);
            drawPieces(g2);
            drawHeldPiece(g2);
            // While a promotion piece is being picked, the choices take over the right panel
            if (Main.promotion == false) {
                drawCapturedPanel(g2);
                drawArbiter(g2);
            }
            drawStatus(g2);
        }
    }

    //  MENU 
    static void drawMenu(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Background picture, cut to the shape of the window, then darkened a bit
        if (menuBackground != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int srcH = menuBackground.getHeight();
            int srcW = srcH * Main.WIDTH / Main.HEIGHT;
            int srcX = (menuBackground.getWidth() - srcW) / 2;
            g2.drawImage(menuBackground, 0, 0, Main.WIDTH, Main.HEIGHT, srcX, 0, srcX + srcW, srcH, null);
        }
        g2.setColor(new Color(0, 0, 0, 100));
        g2.fillRect(0, 0, Main.WIDTH, Main.HEIGHT);

        // Title and divider
        g2.setColor(GOLD);
        g2.setFont(new Font("Book Antiqua", Font.BOLD, 100));
        drawCentered(g2, "CHESS", 250);
        g2.fillRect(Main.WIDTH / 2 - 150, 290, 300, 4);

        // Button: filled when the mouse is over it, outline otherwise
        if (Main.isInside(Main.mouseX, Main.mouseY, Main.START_X, Main.START_Y, Main.START_W, Main.START_H)) {
            g2.fillRoundRect(Main.START_X, Main.START_Y, Main.START_W, Main.START_H, 30, 30);
            g2.setColor(Color.black);
        }
        else {
            g2.drawRoundRect(Main.START_X, Main.START_Y, Main.START_W, Main.START_H, 30, 30);
        }
        g2.setFont(new Font("Book Antiqua", Font.PLAIN, 40));
        drawCentered(g2, "Start Game", 453);

        // Credits on a dark strip
        g2.setColor(new Color(0, 0, 0, 170));
        g2.fillRect(0, 625, Main.WIDTH, 95);
        g2.setColor(Color.white);
        g2.setFont(new Font("Book Antiqua", Font.ITALIC, 24));
        drawCentered(g2, "CUI Department of Computer Science", 660);
        drawCentered(g2, "Abdul Nafay  •  Bismah Javed  •  Aayan Ahmed  •  Rafey Raza", 700);
    }

    // Draws text in the horizontal middle of the window
    static void drawCentered(Graphics2D g2, String text, int y) {
        int textWidth = g2.getFontMetrics().stringWidth(text);
        g2.drawString(text, (Main.WIDTH - textWidth) / 2, y);
    }

    // BOARD AND PIECES 
    static void drawBoard(Graphics2D g2) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if ((row + col) % 2 == 0) {
                    g2.setColor(LIGHT_SQUARE);
                }
                else {
                    g2.setColor(DARK_SQUARE);
                }
                g2.fillRect(col * Main.SQUARE_SIZE, row * Main.SQUARE_SIZE, Main.SQUARE_SIZE, Main.SQUARE_SIZE);
            }
        }
    }

    // Draws one piece picture, scaled down and centered in the square whose top-left corner is (x,y)
    static void drawPiece(Graphics2D g2, int code, int x, int y) {
        BufferedImage image = pieceImages[Rules.colorOf(code)][Rules.typeOf(code)];
        if (image == null) {
            return;
        }
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        int width = (int) (image.getWidth() * PIECE_SCALE);
        int height = (int) (image.getHeight() * PIECE_SCALE);
        g2.drawImage(image,
                x + (Main.SQUARE_SIZE - width) / 2,
                y + (Main.SQUARE_SIZE - height) / 2,
                width, height, null);
    }

    // Red square under a king that is in check
    static void drawCheckSquare(Graphics2D g2) {
        if (Main.checkedKingCol != -1) {
            int col = Main.checkedKingCol;
            int row = Main.checkedKingRow;
            // While the king in check is being dragged, the red square moves along under it
            if (Main.heldCol == col && Main.heldRow == row) {
                col = Main.hoverCol;
                row = Main.hoverRow;
            }
            g2.setColor(Color.red);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
            g2.fillRect(col * Main.SQUARE_SIZE, row * Main.SQUARE_SIZE, Main.SQUARE_SIZE, Main.SQUARE_SIZE);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        }
    }

    // Draws every piece of simBoard. The piece being held follows the mouse.
    static void drawPieces(Graphics2D g2) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int code = Main.simBoard[row][col];
                if (code == Rules.EMPTY) {
                    continue;
                }
                if (Main.isHeldPieceSquare(col, row)) {
                    drawPiece(g2, code, Main.dragX, Main.dragY);
                }
                else {
                    drawPiece(g2, code, col * Main.SQUARE_SIZE, row * Main.SQUARE_SIZE);
                }
            }
        }
    }

    // Colored square under the held piece, then the held piece itself on top
    static void drawHeldPiece(Graphics2D g2) {
        if (Main.heldCol == -1) {
            return;
        }
        if (Main.canMove) {
            // White = legal move. Gray = the piece can reach the square,
            // but it would leave your own king in check
            if (Main.validSquare) {
                g2.setColor(Color.white);
            }
            else {
                g2.setColor(Color.gray);
            }
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.7f));
            g2.fillRect(Main.hoverCol * Main.SQUARE_SIZE, Main.hoverRow * Main.SQUARE_SIZE,
                    Main.SQUARE_SIZE, Main.SQUARE_SIZE);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        }
        // Drawn last so it doesn't get hidden by the board or the colored square
        drawPiece(g2, Main.heldCode, Main.dragX, Main.dragY);
    }

    // SIDE PANEL
    static void drawCapturedPanel(Graphics2D g2) {
        drawCapturedList(g2, Main.capturedByWhite, Main.capturedByWhiteCount, "Captured by White", 30);
        drawCapturedList(g2, Main.capturedByBlack, Main.capturedByBlackCount, "Captured by Black", 330);
    }

    static void drawCapturedList(Graphics2D g2, int[] list, int count, String title, int topY) {
        g2.setColor(Color.white);
        g2.setFont(new Font("Arial", Font.BOLD, 16));
        g2.drawString(title + "  (" + score(list, count) + ")", PANEL_X, topY);

        for (int i = 0; i < count; i++) {
            int x = PANEL_X + (i % PER_ROW) * (ICON + GAP);
            int y = topY + 12 + (i / PER_ROW) * (ICON + GAP);
            g2.drawImage(getSmallImage(list[i]), x, y, null);
        }
    }

    // Total points of the captured pieces in a list
    static int score(int[] list, int count) {
        int total = 0;
        for (int i = 0; i < count; i++) {
            total += PIECE_VALUES[Rules.typeOf(list[i])];
        }
        return total;
    }

    // Makes the smooth small picture only once, then reuses it
    static Image getSmallImage(int code) {
        int color = Rules.colorOf(code);
        int type = Rules.typeOf(code);
        if (smallImages[color][type] == null && pieceImages[color][type] != null) {
            smallImages[color][type] = pieceImages[color][type].getScaledInstance(ICON, ICON, Image.SCALE_SMOOTH);
        }
        return smallImages[color][type];
    }

    static void drawArbiter(Graphics2D g2) {
        int mood = CALM;
        if (Main.gameover && Main.stalemate == false) {
            mood = CHECKMATE;
        }
        else if (Main.checkedKingCol != -1) {
            mood = CHECK;
        }

        BufferedImage image = arbiterImages[mood];
        if (image == null) {
            return;
        }
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(image, ARBITER_X, ARBITER_Y, ARBITER_SIZE, ARBITER_SIZE, null);
    }

    // Messages in the space to the right of the board
    static void drawStatus(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(new Font("Book Antiqua", Font.PLAIN, 40));
        g2.setColor(Color.white);

        // (The top and middle of the panel hold the captured-pieces lists,
        //  so the game messages go in the free space at the bottom.)
        if (Main.stalemate) {
            g2.setColor(Color.yellow);
            g2.drawString("Stalemate!", 840, 690);
            g2.drawString("Draw", 840, 740);
        }
        else if (Main.gameover) {
            // currentColor wasn't switched after the mating move, so it's the winner
            g2.setColor(Color.green);
            g2.drawString("Checkmate!", 840, 690);
            if (Main.currentColor == Rules.WHITE) {
                g2.drawString("White wins", 840, 740);
            }
            else {
                g2.drawString("Black wins", 840, 740);
            }
        }
        else if (Main.promotion) {
            g2.drawString("Promote to:", 840, 150);
            for (int i = 0; i < Main.PROMO_TYPES.length; i++) {
                int code = Rules.makePiece(Main.PROMO_TYPES[i], Main.currentColor);
                drawPiece(g2, code, Main.PROMO_COL * Main.SQUARE_SIZE, (Main.PROMO_FIRST_ROW + i) * Main.SQUARE_SIZE);
            }
        }
        else {
            if (Main.currentColor == Rules.WHITE) {
                g2.drawString("White's turn", 840, 740);
            }
            else {
                g2.drawString("Black's turn", 840, 740);
            }

            // Warning above the turn text when the side to move is in check
            if (Main.checkedKingCol != -1) {
                g2.setColor(Color.red);
                g2.drawString("The King", 840, 630);
                g2.drawString("is in check!", 840, 680);
            }
        }
    }
}
