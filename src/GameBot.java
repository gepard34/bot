import java.awt.AWTException;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Бот для игры: наведение по клавише A, стрельба по 1 и 2 с перезарядкой ~700 мс на орудие.
 * Ходьба: по прямоугольнику и/или наискосок (можно включить оба), размер поля настраивается.
 */
public class GameBot {

    /** Минимальная прочность: при значении ниже бот выключается. */
    public static final int MIN_DURABILITY = 8;

    private static final int RELOAD_MS_DEFAULT = 700;
    private static final int RELOAD_MS_MIN = 300;
    private static final int RELOAD_MS_MAX = 3000;
    /** Задержка между наведением и выстрелом, чтобы игра успела обработать прицел */
    private static final int AIM_TO_SHOOT_DELAY_MS = 300;

    /** Пауза между шагами — 5 сек (один шаг за тик, чтобы не блокировать стрельбу и дать анимации время) */
    private static final int WALK_INTERVAL_MS = 5_000;
    /** Менять направление ходьбы (разворот) раз в 15 минут */
    private static final int WALK_DIRECTION_CHANGE_INTERVAL_MS = 15 * 60 * 1000;
    /** Ключи сторон прямоугольника: вверх, вправо, вниз, влево */
    private static final int[] RECTANGLE_KEYS = {KeyEvent.VK_UP, KeyEvent.VK_RIGHT, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT};
    private static final int RECTANGLE_SIZE_MIN = 1;
    private static final int RECTANGLE_SIZE_MAX = 500;
    /** Длительность удержания клавиши на один шаг — с запасом на анимацию */
    private static final int WALK_STEP_DURATION_MS = 280;
    /** Пауза после шага перед следующим действием (в рамках одного тика шаг короткий, основная пауза — 5 сек между тиками) */
    private static final int WALK_STEP_PAUSE_MS = 120;

    /** Интервал повтора свайпа по умолчанию (сек), задаётся в интерфейсе */
    private static final double CAMERA_SWIPE_INTERVAL_DEFAULT_SEC = 5.0;
    private static final int CAMERA_SWIPE_MOVE_MS = 150;
    /** Плавность свайпа 1–10: чем больше, тем мельче шаг и меньше задержка между шагами. */
    private static final int CAMERA_SWIPE_SMOOTHNESS_MIN = 1;
    private static final int CAMERA_SWIPE_SMOOTHNESS_MAX = 10;
    private static final int CAMERA_SWIPE_SMOOTHNESS_DEFAULT = 5;

    /** Направления наискосок по очереди: при упоре в препятствие следующий цикл — в другую сторону */
    private static final int[][] WALK_DIRECTIONS = {
            {KeyEvent.VK_UP, KeyEvent.VK_RIGHT},   // вверх-вправо
            {KeyEvent.VK_UP, KeyEvent.VK_LEFT},   // вверх-влево
            {KeyEvent.VK_DOWN, KeyEvent.VK_LEFT}, // вниз-влево
            {KeyEvent.VK_DOWN, KeyEvent.VK_RIGHT} // вниз-вправо
    };

    private final Robot robot;
    private final DurabilityChecker durabilityChecker;
    /** Вызывается при прочности &lt; MIN_DURABILITY (сообщение для уведомления). */
    private volatile Runnable onLowDurability;

    /** Включена ли проверка прочности по экрану (по умолчанию выключена). */
    private volatile boolean durabilityCheckEnabled;

    /** Включена ли ходьба по прямоугольнику (можно вместе с наискосок). */
    private volatile boolean walkRectangleEnabled;
    /** Включена ли ходьба наискосок (разворот раз в 15 мин). */
    private volatile boolean walkDiagonalEnabled;

    /** Размер поля прямоугольника: высота (вверх/вниз) и ширина (влево/вправо) в клетках. */
    private volatile int rectangleHeight;
    private volatile int rectangleWidth;

    /** Автострельба вкл/выкл (по умолчанию вкл). */
    private volatile boolean autoShootEnabled;

    /** Включён ли свайп камеры (ПКМ + движение от начальной к конечной точке). */
    private volatile boolean cameraSwipeEnabled;
    /** Начальная точка свайпа камеры (куда ставим мышь и нажимаем ПКМ). */
    private volatile Point cameraStartPoint;
    /** Конечная точка свайпа камеры (куда ведём мышь с зажатой ПКМ). */
    private volatile Point cameraEndPoint;

