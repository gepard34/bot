import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Окно управления ботом: запуск и остановка по кнопкам и по хоткею F9.
 * Точки камеры: кнопка (захват через 2 сек) или хоткеи − и =.
 */
public class BotFrame extends JFrame {

    private static final KeyStroke TOGGLE_HOTKEY = KeyStroke.getKeyStroke("F9");
    private static final KeyStroke CAMERA_START_HOTKEY = KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, 0);
    private static final KeyStroke CAMERA_END_HOTKEY = KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, 0);
    private static final int CAPTURE_DELAY_MS = 2000;

    private final GameBot bot;
    private final JButton startButton;
    private final JButton stopButton;
    private final JLabel statusLabel;
    private final JCheckBox durabilityCheckBox;
    private final JCheckBox walkRectangleCheckBox;
    private final JCheckBox walkDiagonalCheckBox;
    private final JSpinner rectangleHeightSpinner;
    private final JSpinner rectangleWidthSpinner;
    private final JCheckBox autoShootCheckBox;
    private final JCheckBox cameraSwipeCheckBox;
    private final JButton setCameraStartButton;
    private final JButton setCameraEndButton;
    private final JSpinner cameraStartXSpinner;
    private final JSpinner cameraStartYSpinner;
    private final JSpinner cameraEndXSpinner;
    private final JSpinner cameraEndYSpinner;
    private final JSpinner cameraIntervalSpinner;
    private final JSpinner cameraSmoothnessSpinner;
    private final JSlider opacitySlider;

    private static final int COORD_MAX = 10000;

    public BotFrame(GameBot bot) {
        this.bot = bot;
        bot.setOnLowDurability(() -> SwingUtilities.invokeLater(this::onLowDurability));
        setTitle("Игровой бот — управление");
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);

        startButton = new JButton("Запустить бота");
        stopButton = new JButton("Остановить бота");
        stopButton.setEnabled(false);

        walkRectangleCheckBox = new JCheckBox("По прямоугольнику", false);
        walkRectangleCheckBox.addActionListener(e -> bot.setWalkRectangleEnabled(walkRectangleCheckBox.isSelected()));

        rectangleHeightSpinner = new JSpinner(new SpinnerNumberModel(100, 1, 500, 1));
        rectangleHeightSpinner.addChangeListener(e -> applyRectangleSize());
        rectangleWidthSpinner = new JSpinner(new SpinnerNumberModel(50, 1, 500, 1));
        rectangleWidthSpinner.addChangeListener(e -> applyRectangleSize());

        walkDiagonalCheckBox = new JCheckBox("Наискосок", true);
        walkDiagonalCheckBox.addActionListener(e -> bot.setWalkDiagonalEnabled(walkDiagonalCheckBox.isSelected()));

        autoShootCheckBox = new JCheckBox("Автострельба", true);
        autoShootCheckBox.addActionListener(e -> bot.setAutoShootEnabled(autoShootCheckBox.isSelected()));

        durabilityCheckBox = new JCheckBox("Проверять прочность (останов при < 8)", false);
        durabilityCheckBox.addActionListener(e -> bot.setDurabilityCheckEnabled(durabilityCheckBox.isSelected()));

        cameraSwipeCheckBox = new JCheckBox("Свайп камеры", false);
        cameraSwipeCheckBox.addActionListener(e -> bot.setCameraSwipeEnabled(cameraSwipeCheckBox.isSelected()));

        setCameraStartButton = new JButton("Точка начала (−)");
        setCameraStartButton.setToolTipText("Нажмите кнопку или − при курсоре в нужном месте (при кнопке — захват через 2 сек)");
        setCameraStartButton.addActionListener(e -> scheduleCaptureCameraPoint(true));
        setCameraEndButton = new JButton("Точка конца (=)");
        setCameraEndButton.setToolTipText("Нажмите кнопку или = при курсоре в нужном месте (при кнопке — захват через 2 сек)");
        setCameraEndButton.addActionListener(e -> scheduleCaptureCameraPoint(false));
        cameraStartXSpinner = new JSpinner(new SpinnerNumberModel(0, 0, COORD_MAX, 1));
        cameraStartXSpinner.setToolTipText("X начальной точки (можно редактировать)");
        cameraStartYSpinner = new JSpinner(new SpinnerNumberModel(0, 0, COORD_MAX, 1));
        cameraStartYSpinner.setToolTipText("Y начальной точки");
        cameraEndXSpinner = new JSpinner(new SpinnerNumberModel(0, 0, COORD_MAX, 1));
        cameraEndXSpinner.setToolTipText("X конечной точки");
        cameraEndYSpinner = new JSpinner(new SpinnerNumberModel(0, 0, COORD_MAX, 1));
        cameraEndYSpinner.setToolTipText("Y конечной точки");
        cameraStartXSpinner.addChangeListener(e -> applyCameraStartFromSpinners());
        cameraStartYSpinner.addChangeListener(e -> applyCameraStartFromSpinners());
        cameraEndXSpinner.addChangeListener(e -> applyCameraEndFromSpinners());
        cameraEndYSpinner.addChangeListener(e -> applyCameraEndFromSpinners());
        initCameraSpinnersFromBot();
        cameraIntervalSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 300, 1));
        cameraIntervalSpinner.setToolTipText("Как часто повторять свайп (интервал в секундах)");
        cameraIntervalSpinner.addChangeListener(e -> applyCameraInterval());
        cameraSmoothnessSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 10, 1));
        cameraSmoothnessSpinner.setToolTipText("Плавность свайпа 1–10 (больше = плавнее)");
        cameraSmoothnessSpinner.addChangeListener(e -> applyCameraSmoothness());

        opacitySlider = new JSlider(20, 100, 100);
        opacitySlider.setToolTipText("Прозрачность окна бота (%)");
        opacitySlider.setPaintLabels(true);
        opacitySlider.setMajorTickSpacing(20);
        opacitySlider.addChangeListener(e -> applyOpacity());

        statusLabel = new JLabel("Бот остановлен (F9 — вкл/выкл)");
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);

        startButton.addActionListener(e -> startBot());
        stopButton.addActionListener(e -> stopBot());

        registerToggleHotkey();
        registerCameraHotkeys();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (bot.isRunning()) {
                    bot.stop();
                }
            }
        });

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        buttonsPanel.add(startButton);
        buttonsPanel.add(stopButton);

        JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        optionsPanel.add(walkRectangleCheckBox);
        optionsPanel.add(new JLabel("высота:"));
        optionsPanel.add(rectangleHeightSpinner);
        optionsPanel.add(new JLabel("ширина:"));
        optionsPanel.add(rectangleWidthSpinner);
        optionsPanel.add(walkDiagonalCheckBox);
        optionsPanel.add(autoShootCheckBox);
        optionsPanel.add(durabilityCheckBox);

        JPanel cameraPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cameraPanel.add(cameraSwipeCheckBox);
        cameraPanel.add(setCameraStartButton);
        cameraPanel.add(new JLabel("X:"));
        cameraPanel.add(cameraStartXSpinner);
        cameraPanel.add(new JLabel("Y:"));
        cameraPanel.add(cameraStartYSpinner);
        cameraPanel.add(setCameraEndButton);
        cameraPanel.add(new JLabel("X:"));
        cameraPanel.add(cameraEndXSpinner);
        cameraPanel.add(new JLabel("Y:"));
        cameraPanel.add(cameraEndYSpinner);
        cameraPanel.add(new JLabel("повтор (сек):"));
        cameraPanel.add(cameraIntervalSpinner);
        cameraPanel.add(new JLabel("плавность:"));
        cameraPanel.add(cameraSmoothnessSpinner);

        JPanel opacityPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        opacityPanel.add(new JLabel("Прозрачность окна:"));
        opacityPanel.add(opacitySlider);
        opacityPanel.add(new JLabel("%"));

        JPanel main = new JPanel(new BorderLayout(8, 8));
        main.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        main.add(statusLabel, BorderLayout.NORTH);
        main.add(buttonsPanel, BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.add(optionsPanel, BorderLayout.NORTH);
        south.add(cameraPanel, BorderLayout.CENTER);
        south.add(opacityPanel, BorderLayout.SOUTH);
        main.add(south, BorderLayout.SOUTH);

        setContentPane(main);
        pack();
        setLocationRelativeTo(null);
        applyOpacity();
    }

    /** Регистрирует хоткей F9 для включения/выключения бота (работает, когда окно в фокусе). */
    private void registerToggleHotkey() {
        JRootPane root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(TOGGLE_HOTKEY, "toggleBot");
        root.getActionMap().put("toggleBot", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (bot.isRunning()) {
                    stopBot();
                } else {
                    startBot();
                }
            }
        });
    }

    /** Хоткеи − и = — захват текущей позиции курсора как начальной/конечной точки камеры. */
    private void registerCameraHotkeys() {
        JRootPane root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(CAMERA_START_HOTKEY, "cameraStart");
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(CAMERA_END_HOTKEY, "cameraEnd");
        root.getActionMap().put("cameraStart", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                captureCameraPoint(true);
            }
        });
        root.getActionMap().put("cameraEnd", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                captureCameraPoint(false);
            }
        });
    }

    private void applyRectangleSize() {
        int h = (Integer) rectangleHeightSpinner.getValue();
        int w = (Integer) rectangleWidthSpinner.getValue();
        bot.setRectangleSize(h, w);
    }

    /** Захват текущей позиции курсора как точки камеры (вызывается по хоткею или по таймеру после кнопки). */
    private void captureCameraPoint(boolean isStart) {
        Point p = MouseInfo.getPointerInfo().getLocation();
        if (isStart) {
            cameraStartXSpinner.setValue(p.x);
            cameraStartYSpinner.setValue(p.y);
            applyCameraStartFromSpinners();
        } else {
            cameraEndXSpinner.setValue(p.x);
            cameraEndYSpinner.setValue(p.y);
            applyCameraEndFromSpinners();
        }
    }

    private void initCameraSpinnersFromBot() {
        Point start = bot.getCameraStartPoint();
        if (start != null) {
            cameraStartXSpinner.setValue(start.x);
            cameraStartYSpinner.setValue(start.y);
        }
        Point end = bot.getCameraEndPoint();
        if (end != null) {
            cameraEndXSpinner.setValue(end.x);
            cameraEndYSpinner.setValue(end.y);
        }
    }

    private void applyCameraStartFromSpinners() {
        int x = ((Number) cameraStartXSpinner.getValue()).intValue();
        int y = ((Number) cameraStartYSpinner.getValue()).intValue();
        bot.setCameraStartPoint(new Point(x, y));
    }

    private void applyCameraEndFromSpinners() {
        int x = ((Number) cameraEndXSpinner.getValue()).intValue();
        int y = ((Number) cameraEndYSpinner.getValue()).intValue();
        bot.setCameraEndPoint(new Point(x, y));
    }

    /** По нажатию кнопки — сообщение и захват через 2 сек (успеешь перевести курсор). */
    private void scheduleCaptureCameraPoint(boolean isStart) {
        JOptionPane.showMessageDialog(this,
                "Переведите курсор в нужное место. Захват через " + (CAPTURE_DELAY_MS / 1000) + " сек.",
                isStart ? "Точка начала" : "Точка конца",
                JOptionPane.INFORMATION_MESSAGE);
        Timer t = new Timer(CAPTURE_DELAY_MS, e -> {
            captureCameraPoint(isStart);
        });
        t.setRepeats(false);
        t.start();
    }

    private void applyOpacity() {
        int pct = opacitySlider.getValue();
        setOpacity(Math.max(0.2f, Math.min(1f, pct / 100f)));
    }

    private void applyCameraInterval() {
        double sec = ((Number) cameraIntervalSpinner.getValue()).doubleValue();
        bot.setCameraSwipeIntervalSeconds(sec);
    }

    private void applyCameraSmoothness() {
        int v = ((Number) cameraSmoothnessSpinner.getValue()).intValue();
        bot.setCameraSwipeSmoothness(v);
    }

    private void startBot() {
        bot.setWalkRectangleEnabled(walkRectangleCheckBox.isSelected());
        bot.setWalkDiagonalEnabled(walkDiagonalCheckBox.isSelected());
        applyRectangleSize();
        bot.setCameraSwipeEnabled(cameraSwipeCheckBox.isSelected());
        applyCameraInterval();
        applyCameraSmoothness();
        bot.setAutoShootEnabled(autoShootCheckBox.isSelected());
        bot.setDurabilityCheckEnabled(durabilityCheckBox.isSelected());
        bot.start();
        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        statusLabel.setText("Бот запущен (F9 — выкл)");
    }

    private void stopBot() {
        bot.stop();
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        statusLabel.setText("Бот остановлен (F9 — вкл)");
    }

    /** Вызывается при прочности &lt; 8: выключить бота и показать уведомление. */
    private void onLowDurability() {
        stopBot();
        JOptionPane.showMessageDialog(
                this,
                "Прочность пушки меньше 8. Бот выключен.",
                "Низкая прочность",
                JOptionPane.WARNING_MESSAGE
        );
    }
}
