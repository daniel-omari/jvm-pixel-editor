package com.danielomari.pixeleditor.ui.MenuBar;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.ui.Icons;
import com.danielomari.pixeleditor.PixelGraphicEditor;
import com.danielomari.pixeleditor.util.FileActions;
import com.danielomari.pixeleditor.util.Help;
import com.danielomari.pixeleditor.util.Symmetry;
import com.danielomari.pixeleditor.util.tools.*;
import com.formdev.flatlaf.FlatClientProperties;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

// Builds the toolbars - the vertical tool palette and the top bar - plus each tool's settings panel.
public class MenuBars {
    public static JPanel verticalBar;
    public static JPanel horizontalBar;

    private static MenuBars instance;

    private JDialog textSettingsDialog; // floating Text settings panel
    private JDialog toolDialog;          // floating Brush/Pencil/Eraser/Shape settings panel

    // Tool buttons are toggles in one group, so the active tool stays highlighted.
    private final ButtonGroup toolGroup = new ButtonGroup();
    private final Map<Class<?>, AbstractButton> toolButtons = new HashMap<>();

    // Installed fonts minus symbol fonts. Checking every font is slow, so it's
    // done once rather than each time the Text settings open.
    private static List<String> textFonts;

    private MenuBars() {}

    private static CanvasPanel canvas() {
        return PixelGraphicEditor.getCanvas();
    }