    /** Задержка перезарядки между выстрелами (мс); регулирует скорость стрельбы. */
    private volatile int reloadMs;

    /** Как часто повторять свайп (интервал в секундах) — задаётся в интерфейсе. */
    private volatile double cameraSwipeIntervalSec;
    /** Плавность свайпа 1–10 (больше = плавнее). */
    private volatile int cameraSwipeSmoothness;

    private long lastCameraSwipeAt;

    /** Как часто проверять прочность по экрану (мс), чтобы не дёргать мышь каждый цикл */
    private static final int DURABILITY_CHECK_INTERVAL_MS = 8_000;

    private volatile boolean running;
    private Thread workerThread;
    private long lastWalkAt;
    private long lastDirectionChangeAt;
    private long lastDurabilityCheckAt;
    private int walkDirectionIndex;
    /** Текущая сторона прямоугольника (0..3) */
    private int rectangleSideIndex;
    /** Сколько шагов сделано на текущей стороне прямоугольника */
    private int rectangleStepOnSide;

    private final boolean windowTrackingEnabled;

    public GameBot() throws AWTException {
        this(true);
    }

    public GameBot(boolean windowTrackingEnabled) throws AWTException {
        this.windowTrackingEnabled = windowTrackingEnabled;
        this.robot = new Robot();
        this.robot.setAutoDelay(30);
        this.running = false;
        this.lastWalkAt = 0;
        this.lastDirectionChangeAt = 0;
        this.lastDurabilityCheckAt = 0;
        this.walkDirectionIndex = 0;
        this.durabilityChecker = createDefaultDurabilityChecker();
        this.onLowDurability = null;
        this.durabilityCheckEnabled = false;
        this.walkRectangleEnabled = false;
        this.walkDiagonalEnabled = true;
        this.rectangleHeight = 100;
        this.rectangleWidth = 50;
        this.autoShootEnabled = true;
        this.cameraSwipeEnabled = false;
        this.cameraStartPoint = null;
        this.cameraEndPoint = null;
        this.cameraSwipeIntervalSec = CAMERA_SWIPE_INTERVAL_DEFAULT_SEC;
        this.cameraSwipeSmoothness = CAMERA_SWIPE_SMOOTHNESS_DEFAULT;
        this.rectangleSideIndex = 0;
        this.rectangleStepOnSide = 0;
        this.reloadMs = RELOAD_MS_DEFAULT;
    }

    public void setReloadMs(int ms) {
        this.reloadMs = Math.max(RELOAD_MS_MIN, Math.min(RELOAD_MS_MAX, ms));
    }

    public int getReloadMs() {
        return reloadMs;
    }

    public void setCameraSwipeEnabled(boolean enabled) {
        this.cameraSwipeEnabled = enabled;
    }

    public boolean isCameraSwipeEnabled() {
        return cameraSwipeEnabled;
    }

    /** Задать начальную точку свайпа камеры. */
    public void setCameraStartPoint(Point p) {
        this.cameraStartPoint = p == null ? null : new Point(p.x, p.y);
    }

    public Point getCameraStartPoint() {
        return cameraStartPoint == null ? null : new Point(cameraStartPoint.x, cameraStartPoint.y);
    }

    /** Задать конечную точку свайпа камеры. */
    public void setCameraEndPoint(Point p) {
        this.cameraEndPoint = p == null ? null : new Point(p.x, p.y);
    }

    public Point getCameraEndPoint() {
        return cameraEndPoint == null ? null : new Point(cameraEndPoint.x, cameraEndPoint.y);
    }

    /** Как часто повторять свайп камеры (интервал в секундах). */
    public void setCameraSwipeIntervalSeconds(double sec) {
        this.cameraSwipeIntervalSec = Math.max(1.0, Math.min(300.0, sec));
    }

    public double getCameraSwipeIntervalSeconds() {
        return cameraSwipeIntervalSec;
    }

    /** Плавность свайпа 1–10 (больше = плавнее движение мыши). */
    public void setCameraSwipeSmoothness(int smoothness) {
        this.cameraSwipeSmoothness = Math.max(CAMERA_SWIPE_SMOOTHNESS_MIN, Math.min(CAMERA_SWIPE_SMOOTHNESS_MAX, smoothness));
    }

    public int getCameraSwipeSmoothness() {
        return cameraSwipeSmoothness;
    }

    public void setWalkRectangleEnabled(boolean enabled) {
        this.walkRectangleEnabled = enabled;
    }

