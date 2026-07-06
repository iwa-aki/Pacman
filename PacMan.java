import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class PacMan extends JPanel implements ActionListener, KeyListener {

    static final int CELL = 24, COLS = 21, ROWS = 21;
    static final int W = COLS * CELL, H = ROWS * CELL;
    static final int FPS = 60;

    // 通路が全てつながったマップ（'#'=壁, '.'=ドット, 'O'=パワーエサ, ' '=空白）
    static final String[] MAP_TEMPLATE = {
        "#####################",
        "#O.......#...#....O.#",
        "#.##.###.#.#.#.###.##",
        "#.##.....#.#.#.....##",
        "#.##.###.#.#.#.###.##",
        "#................... #",
        "#.##.#.#######.#.##.#",
        "#....#....#....#....#",
        "#.######..#..######.#",
        "#.#....#.....#....#.#",
        "#.#.##.#######.##.#.#",
        "#.#....#.....#....#.#",
        "#.######.....######.#",
        "#....#....#....#....#",
        "#.##.#.#######.#.##.#",
        "#...................#",
        "#.##.###.#.#.#.###.##",
        "#.##.....#.#.#.....##",
        "#.##.###.#.#.#.###.##",
        "#O.......#...#....O.#",
        "#####################"
    };

    char[][] map;
    List<Point> dots = new ArrayList<>();
    List<Point> pills = new ArrayList<>();

    int px, py, dx, dy, ndx, ndy;
    double mouth = 0;
    int mouthDir = 1;

    static final Color[] GHOST_COLORS = {Color.RED, Color.PINK, Color.CYAN, new Color(255,184,82)};
    int[] gx, gy, gdx, gdy;
    int[] scared;
    boolean[] gDead;

    int score, hiScore, lives;
    String state = "idle";
    int frame;
    Timer timer;
    Random rand = new Random();

    // 通路セルのキャッシュ（リスポーン用）
    List<Point> openCells = new ArrayList<>();

    public PacMan() {
        setPreferredSize(new Dimension(W, H + 40));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(this);
        initGame();
        timer = new Timer(1000 / FPS, this);
    }

    void initGame() {
        map = new char[ROWS][COLS];
        dots.clear(); pills.clear(); openCells.clear();
        for (int r = 0; r < ROWS; r++) {
            String row = MAP_TEMPLATE[r];
            for (int c = 0; c < COLS; c++) {
                char ch = (c < row.length()) ? row.charAt(c) : ' ';
                map[r][c] = ch;
                if (ch == '.') { dots.add(new Point(c, r)); openCells.add(new Point(c, r)); }
                if (ch == 'O') { pills.add(new Point(c, r)); openCells.add(new Point(c, r)); }
            }
        }
        spawnPacman();
        spawnGhosts();
        scared = new int[4];
        gDead = new boolean[4];
        score = 0; lives = 3; frame = 0;
    }

    // パックマンをランダムな通路にスポーン
    void spawnPacman() {
        List<Point> candidates = openCells.isEmpty() ? buildOpenCells() : openCells;
        Point p = candidates.get(rand.nextInt(candidates.size()));
        px = p.x; py = p.y;
        dx = 0; dy = 0; ndx = 1; ndy = 0;
    }

    // ゲーム中の再スポーン（マップ中央付近の通路を探す）
    void respawnPacman() {
        // 中央(10,10)に最も近い通路を探す
        List<Point> cells = buildOpenCells();
        Point best = cells.stream().min((a, b) -> {
            int da = (a.x-10)*(a.x-10)+(a.y-10)*(a.y-10);
            int db = (b.x-10)*(b.x-10)+(b.y-10)*(b.y-10);
            return Integer.compare(da, db);
        }).orElse(new Point(10, 10));
        px = best.x; py = best.y;
        dx = 0; dy = 0; ndx = 1; ndy = 0;
    }

    // 現在のマップから通行可能なセルを収集
    List<Point> buildOpenCells() {
        List<Point> cells = new ArrayList<>();
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (map[r][c] != '#' && map[r][c] != 'G' && map[r][c] != ' ')
                    cells.add(new Point(c, r));
        return cells;
    }

    void spawnGhosts() {
        gx = new int[4]; gy = new int[4];
        gdx = new int[]{0,0,-1,1};
        gdy = new int[]{-1,1,0,0};
        List<Point> candidates = openCells.isEmpty() ? buildOpenCells() : openCells;
        for (int i = 0; i < 4; i++) {
            Point g;
            int attempts = 0;
            do {
                g = candidates.get(rand.nextInt(candidates.size()));
                attempts++;
            } while (attempts < 200 && (
                Math.abs(g.x - px) + Math.abs(g.y - py) < 6 ||
                isOccupiedByGhost(g, i)
            ));
            gx[i] = g.x; gy[i] = g.y;
        }
    }

    boolean isOccupiedByGhost(Point p, int upTo) {
        for (int j = 0; j < upTo; j++)
            if (gx[j] == p.x && gy[j] == p.y) return true;
        return false;
    }

    boolean canWalk(int r, int c) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS) return true;
        return map[r][c] != '#';
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (!state.equals("playing")) return;
        frame++;

        if (frame % 6 == 0) {
            int nr = (py + ndy + ROWS) % ROWS, nc = (px + ndx + COLS) % COLS;
            if (canWalk(nr, nc)) { dx = ndx; dy = ndy; }
            int pr = (py + dy + ROWS) % ROWS, pc = (px + dx + COLS) % COLS;
            if (canWalk(pr, pc)) { py = pr; px = pc; }

            Point pos = new Point(px, py);
            if (dots.remove(pos))  { map[py][px] = ' '; score += 10; }
            if (pills.remove(pos)) { map[py][px] = ' '; score += 50; for (int i=0;i<4;i++) if (!gDead[i]) scared[i]=150; }

            if (dots.isEmpty() && pills.isEmpty()) {
                state = "win"; hiScore = Math.max(hiScore, score); repaint(); return;
            }
        }

        if (frame % 8 == 0) {
            for (int i = 0; i < 4; i++) { scared[i] = Math.max(0, scared[i]-8); moveGhost(i); }
        }

        for (int i = 0; i < 4; i++) {
            if (gDead[i]) continue;
            if (gx[i] == px && gy[i] == py) {
                if (scared[i] > 0) { gDead[i]=true; scared[i]=0; score+=200; }
                else {
                    lives--;
                    if (lives <= 0) { state="over"; hiScore=Math.max(hiScore,score); repaint(); return; }
                    // 死亡後リスポーン：パックマンを中央付近に、ゴーストをランダムに再配置
                    respawnPacman();
                    spawnGhosts();
                    scared = new int[4];
                    gDead = new boolean[4];
                }
            }
        }
        updateHUD();
        repaint();
    }

    void updateHUD() { /* HUDはpaintComponentで描画 */ }

    void moveGhost(int i) {
        if (gDead[i]) {
            List<Point> cells = buildOpenCells();
            Point nearest = cells.stream().min((a,b)->{
                int da=(a.x-10)*(a.x-10)+(a.y-10)*(a.y-10);
                int db=(b.x-10)*(b.x-10)+(b.y-10)*(b.y-10);
                return Integer.compare(da,db);
            }).orElse(new Point(10,10));
            int tr=nearest.y, tc=nearest.x;
            int dr=Integer.signum(tr-gy[i]), dc=Integer.signum(tc-gx[i]);
            if (dr!=0 && canWalk(gy[i]+dr,gx[i])) gy[i]+=dr;
            else if (dc!=0 && canWalk(gy[i],gx[i]+dc)) gx[i]+=dc;
            if (gx[i]==tc && gy[i]==tr) { gDead[i]=false; scared[i]=0; }
            return;
        }
        int[][] dirs = {{-1,0},{1,0},{0,-1},{0,1}};
        List<int[]> valid = new ArrayList<>();
        for (int[] d : dirs) {
            if (d[0]==-gdx[i] && d[1]==-gdy[i]) continue;
            int nr=(gy[i]+d[0]+ROWS)%ROWS, nc=(gx[i]+d[1]+COLS)%COLS;
            if (canWalk(nr,nc)) valid.add(d);
        }
        if (valid.isEmpty()) for (int[] d:dirs) { int nr=(gy[i]+d[0]+ROWS)%ROWS,nc=(gx[i]+d[1]+COLS)%COLS; if(canWalk(nr,nc)) valid.add(d); }
        int[] chosen;
        if (scared[i]>0) {
            chosen = valid.get(rand.nextInt(valid.size()));
        } else {
            chosen = valid.stream().min((a,b)->{
                int da=(gy[i]+a[0]-py)*(gy[i]+a[0]-py)+(gx[i]+a[1]-px)*(gx[i]+a[1]-px);
                int db=(gy[i]+b[0]-py)*(gy[i]+b[0]-py)+(gx[i]+b[1]-px)*(gx[i]+b[1]-px);
                return Integer.compare(da,db);
            }).orElse(valid.get(0));
        }
        gdx[i]=chosen[0]; gdy[i]=chosen[1];
        gy[i]=(gy[i]+chosen[0]+ROWS)%ROWS;
        gx[i]=(gx[i]+chosen[1]+COLS)%COLS;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        for (int r=0;r<ROWS;r++) for (int c=0;c<COLS;c++) {
            int x=c*CELL, y=r*CELL;
            if (map[r][c]=='#') {
                g.setColor(new Color(26,58,138)); g.fillRect(x,y,CELL,CELL);
                g.setColor(new Color(68,136,255)); g.drawRect(x,y,CELL,CELL);
            }
        }
        g.setColor(Color.YELLOW);
        for (Point d:dots) { int x=d.x*CELL+CELL/2,y=d.y*CELL+CELL/2; g.fillOval(x-2,y-2,4,4); }
        g.setColor(new Color(255,170,0));
        for (Point p:pills) { int x=p.x*CELL+CELL/2,y=p.y*CELL+CELL/2; g.fillOval(x-5,y-5,10,10); }

        mouth += 0.15*mouthDir;
        if (mouth>0.35||mouth<0.02) mouthDir*=-1;
        double angle = Math.atan2(dy, dx==0&&dy==0?1:dx);
        int startAngle=(int)Math.toDegrees(angle+mouth*Math.PI);
        int arcAngle=(int)(360-mouth*360);
        g.setColor(new Color(255,215,0));
        g.fillArc(px*CELL+1,py*CELL+1,CELL-2,CELL-2,startAngle,arcAngle);

        for (int i=0;i<4;i++) {
            int x=gx[i]*CELL, y=gy[i]*CELL;
            if (gDead[i]) { g.setColor(new Color(136,170,255,160)); g.drawOval(x+CELL/2-4,y+CELL/2-4,8,8); continue; }
            Color col;
            if (scared[i]>0) col=(scared[i]<40&&(frame/6)%2==0)?Color.WHITE:new Color(33,33,222);
            else col=GHOST_COLORS[i];
            g.setColor(col);
            g.fillArc(x+1,y+1,CELL-2,CELL-2,0,180);
            g.fillRect(x+1,y+CELL/2,CELL-2,CELL/2-1);
            g.setColor(Color.WHITE); g.fillOval(x+4,y+5,6,7); g.fillOval(x+13,y+5,6,7);
            g.setColor(Color.BLUE);  g.fillOval(x+6,y+7,3,3);  g.fillOval(x+15,y+7,3,3);
        }

        // HUD
        g.setColor(Color.BLACK); g.fillRect(0,H,W,40);
        g.setColor(Color.YELLOW); g.setFont(new Font("Monospaced",Font.BOLD,14));
        g.drawString("SCORE: "+score, 10, H+25);
        g.drawString("BEST: "+hiScore, W/2-50, H+25);
        for (int i=0;i<lives;i++) g.fillOval(W-30-i*22,H+8,18,18);

        if (!state.equals("playing")) {
            g.setColor(new Color(0,0,0,160)); g.fillRect(0,0,W,H);
            g.setFont(new Font("Monospaced",Font.BOLD,22)); g.setColor(Color.YELLOW);
            String msg = state.equals("win")?"CLEAR! PRESS ENTER":state.equals("over")?"GAME OVER - ENTER":"PRESS ENTER TO START";
            g.drawString(msg, W/2-g.getFontMetrics().stringWidth(msg)/2, H/2);
        }
    }

    @Override public void keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP:    ndx=0; ndy=-1; break;
            case KeyEvent.VK_DOWN:  ndx=0; ndy=1;  break;
            case KeyEvent.VK_LEFT:  ndx=-1;ndy=0;  break;
            case KeyEvent.VK_RIGHT: ndx=1; ndy=0;  break;
            case KeyEvent.VK_ENTER:
                initGame(); state="playing"; timer.start(); repaint(); break;
        }
    }
    @Override public void keyReleased(KeyEvent e) {}
    @Override public void keyTyped(KeyEvent e) {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            JFrame f = new JFrame("Pac-Man");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            PacMan game = new PacMan();
            f.add(game); f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