    public void createVerticalMenuBar() {
        verticalBar = new JPanel();
        verticalBar.setLayout(new BoxLayout(verticalBar, BoxLayout.Y_AXIS));

        AbstractButton brush = toolButton(Icons.brush(), "Brush (B)", BrushTool.class);
        brush.addActionListener(e -> {
            canvas().setTool(new BrushTool());
            showBrushSettings(brush);
        });

        AbstractButton pencil = toolButton(Icons.pencil(), "Pencil (P)", PencilTool.class);
        pencil.addActionListener(e -> {
            canvas().setTool(new PencilTool());
            showPencilSettings(pencil);
        });

        AbstractButton eraser = toolButton(Icons.eraser(), "Eraser (E)", EraserTool.class);
        eraser.addActionListener(e -> {
            canvas().setTool(new EraserTool());
            showEraserSettings(eraser);
        });

        AbstractButton fill = toolButton(Icons.fill(), "Fill - click to flood-fill with the current colour", ColorTool.class);
        ColorTool colorTool = new ColorTool();
        fill.addActionListener(e -> canvas().setTool(colorTool));

        AbstractButton eyedropper = toolButton(Icons.eyedropper(), "Eyedropper (I)", EyedropperTool.class);
        eyedropper.addActionListener(e -> canvas().setTool(new EyedropperTool()));

        AbstractButton shape = toolButton(Icons.shape(), "Shape (S)", ShapeTool.class);
        shape.addActionListener(e -> {
            ShapeTool st = ShapeTool.getInstance();
            st.setCanvas(canvas());
            canvas().setTool(st);
            showShapeSettings(shape, st);
        });

        AbstractButton select = toolButton(Icons.select(), "Select - move, resize or copy a region (C)", SelectTool.class);
        select.addActionListener(e -> {
            SelectTool selectTool = SelectTool.getInstance();
            selectTool.setCanvas(CanvasPanel.getInstance());
            canvas().setTool(selectTool);
            selectTool.activate();
        });

        AbstractButton zoom = toolButton(Icons.zoom(), "Zoom (Z) - click to zoom in, right-click to zoom out, drag to scrub", MagnifierTool.class);
        Action zoomAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                canvas().setTool(new MagnifierTool(canvas()));
            }
        };
        zoom.addActionListener(zoomAction);
        verticalBar.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke('M'), "activateMagnifier");
        verticalBar.getActionMap().put("activateMagnifier", zoomAction);

        AbstractButton rotate = toolButton(Icons.rotate(), "Rotate / flip", RotateTool.class);
        rotate.addActionListener(e -> {
            RotateTool rotateTool = new RotateTool();
            canvas().setTool(rotateTool);
            showRotateOptions(rotate, rotateTool);
        });

        AbstractButton text = toolButton(Icons.text(), "Text (T)", TextTool.class);
        text.addActionListener(e -> {
            TextTool textTool = TextTool.getInstance();
            textTool.setCanvas(canvas());
            canvas().setTool(textTool);
            showTextSettings(text);
        });

        verticalBar.add(Box.createVerticalGlue()); // keep buttons compact at the top
    }

    // A compact, icon-only tool toggle; adds itself to the palette and group.
    private AbstractButton toolButton(Icon icon, String tooltip, Class<?> toolClass) {
        JToggleButton b = new JToggleButton(icon);
        b.setToolTipText(tooltip);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setMargin(new Insets(2, 2, 2, 2));
        b.setFocusable(false); // a focused button would swallow Space (pan)
        Dimension d = new Dimension(40, 40); // compact, square icon buttons
        b.setMinimumSize(d);
        b.setPreferredSize(d);
        b.setMaximumSize(d);
        toolGroup.add(b);
        toolButtons.put(toolClass, b);
        verticalBar.add(b);
        return b;
    }

    // Keep the highlighted tool button in sync with the canvas, including
    // tools chosen by keyboard shortcut. Called once the canvas exists.
    public void bindToCanvas(CanvasPanel canvas) {
        canvas.setOnToolChanged(this::highlightTool);
        highlightTool(canvas.getTool());
    }

    private void highlightTool(Tool tool) {
        AbstractButton b = (tool == null) ? null : toolButtons.get(tool.getClass());
        if (b != null) {
            b.setSelected(true);
        } else {
            toolGroup.clearSelection(); // e.g. the Insert helper tool
        }
    }

    // Top bar: flat toolbar-style buttons. (Exit lives in the Home menu, on
    // Ctrl+Q and on the window's close button.)
    public void createHorizontalMenuBar() {
        horizontalBar = new JPanel(new BorderLayout());
        horizontalBar.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));

        HorizontalButtons menus = new HorizontalButtons();
        JButton home = barButton("Home", "Canvas size, auto-save, theme, grid, layout and help");
        home.addActionListener(e -> menus.getHomeButton(home));
        JButton file = barButton("File", "New, open and save images and projects");
        file.addActionListener(e -> menus.getFileButton(file));
        JButton insert = barButton("Insert", "Insert an image onto the active layer (Ctrl+O)");
        insert.addActionListener(e -> FileActions.insertImage());
        JButton save = barButton("Save", "Save (Ctrl+S)");
        save.addActionListener(e -> FileActions.save());
        JButton undo = barButton("Undo", "Undo (Ctrl+Z)");
        undo.addActionListener(e -> CommandManager.getInstance().undo());
        JButton redo = barButton("Redo", "Redo (Ctrl+Y)");
        redo.addActionListener(e -> CommandManager.getInstance().redo());

        left.add(home);
        left.add(file);
        left.add(insert);
        left.add(barSeparator());
        left.add(save);
        left.add(barSeparator());
        left.add(undo);
        left.add(redo);
        horizontalBar.add(left, BorderLayout.WEST);

        // Undo / Redo are greyed out when there's nothing to undo / redo.
        Runnable syncHistory = () -> {
            undo.setEnabled(CommandManager.getInstance().canUndo());
            redo.setEnabled(CommandManager.getInstance().canRedo());
        };
        CommandManager.getInstance().addChangeListener(syncHistory);
        syncHistory.run();
    }

    private static JButton barButton(String text, String tooltip) {
        JButton b = new JButton(text);
        b.setToolTipText(tooltip);
        b.setFocusable(false); // a focused button would swallow Space (pan)
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        return b;
    }

    private static JComponent barSeparator() {
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(9, 20));
        return sep;
    }

    private static void showRotateOptions(AbstractButton parentButton, RotateTool rotateTool) {
        JPopupMenu rotateMenu = new JPopupMenu();

        String[] rotateTypeNames = {
                "Rotate Right 90\u00B0", "Rotate Left 90\u00B0", "Rotate 180\u00B0", "Flip Vertical", "Flip Horizontal"
        };
        RotateTool.RotateType[] rotateTypes = {
                RotateTool.RotateType.RIGHT, RotateTool.RotateType.LEFT, RotateTool.RotateType.OPPOSITE, RotateTool.RotateType.FLIPV, RotateTool.RotateType.FLIPH
        };

        for (int i = 0; i < rotateTypeNames.length; i++) {
            JMenuItem menuItem = new JMenuItem(rotateTypeNames[i]);
            RotateTool.RotateType rotateType = rotateTypes[i];

            menuItem.addActionListener(e -> {
                RotateTool.setRotateType(rotateType);
                rotateTool.rotate();  // Perform rotation when sub-button is clicked
            });
            rotateMenu.add(menuItem);
        }
        rotateMenu.show(parentButton, parentButton.getWidth(), 0);
    }

    // Helper method to set the default font
    private boolean isSymbolFont(String fontName) {
        try {
            // Create a temporary font instance
            Font font = new Font(fontName, Font.PLAIN, 12);
            
            // Test if the font can display basic Latin characters
            String testCharacters = "AaBbCcXxYyZz0123456789!@#$%^&*()";
            return font.canDisplayUpTo(testCharacters) != -1; // Returns true if it's a symbol font
        } catch (Exception e) {
            // Handle invalid fonts gracefully
            System.err.println("Error checking font: " + fontName);
            return true; // Exclude problematic fonts
        }
    }
    
    public static synchronized MenuBars getInstance() {
        if (instance == null) {
            instance = new MenuBars();
        }
        return instance;
    }

    // Floating Text settings panel anchored to the Text button: font, size,
    // bold / italic / underline, and a custom colour. Applies live to new text.
    private void showTextSettings(AbstractButton anchor) {
        if (textSettingsDialog != null && textSettingsDialog.isShowing()) {
            textSettingsDialog.toFront();
            return;
        }
        TextTool tt = TextTool.getInstance();

        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        if (textFonts == null) {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            textFonts = Arrays.stream(ge.getAvailableFontFamilyNames())
                    .filter(f -> !isSymbolFont(f)).sorted().collect(Collectors.toList());
        }
        JComboBox<String> fontCombo = new JComboBox<>(textFonts.toArray(new String[0]));
        fontCombo.setSelectedItem(tt.getSelectedFont());
        fontCombo.addActionListener(e -> {
            Object v = fontCombo.getSelectedItem();
            if (v != null) tt.setSelectedFont(v.toString());
        });
        panel.add(labeledField("Font", fontCombo));

        JSpinner size = new JSpinner(new SpinnerNumberModel(tt.getFontSize(), 1, 500, 1));
        size.addChangeListener(e -> tt.setFontSize((Integer) size.getValue()));
        panel.add(labeledField("Size", size));

        JToggleButton boldBtn = new JToggleButton("B", tt.isBold());
        boldBtn.setFont(boldBtn.getFont().deriveFont(Font.BOLD, 13f));
        boldBtn.addActionListener(e -> tt.setBold(boldBtn.isSelected()));
        JToggleButton italicBtn = new JToggleButton("I", tt.isItalic());
        italicBtn.setFont(italicBtn.getFont().deriveFont(Font.ITALIC, 13f));
        italicBtn.addActionListener(e -> tt.setItalic(italicBtn.isSelected()));
        JToggleButton underlineBtn = new JToggleButton("<html><u>U</u></html>", tt.isUnderline());
        underlineBtn.addActionListener(e -> tt.setUnderline(underlineBtn.isSelected()));
        JPanel styleRow = new JPanel(new GridLayout(1, 3, 4, 0));
        styleRow.add(boldBtn);
        styleRow.add(italicBtn);
        styleRow.add(underlineBtn);
        panel.add(labeledField("Style", styleRow));

        JButton colourBtn = new JButton("Choose...");
        colourBtn.setBackground(tt.getTextColor());
        colourBtn.addActionListener(e -> {
            Color c = JColorChooser.showDialog(anchor, "Text colour", tt.getTextColor());
            if (c != null) {
                tt.setTextColor(c);
                colourBtn.setBackground(c);
            }
        });
        panel.add(labeledField("Colour", colourBtn));

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(anchor), "Text Settings");
        dialog.setModalityType(Dialog.ModalityType.MODELESS);
        dialog.setContentPane(panel);
        dialog.pack();
        Point loc = anchor.getLocationOnScreen();
        dialog.setLocation(loc.x + anchor.getWidth() + 4, loc.y);
        dialog.setVisible(true);
        textSettingsDialog = dialog;
    }

    private JPanel labeledField(String label, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        JLabel l = new JLabel(label);
        l.setPreferredSize(new Dimension(54, 1));
        row.add(l, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return row;
    }

    // ---- size controls ----------------------------------------------------
    // A linear slider wastes almost all of its travel on large sizes (1-10 px
    // would share ~3% of a 1-300 track). These map the slider LOGARITHMICALLY,
    // so half the travel covers the small sizes where precision matters, and a
    // spinner alongside gives exact pixel input.

    private static final int SIZE_SLIDER_STEPS = 1000;

    private static int sliderToSize(int pos, int maxSize) {
        double t = pos / (double) SIZE_SLIDER_STEPS;
        return (int) Math.max(1, Math.round(Math.pow(maxSize, t)));
    }

    private static int sizeToSlider(int size, int maxSize) {
        int clamped = Math.max(1, Math.min(size, maxSize));
        return (int) Math.round(SIZE_SLIDER_STEPS * (Math.log(clamped) / Math.log(maxSize)));
    }

    // Log-mapped slider + exact-value spinner, kept in sync both ways.
    private JPanel sizeRow(int maxSize, int current, IntConsumer onChange) {
        JSlider slider = new JSlider(0, SIZE_SLIDER_STEPS, sizeToSlider(current, maxSize));
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(current, 1, maxSize, 1));
        boolean[] syncing = {false}; // guards against the two controls re-triggering each other

        slider.addChangeListener(e -> {
            if (syncing[0]) return;
            int size = sliderToSize(slider.getValue(), maxSize);
            syncing[0] = true;
            spinner.setValue(size);
            syncing[0] = false;
            onChange.accept(size);
        });
        spinner.addChangeListener(e -> {
            if (syncing[0]) return;
            int size = (Integer) spinner.getValue();
            syncing[0] = true;
            slider.setValue(sizeToSlider(size, maxSize));
            syncing[0] = false;
            onChange.accept(size);
        });

        spinner.setPreferredSize(new Dimension(64, spinner.getPreferredSize().height));
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.add(slider, BorderLayout.CENTER);
        row.add(spinner, BorderLayout.EAST);
        return row;
    }

    // Mirror drawing, shared by Brush, Pencil and Eraser.
    private static JComboBox<Symmetry.Mode> symmetryChooser() {
        JComboBox<Symmetry.Mode> box = new JComboBox<>(Symmetry.Mode.values());
        box.setSelectedItem(Symmetry.getMode());
        box.setToolTipText("Mirror strokes across the centre of the canvas");
        box.addActionListener(e -> Symmetry.setMode((Symmetry.Mode) box.getSelectedItem()));
        return box;
    }

    // Brush settings: style + size + opacity, in one floating panel.
    private void showBrushSettings(AbstractButton anchor) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        String[] styleNames = {"Natural", "Spray", "Dotted", "Oil"};
        BrushTool.BrushType[] types = {
                BrushTool.BrushType.option1, BrushTool.BrushType.option2,
                BrushTool.BrushType.option3, BrushTool.BrushType.option4
        };
        JComboBox<String> style = new JComboBox<>(styleNames);
        style.setSelectedIndex(BrushTool.getBrushType().ordinal());
        style.addActionListener(e -> BrushTool.setBrushType(types[style.getSelectedIndex()]));
        panel.add(labeledField("Style", style));

        panel.add(labeledField("Size", sizeRow(300, BrushTool.getSizePx(), BrushTool::setSizePx)));

        JSlider opacity = new JSlider(0, 100, Math.round(BrushTool.getOpacity() * 100));
        opacity.addChangeListener(e -> BrushTool.setOpacity(opacity.getValue() / 100f));
        panel.add(labeledField("Opacity", opacity));
        panel.add(labeledField("Mirror", symmetryChooser()));

        showToolDialog("Brush", anchor, panel);
    }

    // Pencil settings: size + opacity.
    private void showPencilSettings(AbstractButton anchor) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(labeledField("Size", sizeRow(200, PencilTool.getSize(), PencilTool::setSize)));

        JSlider opacity = new JSlider(0, 100, Math.round(PencilTool.getOpacity() * 100));
        opacity.addChangeListener(e -> PencilTool.setOpacity(opacity.getValue() / 100f));
        panel.add(labeledField("Opacity", opacity));
        panel.add(labeledField("Mirror", symmetryChooser()));

        showToolDialog("Pencil", anchor, panel);
    }

    // Eraser settings: size.
    private void showEraserSettings(AbstractButton anchor) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(labeledField("Size", sizeRow(400, EraserTool.getSize(), EraserTool::setSize)));
        panel.add(labeledField("Mirror", symmetryChooser()));
        showToolDialog("Eraser", anchor, panel);
    }

    // Shape settings: which shape to draw + the stroke width.
    private void showShapeSettings(AbstractButton anchor, ShapeTool shapeTool) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        String[] shapes = {"Rectangle", "Circle", "Line", "Triangle", "Pentagon", "Hexagon"};
        JComboBox<String> shapeBox = new JComboBox<>(shapes);
        shapeBox.setSelectedItem(shapeTool.getCurrentShape());
        shapeBox.addActionListener(e -> {
            Object v = shapeBox.getSelectedItem();
            if (v != null) shapeTool.setCurrentShape(v.toString());
        });
        panel.add(labeledField("Shape", shapeBox));
        JSlider stroke = new JSlider(1, 30, shapeTool.getStrokeWidth());
        stroke.addChangeListener(e -> shapeTool.setStrokeWidth(stroke.getValue()));
        panel.add(labeledField("Stroke", stroke));

        // Outline / filled / both; the fill colour is used for "Outline + fill".
        JComboBox<ShapeTool.FillStyle> style = new JComboBox<>(ShapeTool.FillStyle.values());
        style.setSelectedItem(shapeTool.getFillStyle());
        JButton fillColour = new JButton(" ");
        fillColour.setToolTipText("Fill colour (for Outline + fill)");
        fillColour.setBackground(shapeTool.getFillColour());
        fillColour.setEnabled(shapeTool.getFillStyle() == ShapeTool.FillStyle.OUTLINE_FILL);
        fillColour.addActionListener(e -> {
            Color c = JColorChooser.showDialog(anchor, "Fill colour", shapeTool.getFillColour());
            if (c != null) {
                shapeTool.setFillColour(c);
                fillColour.setBackground(c);
            }
        });
        style.addActionListener(e -> {
            ShapeTool.FillStyle chosen = (ShapeTool.FillStyle) style.getSelectedItem();
            shapeTool.setFillStyle(chosen);
            fillColour.setEnabled(chosen == ShapeTool.FillStyle.OUTLINE_FILL);
        });
        JPanel styleRow = new JPanel(new BorderLayout(6, 0));
        styleRow.add(style, BorderLayout.CENTER);
        fillColour.setPreferredSize(new Dimension(34, style.getPreferredSize().height));
        styleRow.add(fillColour, BorderLayout.EAST);
        panel.add(labeledField("Style", styleRow));

        // Also available while dragging: hold Shift / Alt.
        JCheckBox keep = new JCheckBox("Keep proportions (Shift)", shapeTool.isKeepProportions());
        keep.addActionListener(e -> shapeTool.setKeepProportions(keep.isSelected()));
        panel.add(keep);
        JCheckBox centre = new JCheckBox("Draw from centre (Alt)", shapeTool.isDrawFromCenter());
        centre.addActionListener(e -> shapeTool.setDrawFromCenter(centre.isSelected()));
        panel.add(centre);

        JLabel hint = new JLabel("<html>After drawing: drag to move, handles to resize or rotate<br>"
                + "(Ctrl+Z steps back). Enter or click away to place, Esc to discard.</html>");
        hint.setFont(hint.getFont().deriveFont(11f));
        hint.setForeground(UIManager.getColor("Label.disabledForeground"));
        panel.add(hint);
        showToolDialog("Shape", anchor, panel);
    }

    // Shared floating settings dialog anchored to a tool button.
    private void showToolDialog(String title, AbstractButton anchor, JComponent content) {
        if (toolDialog != null) toolDialog.dispose();
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(anchor), title);
        d.setModalityType(Dialog.ModalityType.MODELESS);
        d.setContentPane(content);
        d.pack();
        Point loc = anchor.getLocationOnScreen();
        d.setLocation(loc.x + anchor.getWidth() + 4, loc.y);
        d.setVisible(true);
        toolDialog = d;
    }

    public void showHelpDocumentation() {
        // Create and show the help dialog using the existing Help class
        Frame parentFrame = (Frame) SwingUtilities.getWindowAncestor(PixelGraphicEditor.getCanvas());
        Help helpTool = new Help(parentFrame);
        helpTool.showHelp();
    }
}