    public void setWalkDiagonalEnabled(boolean enabled) {
        this.walkDiagonalEnabled = enabled;
    }

    /** Задать размер поля прямоугольника (высота — вверх/вниз, ширина — влево/вправо). */
    public void setRectangleSize(int height, int width) {
        this.rectangleHeight = Math.max(RECTANGLE_SIZE_MIN, Math.min(RECTANGLE_SIZE_MAX, height));
        this.rectangleWidth = Math.max(RECTANGLE_SIZE_MIN, Math.min(RECTANGLE_SIZE_MAX, width));
    }

    public int getRectangleHeight() {
        return rectangleHeight;
    }

    public int getRectangleWidth() {
        return rectangleWidth;
    }

    /** Вкл/выкл автострельбу (по умолчанию вкл). */
    public void setAutoShootEnabled(boolean enabled) {
        this.autoShootEnabled = enabled;
    }

    public boolean isAutoShootEnabled() {
        return autoShootEnabled;
    }

    /** Включить/выключить проверку прочности (остановка при прочности &lt; 8). По умолчанию выключена. */
    public void setDurabilityCheckEnabled(boolean enabled) {
        this.durabilityCheckEnabled = enabled;
    }

    public boolean isDurabilityCheckEnabled() {
        return durabilityCheckEnabled;
    }

    /** Разрешение экрана (SteelGiants полный скрин 1920×1200). */
    private static final int SCREEN_WIDTH = 1920;
    private static final int SCREEN_HEIGHT = 1200;

    /** Всплывающее окно с прочностью (ПРОЧНОСТЬ: 19/70). Координаты — относительно окна SteelGiants (справа снизу пушка, подсказка выше). */
    private DurabilityChecker createDefaultDurabilityChecker() {
        int tipW = 320;
        int tipH = 120;
        // Отступы от краёв окна игры (как на скрине: пушка справа снизу, подсказка правее центра выше)
        int hoverFromRight = 160;
        int hoverFromBottom = 180;
        int tipFromLeft = 980;
        int tipFromBottom = 220;

        Optional<Rectangle> window = windowTrackingEnabled ? GameWindowHelper.findGameWindow() : Optional.empty();
        int hoverX;
        int hoverY;
        int tipX;
        int tipY;
        if (window.isPresent()) {
            Rectangle r = window.get();
            hoverX = r.x + r.width - hoverFromRight;
            hoverY = r.y + r.height - hoverFromBottom;
            tipX = r.x + tipFromLeft;
            tipY = r.y + r.height - tipFromBottom;
        } else {
            hoverX = SCREEN_WIDTH - hoverFromRight;
            hoverY = SCREEN_HEIGHT - hoverFromBottom;
            tipX = tipFromLeft;
            tipY = SCREEN_HEIGHT - tipFromBottom;
        }
        Rectangle tooltipArea = new Rectangle(tipX, tipY, tipW, tipH);
        Point hoverPoint = new Point(hoverX, hoverY);
        return new DurabilityChecker(robot, tooltipArea, hoverPoint);
    }

    /** Задать callback при прочности &lt; 8 (остановка бота + уведомление). */
    public void setOnLowDurability(Runnable onLowDurability) {
        this.onLowDurability = onLowDurability;
    }

    /** Запускает цикл бота в отдельном потоке. */
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        lastWalkAt = System.currentTimeMillis();
        lastDirectionChangeAt = System.currentTimeMillis();
        lastDurabilityCheckAt = System.currentTimeMillis();
        lastCameraSwipeAt = System.currentTimeMillis();
        workerThread = new Thread(this::runLoop, "GameBot-worker");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    /** Останавливает бота. */
    public synchronized void stop() {
        running = false;
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
    }

    public boolean isRunning() {
        return running;
    }

    private void runLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                if (windowTrackingEnabled && !GameWindowHelper.isGameWindowForeground()) {
                    sleep(300);
                    continue;
                }
                long now = System.currentTimeMillis();
                if (durabilityCheckEnabled && now - lastDurabilityCheckAt >= DURABILITY_CHECK_INTERVAL_MS) {
                    lastDurabilityCheckAt = now;
                    OptionalInt durability = durabilityChecker.readDurability();
                    if (durability.isPresent() && durability.getAsInt() < MIN_DURABILITY) {
                        running = false;
                        Runnable cb = onLowDurability;
                        if (cb != null) {
                            cb.run();
                        }
                        return;
                    }
                }

