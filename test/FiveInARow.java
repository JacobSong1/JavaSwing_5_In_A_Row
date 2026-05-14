package test;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.util.*;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;

import util.*;

public class FiveInARow {
    // Game constants
    private static final int EMPTY = 0;
    private static final int PLAYER1 = 1;
    private static final int PLAYER2 = 2;
    private static final int BLOCK = 3;
    private static final int WIN_LENGTH = 5;

    // Game state
    private int[][] boardState;
    private int n = 11;
    private int currentPlayer = PLAYER1;
    private int movesInTurn = 0;
    private boolean gameOver = false;
    private boolean isFirstTurn = true;
    private int p = n/2, q = n/2; // Cursor position for keyboard nav

    // Undo/Redo history
    private ArrayList<int[][]> history = new ArrayList<>();
    private int movep = 0;
    private int movec = 0;

    // UI components
    private final Dimension winsize = new Dimension(840, 770);
	private final int cellwidth = 49;
	private final int cellspacing = 4;
	private final int statusheight = 70;
	private final int dbgheight = 35;
	private final int boxwidth = cellwidth + cellspacing;
	private final Dimension boxsize = new Dimension(boxwidth, boxwidth);
	private final Dimension cellsize = new Dimension(cellwidth, cellwidth);
    
    private final JFrame win = new JFrame("Five In A Row - Block & Join");
    private final JPanel game = new JPanel();
    private final JPanel board = new JPanel();
    private final JPanel control = new JPanel();
    private final JTextField inputn = new JTextField(7);
    private final JButton undoBtn = new JButton("Undo (Ctrl+Z)");
    private final JButton redoBtn = new JButton("Redo (Ctrl+Y)");
    private final JTextPane status = newtextdisplay();
    private final JTextPane dbg = newtextdisplay();

    private JPanel[][] cells;
    private JPanel[][] boxes;

    private static void print(JTextPane textpane, String html) {
        textpane.setContentType("text/html");
        textpane.setText(html);
    }

    private static JTextPane newtextdisplay() {
        JTextPane disp = new JTextPane();
        disp.setFocusable(false);
        disp.setBackground(null);
        DefaultCaret caret = (DefaultCaret) disp.getCaret();
        caret.setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        return disp;
    }

