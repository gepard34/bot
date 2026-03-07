import javax.swing.*;

/**
 * Точка входа: запуск окна управления игровым ботом.
 */
public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                GameBot bot = new GameBot();
                BotFrame frame = new BotFrame(bot);
                frame.setVisible(true);
            } catch (java.awt.AWTException e) {
                System.err.println("Не удалось создать Robot (нет доступа к вводу): " + e.getMessage());
                JOptionPane.showMessageDialog(
                        null,
                        "Ошибка инициализации бота: " + e.getMessage(),
                        "Ошибка",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}
