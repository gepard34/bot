import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Читает прочность пушки с экрана: наведение на пушку (подсказка), захват области, OCR.
 * Нужно установить Tesseract и tessdata (русский: rus) — см. README.
 */
public class DurabilityChecker {

    /** Область экрана, где появляется подсказка с прочностью (настроить под свой интерфейс). */
    private final Rectangle tooltipArea;
    /** Точка, куда навести курсор, чтобы подсказка появилась (иконка пушки). Если null — не двигаем мышь. */
    private final Point hoverPoint;

    private final Robot robot;
    private final Tesseract tesseract;

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+");

    public DurabilityChecker(Robot robot, Rectangle tooltipArea, Point hoverPoint) {
        this.robot = robot;
        this.tooltipArea = tooltipArea;
        this.hoverPoint = hoverPoint;
        this.tesseract = new Tesseract();
        this.tesseract.setLanguage("rus+eng");
        this.tesseract.setPageSegMode(1); // single line / single block
    }

    /**
     * Захватывает область подсказки (при необходимости наводит мышь на пушку) и возвращает прочность.
     * Пусто — если не удалось распознать число (подсказка не видна или OCR не сработал).
     */
    public OptionalInt readDurability() {
        try {
            if (hoverPoint != null) {
                robot.mouseMove(hoverPoint.x, hoverPoint.y);
                robot.delay(350);
            }
            BufferedImage image = robot.createScreenCapture(tooltipArea);
            String text = tesseract.doOCR(image);
            return parseDurability(text);
        } catch (TesseractException e) {
            return OptionalInt.empty();
        }
    }

    /** Текущая прочность из подсказки вида "ПРОЧНОСТЬ: 19/70" — берём первое число (19). */
    private static OptionalInt parseDurability(String text) {
        if (text == null || text.isBlank()) {
            return OptionalInt.empty();
        }
        Matcher m = NUMBER_PATTERN.matcher(text);
        if (m.find()) {
            try {
                int value = Integer.parseInt(m.group());
                return OptionalInt.of(value);
            } catch (NumberFormatException ignored) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.empty();
    }
}