                if (now - lastWalkAt >= WALK_INTERVAL_MS) {
                    if (walkRectangleEnabled) {
                        walkRectangleSide();
                    }
                    if (walkDiagonalEnabled) {
                        if (now - lastDirectionChangeAt >= WALK_DIRECTION_CHANGE_INTERVAL_MS) {
                            walkDirectionIndex = (walkDirectionIndex + 1) % WALK_DIRECTIONS.length;
                            lastDirectionChangeAt = now;
                        }
                        walkDiagonal();
                    }
                    lastWalkAt = now;
                }

                int cameraIntervalMs = (int) (cameraSwipeIntervalSec * 1000);
                if (cameraSwipeEnabled && cameraStartPoint != null && cameraEndPoint != null
                        && now - lastCameraSwipeAt >= cameraIntervalMs) {
                    doCameraSwipe(
                            new Point(cameraStartPoint.x, cameraStartPoint.y),
                            new Point(cameraEndPoint.x, cameraEndPoint.y));
                    lastCameraSwipeAt = now;
                }

                if (autoShootEnabled) {
                    if (running) {
                        aim();
                        sleep(AIM_TO_SHOOT_DELAY_MS);
                        pressKey(KeyEvent.VK_1);
                        sleep(reloadMs);
                    }
                    if (running) {
                        aim();
                        sleep(AIM_TO_SHOOT_DELAY_MS);
                        pressKey(KeyEvent.VK_2);
                        sleep(reloadMs);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /** Один шаг наискосок (раз в 5 сек вызывается, разворот — раз в 15 мин). */
    private void walkDiagonal() throws InterruptedException {
        int key1 = WALK_DIRECTIONS[walkDirectionIndex][0];
        int key2 = WALK_DIRECTIONS[walkDirectionIndex][1];
        robot.keyPress(key1);
        robot.keyPress(key2);
        sleep(WALK_STEP_DURATION_MS);
        robot.keyRelease(key1);
        robot.keyRelease(key2);
        sleep(WALK_STEP_PAUSE_MS);
    }

    /** Один шаг по текущей стороне прямоугольника; размер берётся из rectangleHeight/rectangleWidth. */
    private void walkRectangleSide() throws InterruptedException {
        int side = rectangleSideIndex % 4;
        int sideLength = (side == 0 || side == 2) ? rectangleHeight : rectangleWidth;
        int key = RECTANGLE_KEYS[side];
        robot.keyPress(key);
        sleep(WALK_STEP_DURATION_MS);
        robot.keyRelease(key);
        sleep(WALK_STEP_PAUSE_MS);
        rectangleStepOnSide++;
        if (rectangleStepOnSide >= sideLength) {
            rectangleSideIndex = (rectangleSideIndex + 1) % 4;
            rectangleStepOnSide = 0;
        }
    }

    /**
     * Свайп камеры от start к end: строго по горизонтали (Y = start.y), шагами.
     * Плавность задаёт размер шага и задержку: больше значение — мельче шаг и плавнее движение.
     */
    private void doCameraSwipe(Point start, Point end) throws InterruptedException {
        int endX = end.x;
        int y = start.y;
        int stepPx = Math.max(2, 22 - cameraSwipeSmoothness * 2);
        int stepDelayMs = Math.max(3, 18 - cameraSwipeSmoothness);

        robot.mouseMove(start.x, y);
        robot.delay(80);
        robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
        int step = endX >= start.x ? stepPx : -stepPx;
        for (int x = start.x; (step > 0 && x < endX) || (step < 0 && x > endX); x += step) {
            int nextX = step > 0 ? Math.min(x + step, endX) : Math.max(x + step, endX);
            robot.mouseMove(nextX, y);
            sleep(stepDelayMs);
        }
        robot.mouseMove(endX, y);
        sleep(CAMERA_SWIPE_MOVE_MS);
        robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);

        robot.delay(80);
        robot.mouseMove(start.x, y);
        robot.delay(80);
        robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
        robot.delay(40);
        robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
    }

    private void aim() {
        pressKey(KeyEvent.VK_A);
    }

    private void pressKey(int keyCode) {
        robot.keyPress(keyCode);
        robot.delay(40);
        robot.keyRelease(keyCode);
    }

    private static void sleep(int ms) throws InterruptedException {
        Thread.sleep(ms);
    }
}
