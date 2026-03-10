import java.util.Scanner;

/**
 * Консольный запуск бота: без проверки прочности по экрану, без свайпа камеры.
 * Регулировка скорости стрельбы через задержку перезарядки (мс).
 */
public class MainConsole {

    private static final int RELOAD_MS_MIN = 300;
    private static final int RELOAD_MS_MAX = 3000;
    private static final int RELOAD_MS_DEFAULT = 700;

    public static void main(String[] args) {
        try {
            GameBot bot = new GameBot(false);
            bot.setDurabilityCheckEnabled(false);
            bot.setCameraSwipeEnabled(false);

            int reloadMs = RELOAD_MS_DEFAULT;
            if (args.length > 0) {
                try {
                    reloadMs = Integer.parseInt(args[0]);
                } catch (NumberFormatException e) {
                    System.err.println("Неверный аргумент задержки, используется " + RELOAD_MS_DEFAULT + " мс.");
                }
            }

            try (Scanner scanner = new Scanner(System.in)) {
                if (args.length == 0) {
                    System.out.print("Задержка перезарядки (мс, " + RELOAD_MS_MIN + "–" + RELOAD_MS_MAX + ") [" + RELOAD_MS_DEFAULT + "]: ");
                    String line = scanner.nextLine().trim();
                    if (!line.isEmpty()) {
                        try {
                            reloadMs = Integer.parseInt(line);
                        } catch (NumberFormatException e) {
                            System.err.println("Неверный ввод, используется " + RELOAD_MS_DEFAULT + " мс.");
                        }
                    }
                }

                reloadMs = Math.max(RELOAD_MS_MIN, Math.min(RELOAD_MS_MAX, reloadMs));
                bot.setReloadMs(reloadMs);

                System.out.print("Ходьба по прямоугольнику (д/н) [н]: ");
                String rectLine = scanner.nextLine().trim().toLowerCase();
                boolean walkRect = rectLine.startsWith("д") || rectLine.startsWith("y") || rectLine.equals("1");
                bot.setWalkRectangleEnabled(walkRect);
                if (walkRect) {
                    int rectHeight = 100;
                    int rectWidth = 50;
                    System.out.print("  Высота прямоугольника (1–500) [100]: ");
                    String hLine = scanner.nextLine().trim();
                    if (!hLine.isEmpty()) {
                        try {
                            rectHeight = Integer.parseInt(hLine);
                        } catch (NumberFormatException ignored) { }
                    }
                    System.out.print("  Ширина прямоугольника (1–500) [50]: ");
                    String wLine = scanner.nextLine().trim();
                    if (!wLine.isEmpty()) {
                        try {
                            rectWidth = Integer.parseInt(wLine);
                        } catch (NumberFormatException ignored) { }
                    }
                    rectHeight = Math.max(1, Math.min(500, rectHeight));
                    rectWidth = Math.max(1, Math.min(500, rectWidth));
                    bot.setRectangleSize(rectHeight, rectWidth);
                }

                System.out.print("Ходьба наискосок (д/н) [д]: ");
                String diagLine = scanner.nextLine().trim().toLowerCase();
                boolean walkDiag = diagLine.isEmpty() || diagLine.startsWith("д") || diagLine.startsWith("y") || diagLine.equals("1");
                if (!diagLine.isEmpty() && (diagLine.startsWith("н") || diagLine.startsWith("n") || diagLine.equals("0"))) {
                    walkDiag = false;
                }
                bot.setWalkDiagonalEnabled(walkDiag);

                System.out.println("Задержка перезарядки: " + bot.getReloadMs() + " мс. Окно игры должно быть в фокусе.");
                System.out.println("Нажмите Enter для остановки бота.");
                bot.start();

                scanner.nextLine();
                bot.stop();
                System.out.println("Бот остановлен.");
            }
        } catch (java.awt.AWTException e) {
            System.err.println("Ошибка инициализации Robot: " + e.getMessage());
            System.exit(1);
        }
    }
}
