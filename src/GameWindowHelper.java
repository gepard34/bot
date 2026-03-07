import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.MouseInfo;
import java.util.Optional;

/**
 * Поиск окна игры по заголовку (Windows). Координаты курсора и подсказки считаются относительно окна.
 */
public final class GameWindowHelper {

    private static final String GAME_WINDOW_TITLE = "SteelGiants";

    private GameWindowHelper() {
    }

    /**
     * Возвращает границы окна игры в экранных координатах (x, y, width, height),
     * если ОС — Windows и окно с таким заголовком найдено.
     */
    public static Optional<Rectangle> findGameWindow() {
        if (!System.getProperty("os.name", "").toLowerCase().startsWith("win")) {
            return Optional.empty();
        }
        try {
            WinDef.HWND hwnd = User32.INSTANCE.FindWindow(null, GAME_WINDOW_TITLE);
            if (hwnd == null) {
                return Optional.empty();
            }
            WinDef.RECT rect = new WinDef.RECT();
            if (!User32.INSTANCE.GetWindowRect(hwnd, rect)) {
                return Optional.empty();
            }
            int w = rect.right - rect.left;
            int h = rect.bottom - rect.top;
            return Optional.of(new Rectangle(rect.left, rect.top, w, h));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    /**
     * Возвращает true, если активное (переднее) окно — SteelGiants.
     * На не-Windows всегда false, чтобы бот не слал ввод «в никуда».
     */
    public static boolean isGameWindowForeground() {
        if (!System.getProperty("os.name", "").toLowerCase().startsWith("win")) {
            return false;
        }
        try {
            WinDef.HWND fg = User32.INSTANCE.GetForegroundWindow();
            if (fg == null) {
                return false;
            }
            char[] buf = new char[256];
            int len = User32.INSTANCE.GetWindowText(fg, buf, buf.length);
            String title = len > 0 ? new String(buf, 0, len) : "";
            return GAME_WINDOW_TITLE.equals(title);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Текущее положение курсора в координатах окна SteelGiants (0,0 — левый верхний угол окна).
     * Если окно не найдено — empty.
     */
    public static Optional<Point> getCursorPositionInGameWindow() {
        Optional<Rectangle> window = findGameWindow();
        if (window.isEmpty()) {
            return Optional.empty();
        }
        Point screen = MouseInfo.getPointerInfo().getLocation();
        Rectangle r = window.get();
        return Optional.of(new Point(screen.x - r.x, screen.y - r.y));
    }
}