    public FiveInARow() {
        win.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        win.setPreferredSize(winsize);
		win.add(new JScrollPane(game));

        game.setFocusable(true);
        game.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.gridx = 1;
        gbc.gridy = 1;

        // Board setup
        game.add(board, gbc);
        gbc.gridy++;

        // Control Panel setup
        control.setLayout(new GridBagLayout());
        {
            GridBagConstraints gbc2 = new GridBagConstraints();
            gbc2.gridx = 1;
            gbc2.gridy = 1;
 
            control.add(new JLabel("Board size:   "), gbc2);
            gbc2.gridx++;
            inputn.setText("" + n);
            control.add(inputn, gbc2);
            gbc2.gridx++;
 
            control.add(new JLabel("   "), gbc2);
            gbc2.gridx++;
 
            JButton go = new JButton("Go!");
            control.add(go, gbc2);
            gbc2.gridx++;
            go.addActionListener(
                new DefaultListener()
                {
                    public void actionPerformed(ActionEvent e)
                    {
                        init();
                    }
                }
            );
 
            control.add(new JLabel("   "), gbc2);
            gbc2.gridx++;
 
            undoBtn.setEnabled(false);
            control.add(undoBtn, gbc2);
            gbc2.gridx++;
            undoBtn.addActionListener(
                new DefaultListener()
                {
                    public void actionPerformed(ActionEvent e)
                    {
                        undo();
                    }
                }
            );
 
            redoBtn.setEnabled(false);
            control.add(redoBtn, gbc2);
            gbc2.gridx++;
            redoBtn.addActionListener(
                new DefaultListener()
                {
                    public void actionPerformed(ActionEvent e)
                    {
                        redo();
                    }
                }
            );
        }

        game.add(control, gbc);
        gbc.gridy++;
        game.add(status, gbc);
        gbc.gridy++;
        game.add(dbg, gbc);

        init();

        // --- Integrated Keyboard Dispatcher ---
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new KeyEventDispatcher() {
            public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getID() != KeyEvent.KEY_PRESSED)
                    return false;

                Component comp = e.getComponent();
                int code = e.getKeyCode();
                int mod = e.getModifiersEx();
                boolean ctrl = (mod & KeyEvent.CTRL_DOWN_MASK) != 0;
                boolean shift = (mod & KeyEvent.SHIFT_DOWN_MASK) != 0;
                boolean alt = (mod & KeyEvent.ALT_DOWN_MASK) != 0;

                String keyStr = (ctrl ? "ctrl " : "") + (shift ? "shift " : "") + (alt ? "alt " : "") + code;
                print(dbg, "pressed " + keyStr);

                // Global shortcuts
                if (keyStr.equals("ctrl 78")) {
                    init();
                    return true;
                } // Ctrl+N
                if (keyStr.equals("ctrl 90")) {
                    undo();
                    return true;
                } // Ctrl+Z
                if (keyStr.equals("ctrl 89")) {
                    redo();
                    return true;
                } // Ctrl+Y

                // Focus/Input logic
                if (control.isAncestorOf(comp)) {
                    if (code == 27) {
                        game.requestFocus();
                        return true;
                    } // Esc
                    if (code == 10) {
                        init();
                        return true;
                    } // Enter
                    if ((code == 38 || code == 40) && comp instanceof JTextField)
                        return true;
                    return false;
                }

                // Arrow Key Navigation
                int dx = 0, dy = 0;
                if (!ctrl && !shift && !alt) {
                    if (code == 37)
                        dy = -1; // Left
                    if (code == 38)
                        dx = -1; // Up
                    if (code == 39)
                        dy = 1; // Right
                    if (code == 40)
                        dx = 1; // Down

                    if (dx != 0 || dy != 0) {
                        moveCursor(dx, dy);
                        return true;
                    }
                    if (code == 10 || code == 32) { // Enter or Space
                        makeMove(p, q);
                        return true;
                    }
                }
                return false;
            }
        });

        win.pack();
        win.setVisible(true);
    }

    private void moveCursor(int dx, int dy) {
        // Clear old highlight
    	boxes[p][q].setBorder(new BevelBorder(BevelBorder.LOWERED));

        p = Math.max(0, Math.min(n - 1, p + dx));
        q = Math.max(0, Math.min(n - 1, q + dy));

        // Highlight current cursor
        boxes[p][q].setBorder(BorderFactory.createLineBorder(Color.YELLOW, 3));
        print(status, "Selected cell: (" + p + ", " + q + ")");
    }

    private void init() {
        try {
            n = Integer.parseInt(inputn.getText());
        } catch (Exception e) {
        }
        if (n < 8)
            n = 8;

        board.removeAll();
        board.setLayout(new GridBagLayout());
        board.setBackground(Color.black);
        cells = new JPanel[n][n];
        boxes = new JPanel[n][n];
        boardState = new int[n][n];

        currentPlayer = PLAYER1;
        movesInTurn = 0;
        gameOver = false;
        isFirstTurn = true;
        p = 0;
        q = 0;
        history.clear();
        movep = 0;
        movec = 0;

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.ipadx = 2;
        gbc.ipady = 2;
        
        for (int a = 0; a < n; a++)
        {
            for (int s = 0; s < n; s++)
            {
                JPanel cell = new JPanel();
                cells[a][s]=cell;
    			cell.setMinimumSize(cellsize);
    			cell.setPreferredSize(cellsize);
    			cell.setBackground(null);
    			cell.setLayout(new GridBagLayout());
    			
    			JPanel box=new JPanel();
    			boxes[a][s]=box;
    			box.setPreferredSize(boxsize);
    			box.setLayout(new GridBagLayout());
    			box.setBorder(new BevelBorder(BevelBorder.LOWERED));
    			box.add(cell);	// put the (cell) into a bigger (box) to make cell spacing and borders
    			gbc.gridx=s;
    			gbc.gridy=a;
    			board.add(box,gbc);
    			box.setBackground( a%2==s%2 ? Color.lightGray : Color.white );

    			final int row=a, col=s;
                box.addMouseListener(new MouseAdapter()
                {
                    public void mousePressed(MouseEvent e)
                    {
                        if (!gameOver && e.getButton() == 1)
                        {
                            p = row;
                            q = col;
                            makeMove(row, col);
                            game.requestFocus();
                        }
                    }
                });
            }
        }
        int boardwidth = board.getPreferredSize().width;
        
        // Resize status
        status.setPreferredSize(new Dimension(boardwidth, statusheight));
        
        // Resize dbg
        dbg.setPreferredSize(new Dimension(boardwidth, dbgheight));
        
        saveState();
        updateUI();
        game.requestFocus();
    }

    private void makeMove(int r, int c) {
        if (boardState[r][c] != EMPTY || gameOver)
            return;

        // Truncate redo history
        while (movep < movec - 1) {
            history.remove(history.size() - 1);
            movec--;
        }

        if (isFirstTurn) {
            placePiece(r, c, currentPlayer);
            isFirstTurn = false;
            currentPlayer = PLAYER2;
            checkWin();
        } else if (movesInTurn < 2) {
            placePiece(r, c, currentPlayer);
            movesInTurn++;
            checkWin();
        } else {
            placePiece(r, c, BLOCK);
            movesInTurn = 0;
            currentPlayer = (currentPlayer == PLAYER1) ? PLAYER2 : PLAYER1;
            checkWin();
        }

        saveState();
        updateUI();
    }

    private void placePiece(int r, int c, int type) {
        boardState[r][c] = type;
        cells[r][c].removeAll();
        cells[r][c].add(createPieceLabel(type));
        cells[r][c].revalidate();
        cells[r][c].repaint();
    }

    private JLabel createPieceLabel(int type) {
        int size = 40;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (type == PLAYER1) {
            g2.setColor(Color.RED);
            g2.fillOval(0, 0, size, size);
        } else if (type == PLAYER2) {
            g2.setColor(Color.YELLOW);
            g2.fillOval(0, 0, size, size);
        } else if (type == BLOCK) {
            g2.setColor(Color.BLUE);
            g2.fillRect(0, 0, size, size);
        }
        g2.dispose();
        return new JLabel(new ImageIcon(img));
    }

    private void checkWin() {
        int[][] directions = { { 0, 1 }, { 1, 0 }, { 1, 1 }, { 1, -1 } };
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int type = boardState[r][c];
                if (type == PLAYER1 || type == PLAYER2) {
                    for (int[] d : directions) {
                        if (checkDirection(r, c, d[0], d[1], type)) {
                            gameOver = true;
                            print(status, "<div style='text-align: center; color: green;'><b>PLAYER " + type
                                    + " WINS!</b></div>");
                            return;
                        }
                    }
                }
            }
        }
    }

    private boolean checkDirection(int r, int c, int dr, int dc, int type) {
        int count = 1;
        for (int i = 1; i < WIN_LENGTH; i++) {
            int nr = r + dr * i, nc = c + dc * i;
            if (nr < 0 || nr >= n || nc < 0 || nc >= n || boardState[nr][nc] != type)
                break;
            count++;
        }
        for (int i = 1; i < WIN_LENGTH; i++) {
            int nr = r - dr * i, nc = c - dc * i;
            if (nr < 0 || nr >= n || nc < 0 || nc >= n || boardState[nr][nc] != type)
                break;
            count++;
        }
        return count >= WIN_LENGTH;
    }

    private void saveState() {
        int[][] copy = new int[n][n];
        for (int i = 0; i < n; i++)
            System.arraycopy(boardState[i], 0, copy[i], 0, n);
        history.add(copy);
        movep = history.size() - 1;
        movec = history.size();
        updateButtonStates();
    }

    private void undo() {
        if (movep > 0)
            restoreState(--movep);
    }

    private void redo() {
        if (movep < movec - 1)
            restoreState(++movep);
    }

    private void restoreState(int index) {
        int[][] saved = history.get(index);
        for (int i = 0; i < n; i++)
            System.arraycopy(saved[i], 0, boardState[i], 0, n);

        recalculateGameState();

        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                cells[r][c].removeAll();
                if (boardState[r][c] != EMPTY)
                    cells[r][c].add(createPieceLabel(boardState[r][c]));
                cells[r][c].revalidate();
                cells[r][c].repaint();
            }
        }
        updateUI();
    }

    private void recalculateGameState() {
        int p1 = 0, p2 = 0, blocks = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (boardState[r][c] == PLAYER1)
                    p1++;
                else if (boardState[r][c] == PLAYER2)
                    p2++;
                else if (boardState[r][c] == BLOCK)
                    blocks++;
            }
        }
        int total = p1 + p2 + blocks;
        if (total == 0) {
            isFirstTurn = true;
            currentPlayer = PLAYER1;
            movesInTurn = 0;
        } else if (total == 1) {
            isFirstTurn = false;
            currentPlayer = PLAYER2;
            movesInTurn = 0;
        } else {
            isFirstTurn = false;
            int movesAfterFirst = total - 1;
            movesInTurn = movesAfterFirst % 3;
            currentPlayer = ((movesAfterFirst / 3) % 2 == 0) ? PLAYER2 : PLAYER1;
        }
        gameOver = false;
        checkWin();
    }

    private void updateButtonStates() {
        undoBtn.setEnabled(movep > 0);
        redoBtn.setEnabled(movep < movec - 1);
    }

    private void updateUI() {
        updateButtonStates();
        if (gameOver)
            return;
        String color = (currentPlayer == PLAYER1) ? "red" : "#D4AF37";
        String html = "<div style='text-align: center;'>";
        html += "<b style='color:" + color + ";'>Player " + currentPlayer + "'s Turn</b><br>";
        if (isFirstTurn)
            html += "Place 1 piece (to start)";
        else {
            html += "Moves: " + (movesInTurn + 1) + "/3 ";
            html += (movesInTurn < 2) ? "(Piece)" : "(BLOCK)";
        }
        html += "</div>";
        print(status, html);
    }
    public static void main(String[] args)
	{
		SwingUtilities.invokeLater( new Runnable() { public void run() { new FiveInARow(); } } );
	}

}
