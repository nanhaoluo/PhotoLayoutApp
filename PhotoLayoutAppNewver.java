import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingWorker;
import javax.imageio.ImageIO;
import java.awt.datatransfer.*;
import java.awt.dnd.*;
import java.awt.print.*;
import javax.print.*;
import javax.print.attribute.*;
import javax.print.attribute.standard.*;
import java.awt.Desktop;

/**
 * 照片排版工具主类
 * 支持高质量图像排版、色块检测、安全边距等功能
 * 
 * @author nanhaoluo
 */
public class PhotoLayoutApp extends JFrame {
	private static final long serialVersionUID = 1L;
	
	// 常量定义
	private static final String CUSTOM_SIZE_NAME = "自定义";
	private static final String JPG_FORMAT = "jpg";
	private static final String JPEG_FORMAT = "jpeg";
	private static final String PNG_FORMAT = "png";
	private static final String JPG_EXTENSION = ".jpg";
	private static final String JPEG_EXTENSION = ".jpeg";
	private static final String PNG_EXTENSION = ".png";
	private static final int DEFAULT_MARGIN = 15;  // 增加默认边距
	private static final int PANEL_SPACING = 12;   // 面板间距
	private static final int COMPONENT_SPACING = 8; // 组件间距
	private static final int SECTION_SPACING = 20;  // 区域间距
	private static final int MIN_COLOR_BLOCK_SIZE = 5;
	private static final int MAX_COLOR_BLOCK_SIZE = 10;
	private static final int COLOR_BLOCK_BORDER = 1;
	private static final int PREVIEW_DPI = 300;
	
	// UI颜色常量
	private static final Color PANEL_BACKGROUND = new Color(248, 249, 250);
	private static final Color BORDER_COLOR = new Color(220, 223, 230);
	private static final Color ACCENT_COLOR = new Color(59, 130, 246);
	private static final Color SUCCESS_COLOR = new Color(34, 197, 94);
	private static final Color WARNING_COLOR = new Color(245, 158, 11);
	
	// 打印机类型枚举
	private enum PrinterType {
		/** 标准CMYK打印机 */
		CMYK("CMYK打印机"),
		/** 六色打印机 */
		SIX_COLOR("六色打印机"),
		/** 八色打印机 */
		EIGHT_COLOR("八色打印机"),
		/** 十二色打印机 */
		TWELVE_COLOR("十二色打印机");
		
		private final String displayName;
		
		PrinterType(String displayName) {
			this.displayName = displayName;
		}
		
		@Override
		public String toString() {
			return displayName;
		}
	}
	
	/**
	 * 预览面板组件
	 */
	private JPanel previewPanel;
	private JComboBox<PhotoSize> photoSizeCombo;
	private JComboBox<PaperSize> paperSizeCombo;
	private JComboBox<String> orientationCombo;
	
	/**
	 * 图片适应模式选择器
	 */
	private JComboBox<String> imageFitModeCombo;
	private JSpinner spacingSpinner;
	private JSpinner lineWidthSpinner;
	private JSpinner bleedLineSpinner;
	
	/**
	 * 安全边距相关控件
	 */
	private JSpinner safeMarginTopSpinner;
	private JSpinner safeMarginBottomSpinner;
	private JSpinner safeMarginLeftSpinner;
	private JSpinner safeMarginRightSpinner;
	private JComboBox<PrinterType> printerTypeCombo;
	
	/**
	 * 图片偏移调节器
	 */
	private JSpinner imageOffsetSpinner;
	private JComboBox<Integer> dpiCombo;
	
	/**
	 * 辅助线控件
	 */
	private JCheckBox showCutLinesCheck;
	private JCheckBox showBleedLinesCheck;
	private JCheckBox showColorPaletteCheck;
	
	private JButton colorButton;
	private JButton bleedColorButton;
	private JButton bgColorButton;
	private JButton importButton;
	private JButton exportButton;
	private JButton printButton;
	private JTextField customWidthField;
	private JTextField customHeightField;
	private JLabel statusLabel;
	private JProgressBar progressBar;
	
	/**
	 * 源图像数据
	 */
	private BufferedImage sourceImage;
	
	/**
	 * 布局图像数据
	 */
	private BufferedImage layoutImage;
	private BufferedImage displayImage;
	private Color lineColor = Color.BLACK;
	private Color bleedLineColor = Color.RED;
	private Color bgColor = Color.WHITE;
	private LayoutResult currentLayout;
	private boolean showCutLines = true;
	private boolean showBleedLines = true;
	private boolean showColorPalette = false;
	
	/**
	 * 预设照片尺寸数组
	 */
	private static final PhotoSize[] PHOTO_SIZES = {
			new PhotoSize("小一寸", 22, 32),
			new PhotoSize("一寸", 25, 35),
			new PhotoSize("大一寸", 33, 48),
			new PhotoSize("二寸", 35, 49),
			new PhotoSize("小二寸", 35, 45),
			new PhotoSize("五寸", 89, 127),
			new PhotoSize(CUSTOM_SIZE_NAME, 0, 0)
	};
	
	/**
	 * 通用错误处理方法 - 显示错误消息给用户
	 * @param message 错误消息
	 * @param exception 异常对象（可选）
	 */
	private void handleError(String message, Exception exception) {
		String fullMessage = message;
		if (exception != null) {
			fullMessage += ": " + exception.getMessage();
		}
		JOptionPane.showMessageDialog(this, fullMessage, "错误", JOptionPane.ERROR_MESSAGE);
		updateStatus("错误: " + message);
	}
	
	/**
	 * 通用错误处理方法 - 仅显示错误消息
	 * @param message 错误消息
	 */
	private void handleError(String message) {
		handleError(message, null);
	}
	
	/**
	 * 通用成功消息处理方法
	 * @param message 成功消息
	 */
	private void handleSuccess(String message) {
		JOptionPane.showMessageDialog(this, message, "成功", JOptionPane.INFORMATION_MESSAGE);
		updateStatus(message);
	}
	
	/**
	 * 静默错误处理方法 - 不显示对话框，仅更新状态
	 * @param message 错误消息
	 * @param exception 异常对象（可选）
	 */
	private void handleSilentError(String message, Exception exception) {
		String fullMessage = message;
		if (exception != null) {
			fullMessage += ": " + exception.getMessage();
		}
		updateStatus("错误: " + fullMessage);
	}
	
	/**
	 * 创建标准的文件过滤器
	 * @return 图片文件过滤器
	 */
	private FileNameExtensionFilter createImageFileFilter() {
		return new FileNameExtensionFilter("图片文件 (*.jpg, *.jpeg, *.png)", 
			JPG_FORMAT, JPEG_FORMAT, PNG_FORMAT);
	}
	
	/**
	 * 为文件选择器设置标准的图片文件过滤器
	 * @param fileChooser 文件选择器
	 */
	private void setupImageFileFilters(JFileChooser fileChooser) {
		fileChooser.setFileFilter(createImageFileFilter());
		fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("PNG 文件", PNG_FORMAT));
		fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("JPG 文件", JPG_FORMAT, JPEG_FORMAT));
	}
	
	private static final PaperSize[] PAPER_SIZES = {
			new PaperSize("六寸", 152, 102),
			new PaperSize("七寸", 178, 127),
			new PaperSize("A4", 297, 210),
			new PaperSize("A5", 210, 148),
			new PaperSize("A6", 148, 105)
	};
	
	/**
	 * 不同打印机类型的测试色块
	 */
	private static final Color[][] PRINTER_COLORS = {
		// CMYK基础色
		{Color.BLACK, Color.WHITE, Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.RED},
		// 六色打印机（CMYK + 浅青浅品红）
		{Color.BLACK, Color.WHITE, Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.RED,
		 new Color(128, 255, 255), new Color(255, 128, 255)},
		// 八色打印机（六色 + 灰色调）
		{Color.BLACK, Color.WHITE, Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.RED,
		 new Color(128, 255, 255), new Color(255, 128, 255), 
		 new Color(64, 64, 64), new Color(192, 192, 192)},
		// 十二色专业打印机（修复数组长度）
		{Color.BLACK, Color.WHITE, Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.RED,
		 new Color(128, 255, 255), new Color(255, 128, 255), Color.GREEN, Color.BLUE,
		 new Color(255, 128, 0), new Color(128, 0, 128)}
	};
	
	public PhotoLayoutApp() {
		// 设置现代化外观
		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			// 设置更好的字体渲染
			System.setProperty("awt.useSystemAAFontSettings", "on");
			System.setProperty("swing.aatext", "true");
		} catch (Exception e) {
			handleSilentError("外观设置失败", e);
		}
		
		initializeComponents();
		setupLayout();
		setupEventListeners();
		updateButtonStates();
		
		setTitle("照片排版工具");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setSize(1280, 850);  // 增加窗口尺寸
		setLocationRelativeTo(null);
		setMinimumSize(new Dimension(1100, 700));  // 增加最小尺寸
		
		// 设置现代化背景色
		getContentPane().setBackground(PANEL_BACKGROUND);
		
		// 添加窗口大小变化监听器，实现响应式布局
		addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentResized(java.awt.event.ComponentEvent e) {
				SwingUtilities.invokeLater(() -> {
					adjustLayoutForWindowSize();
				});
			}
		});
	}
	
	private void initializeComponents() {
		photoSizeCombo = new JComboBox<>(PHOTO_SIZES);
		paperSizeCombo = new JComboBox<>(PAPER_SIZES);
		orientationCombo = new JComboBox<>(new String[]{"纵向", "横向"});
		
		imageFitModeCombo = new JComboBox<>(new String[]{"拉伸适应", "等比裁剪", "等比填充"});
		imageFitModeCombo.setSelectedIndex(1);
		
		spacingSpinner = new JSpinner(new SpinnerNumberModel(2, 0, 20, 1));
		lineWidthSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 5, 1));
		bleedLineSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 10, 1));
		
		// 初始化安全边距控件
		safeMarginTopSpinner = new JSpinner(new SpinnerNumberModel(5, 0, 20, 1));
		safeMarginBottomSpinner = new JSpinner(new SpinnerNumberModel(5, 0, 20, 1));
		safeMarginLeftSpinner = new JSpinner(new SpinnerNumberModel(5, 0, 20, 1));
		safeMarginRightSpinner = new JSpinner(new SpinnerNumberModel(5, 0, 20, 1));
		printerTypeCombo = new JComboBox<>(PrinterType.values());
		
		imageOffsetSpinner = new JSpinner(new SpinnerNumberModel(0, -50, 50, 5));
		
		Integer[] dpiOptions = {72, 150, 300, 600, 1200};
		dpiCombo = new JComboBox<>(dpiOptions);
		dpiCombo.setSelectedItem(300);
		
		// 辅助线选项
		showCutLinesCheck = new JCheckBox("显示切割线", true);
		showBleedLinesCheck = new JCheckBox("显示出血线", true);
		showColorPaletteCheck = new JCheckBox("显示色块", false);
		
		// 设置复选框样式
		Font checkBoxFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		showCutLinesCheck.setFont(checkBoxFont);
		showBleedLinesCheck.setFont(checkBoxFont);
		showColorPaletteCheck.setFont(checkBoxFont);
		
		colorButton = new JButton("🎨 切割线颜色");
		styleColorButton(colorButton, lineColor);
		
		bleedColorButton = new JButton("🎨 出血线颜色");
		styleColorButton(bleedColorButton, bleedLineColor);
		
		bgColorButton = new JButton("🎨 背景颜色");
		styleColorButton(bgColorButton, bgColor);
		
		importButton = new JButton("📁 导入照片");
		styleActionButton(importButton, ACCENT_COLOR);
		
		exportButton = new JButton("导出图片");
		styleActionButton(exportButton, SUCCESS_COLOR);
		
		printButton = new JButton("直接打印");
		styleActionButton(printButton, WARNING_COLOR);
		
		customWidthField = new JTextField("25", 5);
		customHeightField = new JTextField("35", 5);
		
		statusLabel = new JLabel("就绪");
		progressBar = new JProgressBar();
		progressBar.setVisible(false);
		
		previewPanel = new PreviewPanel();
		previewPanel.setPreferredSize(new Dimension(650, 550));  // 增加预览面板尺寸
		previewPanel.setBorder(createStyledBorder("预览区域"));
		previewPanel.setBackground(Color.WHITE);
		
		// 优化组件尺寸
		optimizeComponentSizes();
	}
	
	private void optimizeComponentSizes() {
		// 设置下拉框的统一尺寸
		Dimension comboBoxSize = new Dimension(140, 28);
		photoSizeCombo.setPreferredSize(comboBoxSize);
		paperSizeCombo.setPreferredSize(comboBoxSize);
		orientationCombo.setPreferredSize(comboBoxSize);
		imageFitModeCombo.setPreferredSize(comboBoxSize);
		printerTypeCombo.setPreferredSize(comboBoxSize);
		dpiCombo.setPreferredSize(comboBoxSize);
		
		// 设置微调器的统一尺寸
		Dimension spinnerSize = new Dimension(80, 28);
		spacingSpinner.setPreferredSize(spinnerSize);
		lineWidthSpinner.setPreferredSize(spinnerSize);
		bleedLineSpinner.setPreferredSize(spinnerSize);
		safeMarginTopSpinner.setPreferredSize(spinnerSize);
		safeMarginBottomSpinner.setPreferredSize(spinnerSize);
		safeMarginLeftSpinner.setPreferredSize(spinnerSize);
		safeMarginRightSpinner.setPreferredSize(spinnerSize);
		imageOffsetSpinner.setPreferredSize(spinnerSize);
		
		// 设置文本框的统一尺寸
		Dimension textFieldSize = new Dimension(60, 28);
		customWidthField.setPreferredSize(textFieldSize);
		customHeightField.setPreferredSize(textFieldSize);
		
		// 设置按钮的最小尺寸
		Dimension buttonMinSize = new Dimension(120, 32);
		colorButton.setMinimumSize(buttonMinSize);
		bleedColorButton.setMinimumSize(buttonMinSize);
		bgColorButton.setMinimumSize(buttonMinSize);
		
		Dimension actionButtonSize = new Dimension(140, 36);
		importButton.setPreferredSize(actionButtonSize);
		exportButton.setPreferredSize(actionButtonSize);
		printButton.setPreferredSize(actionButtonSize);
		
		// 为所有组件设置字体
		Font componentFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		setComponentFont(componentFont);
	}
	
	private void setComponentFont(Font font) {
		// 设置下拉框字体
		photoSizeCombo.setFont(font);
		paperSizeCombo.setFont(font);
		orientationCombo.setFont(font);
		imageFitModeCombo.setFont(font);
		printerTypeCombo.setFont(font);
		dpiCombo.setFont(font);
		
		// 设置微调器字体
		spacingSpinner.setFont(font);
		lineWidthSpinner.setFont(font);
		bleedLineSpinner.setFont(font);
		safeMarginTopSpinner.setFont(font);
		safeMarginBottomSpinner.setFont(font);
		safeMarginLeftSpinner.setFont(font);
		safeMarginRightSpinner.setFont(font);
		imageOffsetSpinner.setFont(font);
		
		// 设置文本框字体
		customWidthField.setFont(font);
		customHeightField.setFont(font);
		
		// 设置按钮字体
		colorButton.setFont(font);
		bleedColorButton.setFont(font);
		bgColorButton.setFont(font);
		importButton.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
		exportButton.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
		printButton.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
		
		// 设置状态标签字体
		statusLabel.setFont(font);
	}
	
	/**
	 * 根据窗口大小调整布局
	 * 实现响应式设计
	 */
	private void adjustLayoutForWindowSize() {
		int windowWidth = getWidth();
		int windowHeight = getHeight();
		
		// 根据窗口宽度调整控制面板宽度
		Component[] components = getContentPane().getComponents();
		for (Component comp : components) {
			if (comp instanceof JScrollPane) {
				JScrollPane scrollPane = (JScrollPane) comp;
				if (scrollPane.getViewport().getView() instanceof JPanel) {
					// 这是控制面板的滚动窗格
					int newWidth;
					if (windowWidth < 1200) {
						newWidth = 300;  // 小窗口时缩小控制面板
					} else if (windowWidth < 1400) {
						newWidth = 340;  // 中等窗口
					} else {
						newWidth = 380;  // 大窗口时扩大控制面板
					}
					scrollPane.setPreferredSize(new Dimension(newWidth, scrollPane.getHeight()));
					break;
				}
			}
		}
		
		// 根据窗口高度调整字体大小
		Font baseFont;
		if (windowHeight < 750) {
			baseFont = new Font(Font.SANS_SERIF, Font.PLAIN, 11);  // 小窗口用小字体
		} else if (windowHeight < 900) {
			baseFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);  // 中等窗口
		} else {
			baseFont = new Font(Font.SANS_SERIF, Font.PLAIN, 13);  // 大窗口用大字体
		}
		
		// 应用字体调整
		setComponentFont(baseFont);
		
		// 重新验证和重绘布局
		revalidate();
		repaint();
	}
	
	/**
	 * 创建样式化的边框
	 */
	private TitledBorder createStyledBorder(String title) {
		TitledBorder border = BorderFactory.createTitledBorder(
			BorderFactory.createLineBorder(BORDER_COLOR, 1), 
			title
		);
		border.setTitleFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
		border.setTitleColor(new Color(75, 85, 99));
		return border;
	}
	
	/**
	 * 设置颜色按钮样式
	 */
	private void styleColorButton(JButton button, Color color) {
		button.setBackground(color);
		button.setOpaque(true);
		button.setBorderPainted(false);
		button.setFocusPainted(false);
		button.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
		button.setPreferredSize(new Dimension(120, 28));
		button.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(BORDER_COLOR, 1),
			BorderFactory.createEmptyBorder(4, 8, 4, 8)
		));
	}
	
	/**
	 * 设置操作按钮样式
	 */
	private void styleActionButton(JButton button, Color backgroundColor) {
		button.setBackground(backgroundColor);
		button.setForeground(Color.WHITE);
		button.setOpaque(true);
		button.setBorderPainted(false);
		button.setFocusPainted(false);
		button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
		button.setPreferredSize(new Dimension(130, 32));
		button.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
		
		// 添加圆角边框效果
		button.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(backgroundColor.darker(), 1),
			BorderFactory.createEmptyBorder(6, 12, 6, 12)
		));
		
		// 添加图标支持（如果按钮文本包含特定关键词）
		String text = button.getText();
		if (text != null) {
			// 移除emoji图标，保持简洁设计
		}
		
		// 增强的鼠标悬停和点击效果
		button.addMouseListener(new java.awt.event.MouseAdapter() {
			Color originalColor = backgroundColor;
			Color hoverColor = backgroundColor.brighter();
			Color pressedColor = backgroundColor.darker();
			
			@Override
			public void mouseEntered(java.awt.event.MouseEvent e) {
				button.setBackground(hoverColor);
				button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				// 添加轻微的阴影效果
				button.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createLineBorder(hoverColor.darker(), 2),
					BorderFactory.createEmptyBorder(5, 11, 5, 11)
				));
			}
			
			@Override
			public void mouseExited(java.awt.event.MouseEvent e) {
				button.setBackground(originalColor);
				button.setCursor(Cursor.getDefaultCursor());
				button.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createLineBorder(originalColor.darker(), 1),
					BorderFactory.createEmptyBorder(6, 12, 6, 12)
				));
			}
			
			@Override
			public void mousePressed(java.awt.event.MouseEvent e) {
				button.setBackground(pressedColor);
				// 按下时的视觉反馈
				button.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createLoweredBevelBorder(),
					BorderFactory.createEmptyBorder(6, 12, 6, 12)
				));
			}
			
			@Override
			public void mouseReleased(java.awt.event.MouseEvent e) {
				if (button.contains(e.getPoint())) {
					button.setBackground(hoverColor);
					button.setBorder(BorderFactory.createCompoundBorder(
						BorderFactory.createLineBorder(hoverColor.darker(), 2),
						BorderFactory.createEmptyBorder(5, 11, 5, 11)
					));
				} else {
					button.setBackground(originalColor);
					button.setBorder(BorderFactory.createCompoundBorder(
						BorderFactory.createLineBorder(originalColor.darker(), 1),
						BorderFactory.createEmptyBorder(6, 12, 6, 12)
					));
				}
			}
		});
	}
	
	/**
	 * 设置主界面布局
	 */
	private void setupLayout() {
		setLayout(new BorderLayout());
		
		JToolBar toolBar = createToolBar();
		JScrollPane controlScrollPane = createControlPanel();
		JPanel previewContainer = createPreviewContainer();
		JPanel statusPanel = createStatusPanel();
		
		add(toolBar, BorderLayout.NORTH);
		add(controlScrollPane, BorderLayout.WEST);
		add(previewContainer, BorderLayout.CENTER);
		add(statusPanel, BorderLayout.SOUTH);
	}
	
	/**
	 * 创建工具栏
	 */
	private JToolBar createToolBar() {
		JToolBar toolBar = new JToolBar();
		toolBar.setFloatable(false);
		toolBar.setBackground(PANEL_BACKGROUND);
		toolBar.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR),
			BorderFactory.createEmptyBorder(COMPONENT_SPACING, DEFAULT_MARGIN, COMPONENT_SPACING, DEFAULT_MARGIN)
		));
		
		addToolBarButtons(toolBar);
		addToolBarTitle(toolBar);
		
		return toolBar;
	}
	
	/**
	 * 添加工具栏按钮
	 */
	private void addToolBarButtons(JToolBar toolBar) {
		toolBar.add(importButton);
		toolBar.addSeparator();
		toolBar.add(exportButton);
		toolBar.add(printButton);
	}
	
	/**
	 * 添加工具栏标题
	 */
	private void addToolBarTitle(JToolBar toolBar) {
		toolBar.add(Box.createHorizontalGlue());
		JLabel titleLabel = new JLabel("排版工具");
		titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
		titleLabel.setForeground(new Color(64, 64, 64));
		toolBar.add(titleLabel);
		toolBar.add(Box.createHorizontalStrut(DEFAULT_MARGIN));
	}
	
	/**
	 * 创建控制面板
	 */
	private JScrollPane createControlPanel() {
		JPanel controlPanel = new JPanel();
		controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
		controlPanel.setBackground(PANEL_BACKGROUND);
		controlPanel.setBorder(BorderFactory.createEmptyBorder(DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN));
		
		addControlPanelSections(controlPanel);
		
		return createControlScrollPane(controlPanel);
	}
	
	/**
	 * 添加控制面板各个部分
	 */
	private void addControlPanelSections(JPanel controlPanel) {
		JPanel pageSettingsPanel = createPageSettingsPanel();
		JPanel imagePanel = createImagePanel();
		JPanel auxiliaryPanel = createAuxiliaryPanel();
		JPanel printPanel = createPrintPanel();
		
		controlPanel.add(pageSettingsPanel);
		controlPanel.add(Box.createVerticalStrut(SECTION_SPACING));
		controlPanel.add(imagePanel);
		controlPanel.add(Box.createVerticalStrut(SECTION_SPACING));
		controlPanel.add(auxiliaryPanel);
		controlPanel.add(Box.createVerticalStrut(SECTION_SPACING));
		controlPanel.add(printPanel);
		controlPanel.add(Box.createVerticalGlue());
	}
	
	/**
	 * 创建控制面板滚动容器
	 */
	private JScrollPane createControlScrollPane(JPanel controlPanel) {
		JScrollPane controlScrollPane = new JScrollPane(controlPanel);
		controlScrollPane.setPreferredSize(new Dimension(340, 0));
		controlScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		controlScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		controlScrollPane.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, BORDER_COLOR));
		controlScrollPane.getVerticalScrollBar().setUnitIncrement(16);
		return controlScrollPane;
	}
	
	/**
	 * 创建预览容器
	 */
	private JPanel createPreviewContainer() {
		JPanel previewContainer = new JPanel(new BorderLayout());
		previewContainer.setBackground(Color.WHITE);
		previewContainer.setBorder(BorderFactory.createEmptyBorder(DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN));
		
		JScrollPane previewScrollPane = new JScrollPane(previewPanel);
		previewScrollPane.setBorder(null);
		previewScrollPane.setBackground(Color.WHITE);
		previewContainer.add(previewScrollPane, BorderLayout.CENTER);
		
		return previewContainer;
	}
	
	/**
	 * 创建状态栏
	 */
	private JPanel createStatusPanel() {
		JPanel statusPanel = new JPanel(new BorderLayout());
		statusPanel.setBackground(PANEL_BACKGROUND);
		statusPanel.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR),
			BorderFactory.createEmptyBorder(COMPONENT_SPACING, DEFAULT_MARGIN, COMPONENT_SPACING, DEFAULT_MARGIN)
		));
		
		JPanel statusLeft = createStatusLeftPanel();
		statusPanel.add(statusLeft, BorderLayout.WEST);
		statusPanel.add(progressBar, BorderLayout.CENTER);
		
		return statusPanel;
	}
	
	/**
	 * 创建状态栏左侧面板
	 */
	private JPanel createStatusLeftPanel() {
		JPanel statusLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		statusLeft.setBackground(PANEL_BACKGROUND);
		
		JLabel statusLabelPrefix = new JLabel("状态: ");
		statusLabelPrefix.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		statusLabelPrefix.setForeground(new Color(96, 96, 96));
		
		statusLeft.add(statusLabelPrefix);
		statusLeft.add(statusLabel);
		
		return statusLeft;
	}
	
	/**
	 * 创建页面设置面板
	 * 包含照片尺寸、纸张设置和色块选项
	 * 
	 * @return 页面设置面板
	 */
	private JPanel createPageSettingsPanel() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(Color.WHITE);
		panel.setBorder(createStyledBorder("页面设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		gbc.anchor = GridBagConstraints.WEST;
		
		// 照片尺寸部分
		gbc.gridx = 0; gbc.gridy = 0;
		JLabel photoSizeLabel = new JLabel("照片尺寸:");
		photoSizeLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		photoSizeLabel.setForeground(new Color(64, 64, 64));
		panel.add(photoSizeLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(photoSizeCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel widthLabel = new JLabel("宽度(mm):");
		widthLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		widthLabel.setForeground(new Color(64, 64, 64));
		panel.add(widthLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(customWidthField, gbc);
		
		gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel heightLabel = new JLabel("高度(mm):");
		heightLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		heightLabel.setForeground(new Color(64, 64, 64));
		panel.add(heightLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(customHeightField, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.insets = new Insets(PANEL_SPACING, 0, PANEL_SPACING, 0);
		JSeparator separator1 = new JSeparator();
		separator1.setForeground(BORDER_COLOR);
		panel.add(separator1, gbc);
		
		// 纸张设置部分
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel paperSizeLabel = new JLabel("纸张尺寸:");
		paperSizeLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		paperSizeLabel.setForeground(new Color(64, 64, 64));
		panel.add(paperSizeLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(paperSizeCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 5; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel orientationLabel = new JLabel("纸张方向:");
		orientationLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		orientationLabel.setForeground(new Color(64, 64, 64));
		panel.add(orientationLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(orientationCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 6; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel dpiLabel = new JLabel("输出DPI:");
		dpiLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		dpiLabel.setForeground(new Color(64, 64, 64));
		panel.add(dpiLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(dpiCombo, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.insets = new Insets(PANEL_SPACING, 0, PANEL_SPACING, 0);
		JSeparator separator2 = new JSeparator();
		separator2.setForeground(BORDER_COLOR);
		panel.add(separator2, gbc);
		
		// 色块选项
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		gbc.gridx = 0; gbc.gridy = 8; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showColorPaletteCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 9; gbc.gridwidth = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		JLabel printerTypeLabel = new JLabel("打印机类型:");
		printerTypeLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		printerTypeLabel.setForeground(new Color(64, 64, 64));
		panel.add(printerTypeLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(printerTypeCombo, gbc);
		
		return panel;
	}
	
	/**
	 * 创建图片设置面板
	 * 包含图片适应模式和偏移调节
	 * 
	 * @return 图片设置面板
	 */
	private JPanel createImagePanel() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(Color.WHITE);
		panel.setBorder(createStyledBorder("图片设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		
		// 适应模式
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.anchor = GridBagConstraints.WEST;
		JLabel fitModeLabel = new JLabel("适应模式:");
		fitModeLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		fitModeLabel.setForeground(new Color(55, 65, 81));
		panel.add(fitModeLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(imageFitModeCombo, gbc);
		
		// 上下偏移
		gbc.gridx = 0;
		gbc.gridy = 1;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		JLabel offsetLabel = new JLabel("上下偏移(%):");
		offsetLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		offsetLabel.setForeground(new Color(55, 65, 81));
		panel.add(offsetLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(imageOffsetSpinner, gbc);
		
		// 背景颜色按钮
		gbc.gridx = 0;
		gbc.gridy = 2;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		gbc.gridwidth = 2;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(bgColorButton, gbc);
		
		return panel;
	}
	
	/**
	 * 创建辅助线设置面板
	 * 包含切割线、出血线和排版设置
	 * 
	 * @return 辅助线设置面板
	 */
	private JPanel createAuxiliaryPanel() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(Color.WHITE);
		panel.setBorder(createStyledBorder("辅助线设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		
		// 排版设置部分
		gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.WEST;
		JLabel spacingLabel = new JLabel("照片间距(mm):");
		spacingLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		spacingLabel.setForeground(new Color(55, 65, 81));
		panel.add(spacingLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(spacingSpinner, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		JSeparator sep1 = new JSeparator();
		sep1.setForeground(BORDER_COLOR);
		panel.add(sep1, gbc);
		
		// 切割线设置
		gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showCutLinesCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1; gbc.anchor = GridBagConstraints.WEST; gbc.weightx = 0;
		JLabel lineWidthLabel = new JLabel("切割线宽度:");
		lineWidthLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		lineWidthLabel.setForeground(new Color(55, 65, 81));
		panel.add(lineWidthLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(lineWidthSpinner, gbc);
		
		gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(colorButton, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		JSeparator sep2 = new JSeparator();
		sep2.setForeground(BORDER_COLOR);
		panel.add(sep2, gbc);
		
		// 出血线设置
		gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showBleedLinesCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 1; gbc.anchor = GridBagConstraints.WEST; gbc.weightx = 0;
		JLabel bleedLengthLabel = new JLabel("出血线长度(mm):");
		bleedLengthLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		bleedLengthLabel.setForeground(new Color(55, 65, 81));
		panel.add(bleedLengthLabel, gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(bleedLineSpinner, gbc);
		
		gbc.gridx = 0; gbc.gridy = 8; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0;
		panel.add(bleedColorButton, gbc);
		
		return panel;
	}
	
	/**
	 * 创建打印设置面板
	 * 包含各边安全边距设置
	 * 
	 * @return 打印设置面板
	 */
	private JPanel createPrintPanel() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(Color.WHITE);
		panel.setBorder(createStyledBorder("安全边距设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING, COMPONENT_SPACING);
		
		// 上边距
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.anchor = GridBagConstraints.WEST;
		JLabel topMarginLabel = new JLabel("上边距(mm):");
		topMarginLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		topMarginLabel.setForeground(new Color(55, 65, 81));
		panel.add(topMarginLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginTopSpinner, gbc);
		
		// 下边距
		gbc.gridx = 0;
		gbc.gridy = 1;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		JLabel bottomMarginLabel = new JLabel("下边距(mm):");
		bottomMarginLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		bottomMarginLabel.setForeground(new Color(55, 65, 81));
		panel.add(bottomMarginLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginBottomSpinner, gbc);
		
		// 左边距
		gbc.gridx = 0;
		gbc.gridy = 2;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		JLabel leftMarginLabel = new JLabel("左边距(mm):");
		leftMarginLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		leftMarginLabel.setForeground(new Color(55, 65, 81));
		panel.add(leftMarginLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginLeftSpinner, gbc);
		
		// 右边距
		gbc.gridx = 0;
		gbc.gridy = 3;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		JLabel rightMarginLabel = new JLabel("右边距(mm):");
		rightMarginLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		rightMarginLabel.setForeground(new Color(55, 65, 81));
		panel.add(rightMarginLabel, gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginRightSpinner, gbc);
		
		return panel;
	}
	
	private void setupEventListeners() {
		// 辅助线选项 - 使用配置管理器同步状态
		showCutLinesCheck.addActionListener(e -> {
			UIConfigurationManager configManager = new UIConfigurationManager();
			showCutLines = configManager.isShowCutLines();
			updateLayoutAsync();
		});
		
		showBleedLinesCheck.addActionListener(e -> {
			UIConfigurationManager configManager = new UIConfigurationManager();
			showBleedLines = configManager.isShowBleedLines();
			updateLayoutAsync();
		});
		
		imageFitModeCombo.addActionListener(e -> updateLayoutAsync());
		imageOffsetSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginTopSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginBottomSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginLeftSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginRightSpinner.addChangeListener(e -> updateLayoutAsync());
		
		showColorPaletteCheck.addActionListener(e -> {
			UIConfigurationManager configManager = new UIConfigurationManager();
			showColorPalette = configManager.isShowColorPalette();
			updateLayoutAsync();
		});
		
		printerTypeCombo.addActionListener(e -> updateLayoutAsync());
		
		photoSizeCombo.addActionListener(e -> {
			PhotoSize selected = (PhotoSize) photoSizeCombo.getSelectedItem();
			if (selected != null) {
				if (CUSTOM_SIZE_NAME.equals(selected.name)) {
					customWidthField.setEnabled(true);
					customHeightField.setEnabled(true);
				} else {
					customWidthField.setText(String.valueOf(selected.width));
					customHeightField.setText(String.valueOf(selected.height));
					customWidthField.setEnabled(false);
					customHeightField.setEnabled(false);
				}
				updateLayoutAsync();
			}
		});
		
		paperSizeCombo.addActionListener(e -> updateLayoutAsync());
		orientationCombo.addActionListener(e -> updateLayoutAsync());
		spacingSpinner.addChangeListener(e -> updateLayoutAsync());
		lineWidthSpinner.addChangeListener(e -> updateLayoutAsync());
		bleedLineSpinner.addChangeListener(e -> updateLayoutAsync());
		dpiCombo.addActionListener(e -> updateLayoutAsync());
		
		customWidthField.addActionListener(e -> updateLayoutAsync());
		customHeightField.addActionListener(e -> updateLayoutAsync());
		
		colorButton.addActionListener(e -> {
			Color newColor = JColorChooser.showDialog(this, "选择切割线颜色", lineColor);
			if (newColor != null) {
				lineColor = newColor;
				colorButton.setBackground(lineColor);
				updateLayoutAsync();
			}
		});
		
		bleedColorButton.addActionListener(e -> {
			Color newColor = JColorChooser.showDialog(this, "选择出血线颜色", bleedLineColor);
			if (newColor != null) {
				bleedLineColor = newColor;
				bleedColorButton.setBackground(bleedLineColor);
				updateLayoutAsync();
			}
		});
		
		bgColorButton.addActionListener(e -> {
			Color newColor = JColorChooser.showDialog(this, "选择背景颜色", bgColor);
			if (newColor != null) {
				bgColor = newColor;
				bgColorButton.setBackground(bgColor);
				updateLayoutAsync();
			}
		});
		
		importButton.addActionListener(e -> importPhoto());
		exportButton.addActionListener(e -> exportImage());
		printButton.addActionListener(e -> printImage());
		
		photoSizeCombo.setSelectedIndex(1);
		paperSizeCombo.setSelectedIndex(0);
	}
	
	private void updateButtonStates() {
		boolean hasImage = sourceImage != null;
		boolean hasLayout = layoutImage != null;
		
		exportButton.setEnabled(hasLayout);
		printButton.setEnabled(hasLayout);
	}
	
	private void updateStatus(String message) {
		SwingUtilities.invokeLater(() -> statusLabel.setText(message));
	}
	
	private void importPhoto() {
		showModernFileChooser();
	}
	
	/**
	 * 显示现代化的文件选择对话框，支持粘贴文件路径
	 */
	private void showModernFileChooser() {
		JDialog dialog = createFileChooserDialog();
		JPanel mainPanel = createFileChooserMainPanel();
		
		JTextField pathField = createPathField();
		JPanel pathPanel = createPathInputPanel(pathField, dialog);
		JPanel quickPanel = createQuickActionPanel(pathField);
		JScrollPane infoScroll = createInfoDisplayPanel();
		JPanel buttonPanel = createFileChooserButtonPanel(dialog, pathField);
		
		assembleFileChooserLayout(mainPanel, pathPanel, quickPanel, infoScroll, buttonPanel);
		
		dialog.add(mainPanel);
		pathField.addActionListener(e -> ((JButton) buttonPanel.getComponent(1)).doClick());
		dialog.setVisible(true);
	}
	
	private JDialog createFileChooserDialog() {
		JDialog dialog = new JDialog(this, "选择图片", true);
		dialog.setSize(600, 400);
		dialog.setLocationRelativeTo(this);
		return dialog;
	}
	
	private JPanel createFileChooserMainPanel() {
		JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
		mainPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
		return mainPanel;
	}
	
	private JTextField createPathField() {
		JTextField pathField = new JTextField();
		pathField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		pathField.setToolTipText("可以直接粘贴文件路径，或点击浏览按钮选择文件");
		return pathField;
	}
	
	private JPanel createPathInputPanel(JTextField pathField, JDialog dialog) {
		JPanel pathPanel = new JPanel(new BorderLayout(5, 5));
		pathPanel.setBorder(createStyledBorder("文件路径"));
		
		JButton browseButton = createBrowseButton(pathField, dialog);
		
		pathPanel.add(pathField, BorderLayout.CENTER);
		pathPanel.add(browseButton, BorderLayout.EAST);
		
		return pathPanel;
	}
	
	private JButton createBrowseButton(JTextField pathField, JDialog dialog) {
		JButton browseButton = new JButton("浏览...");
		styleActionButton(browseButton, ACCENT_COLOR);
		browseButton.setPreferredSize(new Dimension(80, 30));
		
		browseButton.addActionListener(e -> handleBrowseButtonClick(pathField, dialog));
		
		return browseButton;
	}
	
	private void handleBrowseButtonClick(JTextField pathField, JDialog dialog) {
		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		} catch (Exception ex) {
			handleSilentError("外观设置失败", ex);
		}
		
		JFileChooser fileChooser = new JFileChooser();
		setupImageFileFilters(fileChooser);
		fileChooser.setDialogTitle("选择图片");
		fileChooser.setAcceptAllFileFilterUsed(false);
		
		if (fileChooser.showOpenDialog(dialog) == JFileChooser.APPROVE_OPTION) {
			pathField.setText(fileChooser.getSelectedFile().getAbsolutePath());
		}
	}
	
	private JPanel createQuickActionPanel(JTextField pathField) {
		JPanel quickPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
		quickPanel.setBorder(createStyledBorder("快捷操作"));
		
		JButton pasteButton = createPasteButton(pathField);
		JButton clearButton = createClearButton(pathField);
		
		quickPanel.add(pasteButton);
		quickPanel.add(clearButton);
		
		return quickPanel;
	}
	
	private JButton createPasteButton(JTextField pathField) {
		JButton pasteButton = new JButton("粘贴路径");
		styleActionButton(pasteButton, SUCCESS_COLOR);
		
		pasteButton.addActionListener(e -> handlePasteButtonClick(pathField));
		
		return pasteButton;
	}
	
	private void handlePasteButtonClick(JTextField pathField) {
		try {
			Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
			String clipboardText = (String) clipboard.getData(DataFlavor.stringFlavor);
			if (clipboardText != null && !clipboardText.trim().isEmpty()) {
				pathField.setText(clipboardText.trim());
			}
		} catch (Exception ex) {
			handleError("无法从剪贴板获取内容", ex);
		}
	}
	
	private JButton createClearButton(JTextField pathField) {
		JButton clearButton = new JButton("清空");
		styleActionButton(clearButton, WARNING_COLOR);
		
		clearButton.addActionListener(e -> pathField.setText(""));
		
		return clearButton;
	}
	
	private JScrollPane createInfoDisplayPanel() {
		JTextArea infoArea = new JTextArea(8, 50);
		infoArea.setEditable(false);
		infoArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
		infoArea.setBackground(PANEL_BACKGROUND);
		infoArea.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		infoArea.setText("支持的文件格式：JPG, JPEG, PNG, BMP, GIF\n\n" +
				"使用方法：\n" +
				"1. 直接在上方输入框中粘贴文件路径\n" +
				"2. 点击\"粘贴路径\"按钮从剪贴板获取路径\n" +
				"3. 点击\"浏览\"按钮选择文件\n\n" +
				"提示：支持拖拽文件到预览区域");
		
		JScrollPane infoScroll = new JScrollPane(infoArea);
		infoScroll.setBorder(createStyledBorder("使用说明"));
		
		return infoScroll;
	}
	
	private JPanel createFileChooserButtonPanel(JDialog dialog, JTextField pathField) {
		JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		
		JButton cancelButton = new JButton("取消");
		JButton okButton = new JButton("确定");
		
		styleActionButton(okButton, SUCCESS_COLOR);
		styleActionButton(cancelButton, new Color(108, 117, 125));
		
		cancelButton.addActionListener(e -> dialog.dispose());
		okButton.addActionListener(e -> handleOkButtonClick(dialog, pathField));
		
		buttonPanel.add(cancelButton);
		buttonPanel.add(okButton);
		
		return buttonPanel;
	}
	
	private void handleOkButtonClick(JDialog dialog, JTextField pathField) {
		String filePath = pathField.getText().trim();
		if (filePath.isEmpty()) {
			JOptionPane.showMessageDialog(dialog, "请选择或输入文件路径", "提示", JOptionPane.WARNING_MESSAGE);
			return;
		}
		
		File file = new File(filePath);
		if (!file.exists()) {
			JOptionPane.showMessageDialog(dialog, "文件不存在：" + filePath, "错误", JOptionPane.ERROR_MESSAGE);
			return;
		}
		
		if (!file.isFile()) {
			JOptionPane.showMessageDialog(dialog, "指定的路径不是文件：" + filePath, "错误", JOptionPane.ERROR_MESSAGE);
			return;
		}
		
		if (!isValidImageFile(file)) {
			JOptionPane.showMessageDialog(dialog, "不支持的文件格式，请选择图片文件", "错误", JOptionPane.ERROR_MESSAGE);
			return;
		}
		
		dialog.dispose();
		loadImageFromFile(file);
	}
	
	private boolean isValidImageFile(File file) {
		String fileName = file.getName().toLowerCase();
		return fileName.endsWith(".jpg") || fileName.endsWith(".jpeg") || 
			   fileName.endsWith(".png") || fileName.endsWith(".bmp") || 
			   fileName.endsWith(".gif");
	}
	
	private void assembleFileChooserLayout(JPanel mainPanel, JPanel pathPanel, JPanel quickPanel, 
										  JScrollPane infoScroll, JPanel buttonPanel) {
		mainPanel.add(pathPanel, BorderLayout.NORTH);
		
		JPanel centerPanel = new JPanel(new BorderLayout(5, 5));
		centerPanel.add(quickPanel, BorderLayout.NORTH);
		centerPanel.add(infoScroll, BorderLayout.CENTER);
		
		mainPanel.add(centerPanel, BorderLayout.CENTER);
		mainPanel.add(buttonPanel, BorderLayout.SOUTH);
	}
	
	/**
	 * 从文件加载图片
	 */
	private void loadImageFromFile(File file) {
		new SwingWorker<BufferedImage, Void>() {
			@Override
			protected BufferedImage doInBackground() throws Exception {
				updateStatus("正在加载图片...");
				progressBar.setVisible(true);
				progressBar.setIndeterminate(true);
				
				BufferedImage image = ImageIO.read(file);
				if (image == null) {
					throw new IOException("无法读取图片文件: " + file.getName());
				}
				return image;
			}
			
			@Override
			protected void done() {
				try {
					sourceImage = get();
					updateLayoutAsync();
					updateStatus("照片导入成功: " + sourceImage.getWidth() + "×" + sourceImage.getHeight() + " 像素");
					updateButtonStates();
				} catch (Exception e) {
					handleError("导入照片失败", e);
					updateStatus("照片导入失败");
				} finally {
					progressBar.setVisible(false);
				}
			}
		}.execute();
	}
	
	/**
	 * 创建优化的显示图像，固定使用300DPI
	 * 
	 * @param source 源图像
	 * @param maxDisplayWidth 最大显示宽度
	 * @param maxDisplayHeight 最大显示高度
	 * @return 优化后的显示图像
	 */
	private BufferedImage createOptimizedDisplayImage(BufferedImage source, int maxDisplayWidth, int maxDisplayHeight) {
		if (source == null) {
			return null;
		}
		
		double scaleX = (double) maxDisplayWidth / source.getWidth();
		double scaleY = (double) maxDisplayHeight / source.getHeight();
		double scale = Math.min(scaleX, scaleY);
		scale = Math.min(scale, 1.0);
		
		int newWidth = (int) Math.round(source.getWidth() * scale);
		int newHeight = (int) Math.round(source.getHeight() * scale);
		
		newWidth = Math.max(1, newWidth);
		newHeight = Math.max(1, newHeight);
		
		BufferedImage scaledImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = scaledImage.createGraphics();
		
		configureGraphicsQuality(graphics);
		
		graphics.drawImage(source, 0, 0, newWidth, newHeight, null);
		graphics.dispose();
		
		return scaledImage;
	}
	
	private void updateLayoutAsync() {
		if (sourceImage == null) {
			updateStatus("请先导入照片");
			return;
		}
		
		if (layoutWorker != null && !layoutWorker.isDone()) {
			layoutWorker.cancel(true);
		}
		
		layoutWorker = new SwingWorker<BufferedImage[], Void>() {
			@Override
			protected BufferedImage[] doInBackground() throws Exception {
				updateStatus("正在计算排版...");
				BufferedImage layout = generateLayout();
				
				BufferedImage display = createOptimizedDisplayImage(layout, 
					previewPanel.getWidth() - 40, previewPanel.getHeight() - 40);
				
				return new BufferedImage[]{layout, display};
			}
			
			@Override
			protected void done() {
				try {
					if (isCancelled()) {
						return;
					}
					
					BufferedImage[] results = get();
					layoutImage = results[0];
					displayImage = results[1];
					previewPanel.repaint();
					
					// 在 updateLayoutAsync() 方法的 done() 部分修改状态显示：
					if (currentLayout != null) {
						updateStatus(String.format("排版完成: %d行×%d列，共%d张照片 (输出:%dDPI %dx%d像素)",
								currentLayout.rows, currentLayout.cols,
								currentLayout.rows * currentLayout.cols,
								(Integer) dpiCombo.getSelectedItem(),
								layoutImage.getWidth(), layoutImage.getHeight()));
					}
					updateButtonStates();
				} catch (Exception e) {
					if (!isCancelled()) {
						handleError("排版失败", e);
						updateStatus("排版失败");
					}
				}
			}
		};
		
		layoutWorker.execute();
	}
	
	private void updateLayout() {
		if (sourceImage == null) {
			return;
		}
		
		try {
			BufferedImage newLayoutImage = generateLayout();
			layoutImage = newLayoutImage;
			
			// 创建显示用的缩放图像
			int maxDisplayWidth = previewPanel.getWidth() - 20;
			int maxDisplayHeight = previewPanel.getHeight() - 20;
			if (maxDisplayWidth > 0 && maxDisplayHeight > 0) {
				displayImage = createOptimizedDisplayImage(layoutImage, maxDisplayWidth, maxDisplayHeight);
			} else {
				displayImage = layoutImage;
			}
			
			previewPanel.repaint();
			updateButtonStates();
			updateStatus("布局已更新");
		} catch (Exception e) {
			handleError("更新布局失败", e);
		}
	}
	
	private int mmToPixels(int mm, int dpi) {
		return (int) Math.round(mm * dpi / 25.4);
	}
	
	private int parsePositiveInt(String text) throws NumberFormatException {
		int value = Integer.parseInt(text);
		if (value <= 0) {
			throw new NumberFormatException("值必须为正数");
		}
		return value;
	}

	/**
	 * 验证布局配置
	 */
	private void validateLayoutConfiguration(LayoutConfiguration config) throws IllegalArgumentException {
		if (config.paperSize == null || config.photoWidth <= 0 || config.photoHeight <= 0) {
			throw new IllegalArgumentException("请检查输入参数");
		}
	}

	/**
	 * 计算布局尺寸
	 */
	private LayoutDimensions calculateLayoutDimensions(LayoutConfiguration config) {
		validateLayoutConfiguration(config);
		
		int paperWidthPx = mmToPixels(config.paperWidth, config.selectedDpi);
		int paperHeightPx = mmToPixels(config.paperHeight, config.selectedDpi);
		int photoWidthPx = mmToPixels(config.photoWidth, config.selectedDpi);
		int photoHeightPx = mmToPixels(config.photoHeight, config.selectedDpi);
		int spacingPx = mmToPixels(config.spacing, config.selectedDpi);
		int bleedLengthPx = mmToPixels(config.bleedLength, config.selectedDpi);
		int safeMarginTopPx = mmToPixels(config.safeMarginTop, config.selectedDpi);
		int safeMarginBottomPx = mmToPixels(config.safeMarginBottom, config.selectedDpi);
		int safeMarginLeftPx = mmToPixels(config.safeMarginLeft, config.selectedDpi);
		int safeMarginRightPx = mmToPixels(config.safeMarginRight, config.selectedDpi);
		
		return new LayoutDimensions(paperWidthPx, paperHeightPx, photoWidthPx, photoHeightPx,
									spacingPx, bleedLengthPx, safeMarginTopPx, safeMarginBottomPx,
									safeMarginLeftPx, safeMarginRightPx);
	}

	/**
	 * 计算有效打印区域
	 */
	private EffectivePrintArea calculateEffectivePrintArea(LayoutDimensions dimensions, LayoutConfiguration config) {
		int effectiveWidth = dimensions.paperWidthPx - dimensions.safeMarginLeftPx - dimensions.safeMarginRightPx;
		int effectiveHeight = dimensions.paperHeightPx - dimensions.safeMarginTopPx - dimensions.safeMarginBottomPx;

		if (showColorPalette) {
			ColorPaletteInfo paletteInfo = calculateColorPaletteSpace(config.paperWidth, config.paperHeight, 
				config.isLandscape, config.layoutDpi);
			
			if (paletteInfo != null) {
				int colorPaletteMarginPx = mmToPixels(5, config.layoutDpi);
				
				if (config.isLandscape) {
					effectiveHeight -= (paletteInfo.height + colorPaletteMarginPx);
				} else {
					effectiveWidth -= (paletteInfo.width + colorPaletteMarginPx);
				}
			}
		}
		
		return new EffectivePrintArea(effectiveWidth, effectiveHeight);
	}

	/**
	 * 计算渲染尺寸
	 */
	private RenderDimensions calculateRenderDimensions(LayoutConfiguration config) {
		int renderPaperWidthPx = mmToPixels(config.paperWidth, config.renderDpi);
		int renderPaperHeightPx = mmToPixels(config.paperHeight, config.renderDpi);
		int renderLineWidth = Math.max(1, (int)(config.lineWidth * config.renderDpi / (double)config.layoutDpi));
		int renderBleedLengthPx = mmToPixels(config.bleedLength, config.renderDpi);
		
		return new RenderDimensions(renderPaperWidthPx, renderPaperHeightPx, renderLineWidth, renderBleedLengthPx);
	}

	private SwingWorker<BufferedImage[], Void> layoutWorker;
	
	/**
	 * 生成布局图像的主方法
	 * 
	 * @return 生成的布局图像
	 * @throws Exception 当输入参数无效时抛出异常
	 */
	private BufferedImage generateLayout() throws Exception {
		LayoutConfiguration config = extractLayoutConfiguration();
		validateLayoutConfiguration(config);
		
		LayoutDimensions dimensions = calculateLayoutDimensions(config);
		EffectivePrintArea printArea = calculateEffectivePrintArea(dimensions, config);
		
		currentLayout = calculateLayout(printArea.width, printArea.height,
				dimensions.photoWidthPx, dimensions.photoHeightPx, dimensions.spacingPx, 
				dimensions.safeMarginTopPx, dimensions.safeMarginLeftPx);
		
		RenderDimensions renderDims = calculateRenderDimensions(config);
		
		return generateLayoutImage(currentLayout, renderDims.lineWidth, renderDims.bleedLengthPx, 
			renderDims.paperWidthPx, renderDims.paperHeightPx, config.paperWidth, config.paperHeight, 
			config.isLandscape, config.renderDpi, config.layoutDpi);
	}
	
	/**
	 * 布局配置类
	 */
	private static class LayoutConfiguration {
		final int photoWidth, photoHeight, spacing, lineWidth, bleedLength;
		final int safeMarginTop, safeMarginBottom, safeMarginLeft, safeMarginRight;
		final PaperSize paperSize;
		final boolean isLandscape;
		final int paperWidth, paperHeight;
		final int selectedDpi, layoutDpi, renderDpi;
		
		LayoutConfiguration(int photoWidth, int photoHeight, int spacing, int lineWidth, int bleedLength,
						   int safeMarginTop, int safeMarginBottom, int safeMarginLeft, int safeMarginRight,
						   PaperSize paperSize, boolean isLandscape, int paperWidth, int paperHeight,
						   int selectedDpi, int layoutDpi, int renderDpi) {
			this.photoWidth = photoWidth;
			this.photoHeight = photoHeight;
			this.spacing = spacing;
			this.lineWidth = lineWidth;
			this.bleedLength = bleedLength;
			this.safeMarginTop = safeMarginTop;
			this.safeMarginBottom = safeMarginBottom;
			this.safeMarginLeft = safeMarginLeft;
			this.safeMarginRight = safeMarginRight;
			this.paperSize = paperSize;
			this.isLandscape = isLandscape;
			this.paperWidth = paperWidth;
			this.paperHeight = paperHeight;
			this.selectedDpi = selectedDpi;
			this.layoutDpi = layoutDpi;
			this.renderDpi = renderDpi;
		}
	}
	
	/**
	 * 布局尺寸类
	 */
	private static class LayoutDimensions {
		final int paperWidthPx, paperHeightPx;
		final int photoWidthPx, photoHeightPx;
		final int spacingPx, bleedLengthPx;
		final int safeMarginTopPx, safeMarginBottomPx, safeMarginLeftPx, safeMarginRightPx;
		
		LayoutDimensions(int paperWidthPx, int paperHeightPx, int photoWidthPx, int photoHeightPx,
						int spacingPx, int bleedLengthPx, int safeMarginTopPx, int safeMarginBottomPx,
						int safeMarginLeftPx, int safeMarginRightPx) {
			this.paperWidthPx = paperWidthPx;
			this.paperHeightPx = paperHeightPx;
			this.photoWidthPx = photoWidthPx;
			this.photoHeightPx = photoHeightPx;
			this.spacingPx = spacingPx;
			this.bleedLengthPx = bleedLengthPx;
			this.safeMarginTopPx = safeMarginTopPx;
			this.safeMarginBottomPx = safeMarginBottomPx;
			this.safeMarginLeftPx = safeMarginLeftPx;
			this.safeMarginRightPx = safeMarginRightPx;
		}
	}
	
	/**
	 * 有效打印区域类
	 */
	private static class EffectivePrintArea {
		final int width, height;
		
		EffectivePrintArea(int width, int height) {
			this.width = width;
			this.height = height;
		}
	}
	
	/**
	 * 渲染尺寸类
	 */
	private static class RenderDimensions {
		final int paperWidthPx, paperHeightPx;
		final int lineWidth, bleedLengthPx;
		
		RenderDimensions(int paperWidthPx, int paperHeightPx, int lineWidth, int bleedLengthPx) {
			this.paperWidthPx = paperWidthPx;
			this.paperHeightPx = paperHeightPx;
			this.lineWidth = lineWidth;
			this.bleedLengthPx = bleedLengthPx;
		}
	}
	
	/**
	 * 从UI组件提取布局配置
	 */
	private LayoutConfiguration extractLayoutConfiguration() throws Exception {
		UIConfigurationManager configManager = new UIConfigurationManager();
		return configManager.extractLayoutConfiguration();
	}
	
	/**
	 * UI配置管理器 - 封装UI组件访问，降低耦合度
	 */
	private class UIConfigurationManager {
		
		public LayoutConfiguration extractLayoutConfiguration() throws Exception {
			PhotoDimensions photoDimensions = extractPhotoDimensions();
			LayoutSettings layoutSettings = extractLayoutSettings();
			SafeMargins safeMargins = extractSafeMargins();
			PaperConfiguration paperConfig = extractPaperConfiguration();
			
			return new LayoutConfiguration(
				photoDimensions.width, photoDimensions.height,
				layoutSettings.spacing, layoutSettings.lineWidth, layoutSettings.bleedLength,
				safeMargins.top, safeMargins.bottom, safeMargins.left, safeMargins.right,
				paperConfig.paperSize, paperConfig.isLandscape, 
				paperConfig.paperWidth, paperConfig.paperHeight,
				paperConfig.selectedDpi, paperConfig.selectedDpi, paperConfig.selectedDpi
			);
		}
		
		public String getImageFitMode() {
			return (String) imageFitModeCombo.getSelectedItem();
		}
		
		public int getImageOffset() {
			return (Integer) imageOffsetSpinner.getValue();
		}
		
		public PrinterType getPrinterType() {
			return (PrinterType) printerTypeCombo.getSelectedItem();
		}
		
		public boolean isShowCutLines() {
			return showCutLinesCheck.isSelected();
		}
		
		public boolean isShowBleedLines() {
			return showBleedLinesCheck.isSelected();
		}
		
		public boolean isShowColorPalette() {
			return showColorPaletteCheck.isSelected();
		}
		
		public Color getLineColor() {
			return lineColor;
		}
		
		public Color getBleedLineColor() {
			return bleedLineColor;
		}
		
		public Color getBackgroundColor() {
			return bgColor;
		}
		
		public int getDpi() {
			return (Integer) dpiCombo.getSelectedItem();
		}
		
		public int getSafeMarginRight() {
			return (Integer) safeMarginRightSpinner.getValue();
		}
		
		public int getSafeMarginBottom() {
			return (Integer) safeMarginBottomSpinner.getValue();
		}
		
		public int getSafeMarginTop() {
			return (Integer) safeMarginTopSpinner.getValue();
		}
		
		public int getSafeMarginLeft() {
			return (Integer) safeMarginLeftSpinner.getValue();
		}
	}

	private PhotoDimensions extractPhotoDimensions() throws Exception {
		int width = parsePositiveInt(customWidthField.getText());
		int height = parsePositiveInt(customHeightField.getText());
		return new PhotoDimensions(width, height);
	}
	
	private LayoutSettings extractLayoutSettings() {
		int spacing = (Integer) spacingSpinner.getValue();
		int lineWidth = (Integer) lineWidthSpinner.getValue();
		int bleedLength = (Integer) bleedLineSpinner.getValue();
		return new LayoutSettings(spacing, lineWidth, bleedLength);
	}
	
	private SafeMargins extractSafeMargins() {
		int top = (Integer) safeMarginTopSpinner.getValue();
		int bottom = (Integer) safeMarginBottomSpinner.getValue();
		int left = (Integer) safeMarginLeftSpinner.getValue();
		int right = (Integer) safeMarginRightSpinner.getValue();
		return new SafeMargins(top, bottom, left, right);
	}
	
	private PaperConfiguration extractPaperConfiguration() {
		PaperSize paperSize = (PaperSize) paperSizeCombo.getSelectedItem();
		boolean isLandscape = "横向".equals(orientationCombo.getSelectedItem());
		int paperWidth = isLandscape ? paperSize.height : paperSize.width;
		int paperHeight = isLandscape ? paperSize.width : paperSize.height;
		int selectedDpi = (Integer) dpiCombo.getSelectedItem();
		
		return new PaperConfiguration(paperSize, isLandscape, paperWidth, paperHeight, selectedDpi);
	}
	
	/**
	 * 照片尺寸配置
	 */
	private static class PhotoDimensions {
		final int width, height;
		
		PhotoDimensions(int width, int height) {
			this.width = width;
			this.height = height;
		}
	}
	
	/**
	 * 布局设置配置
	 */
	private static class LayoutSettings {
		final int spacing, lineWidth, bleedLength;
		
		LayoutSettings(int spacing, int lineWidth, int bleedLength) {
			this.spacing = spacing;
			this.lineWidth = lineWidth;
			this.bleedLength = bleedLength;
		}
	}
	
	/**
	 * 安全边距配置
	 */
	private static class SafeMargins {
		final int top, bottom, left, right;
		
		SafeMargins(int top, int bottom, int left, int right) {
			this.top = top;
			this.bottom = bottom;
			this.left = left;
			this.right = right;
		}
	}
	
	/**
	 * 纸张配置
	 */
	private static class PaperConfiguration {
		final PaperSize paperSize;
		final boolean isLandscape;
		final int paperWidth, paperHeight;
		final int selectedDpi;
		
		PaperConfiguration(PaperSize paperSize, boolean isLandscape, int paperWidth, int paperHeight, int selectedDpi) {
			this.paperSize = paperSize;
			this.isLandscape = isLandscape;
			this.paperWidth = paperWidth;
			this.paperHeight = paperHeight;
			this.selectedDpi = selectedDpi;
		}
	}

	/**
	 * 计算照片在纸张上的布局
	 * 
	 * @param effectiveWidth 有效打印宽度
	 * @param effectiveHeight 有效打印高度
	 * @param photoWidth 照片宽度
	 * @param photoHeight 照片高度
	 * @param spacing 照片间距
	 * @param safeMarginTop 顶部安全边距
	 * @param safeMarginLeft 左侧安全边距
	 * @return 布局结果
	 */
	private LayoutResult calculateLayout(int effectiveWidth, int effectiveHeight,
	                                   int photoWidth, int photoHeight, int spacing, 
	                                   int safeMarginTop, int safeMarginLeft) {
		
		GridDimensions grid = calculateGridDimensions(effectiveWidth, effectiveHeight, 
													 photoWidth, photoHeight, spacing);
		
		LayoutSize totalSize = calculateTotalLayoutSize(grid, photoWidth, photoHeight, spacing);
		
		PhotoOffset offset = calculateCenteredOffset(effectiveWidth, effectiveHeight, 
													totalSize, safeMarginTop, safeMarginLeft);
		
		PaperDimensions paperDims = calculatePaperDimensions(effectiveWidth, effectiveHeight, 
															safeMarginTop, safeMarginLeft);
		
		return new LayoutResult(paperDims.width, paperDims.height, 
							   photoWidth, photoHeight, spacing, 
							   grid.cols, grid.rows, offset.x, offset.y);
	}
	
	/**
	 * 计算网格尺寸（行列数）
	 */
	private GridDimensions calculateGridDimensions(int effectiveWidth, int effectiveHeight,
												  int photoWidth, int photoHeight, int spacing) {
		int cols = Math.max(1, (effectiveWidth + spacing) / (photoWidth + spacing));
		int rows = Math.max(1, (effectiveHeight + spacing) / (photoHeight + spacing));
		return new GridDimensions(cols, rows);
	}
	
	/**
	 * 计算布局总尺寸
	 */
	private LayoutSize calculateTotalLayoutSize(GridDimensions grid, int photoWidth, 
											   int photoHeight, int spacing) {
		int totalWidth = grid.cols * photoWidth + Math.max(0, (grid.cols - 1) * spacing);
		int totalHeight = grid.rows * photoHeight + Math.max(0, (grid.rows - 1) * spacing);
		return new LayoutSize(totalWidth, totalHeight);
	}
	
	/**
	 * 计算居中偏移量
	 */
	private PhotoOffset calculateCenteredOffset(int effectiveWidth, int effectiveHeight,
											   LayoutSize totalSize, int safeMarginTop, int safeMarginLeft) {
		int offsetX = safeMarginLeft + Math.max(0, (effectiveWidth - totalSize.width) / 2);
		int offsetY = safeMarginTop + Math.max(0, (effectiveHeight - totalSize.height) / 2);
		return new PhotoOffset(offsetX, offsetY);
	}
	
	/**
	 * 计算纸张总尺寸
	 */
	private PaperDimensions calculatePaperDimensions(int effectiveWidth, int effectiveHeight,
													int safeMarginTop, int safeMarginLeft) {
		UIConfigurationManager configManager = new UIConfigurationManager();
		int selectedDpi = configManager.getDpi();
		int safeMarginRight = mmToPixels(configManager.getSafeMarginRight(), selectedDpi);
		int safeMarginBottom = mmToPixels(configManager.getSafeMarginBottom(), selectedDpi);
		
		int paperWidth = effectiveWidth + safeMarginLeft + safeMarginRight;
		int paperHeight = effectiveHeight + safeMarginTop + safeMarginBottom;
		
		return new PaperDimensions(paperWidth, paperHeight);
	}
	
	/**
	 * 网格尺寸类
	 */
	private static class GridDimensions {
		final int cols, rows;
		
		GridDimensions(int cols, int rows) {
			this.cols = cols;
			this.rows = rows;
		}
	}
	
	/**
	 * 布局尺寸类
	 */
	private static class LayoutSize {
		final int width, height;
		
		LayoutSize(int width, int height) {
			this.width = width;
			this.height = height;
		}
	}
	
	/**
	 * 照片偏移量类
	 */
	private static class PhotoOffset {
		final int x, y;
		
		PhotoOffset(int x, int y) {
			this.x = x;
			this.y = y;
		}
	}
	
	/**
	 * 纸张尺寸类
	 */
	private static class PaperDimensions {
		final int width, height;
		
		PaperDimensions(int width, int height) {
			this.width = width;
			this.height = height;
		}
	}
	
	/**
	 * 智能图片适应方法，支持多种适应模式
	 * 
	 * @param source 源图像
	 * @param targetWidth 目标宽度
	 * @param targetHeight 目标高度
	 * @return 适应后的图像
	 */
	private BufferedImage fitImageToSize(BufferedImage source, int targetWidth, int targetHeight) {
		UIConfigurationManager configManager = new UIConfigurationManager();
		String fitMode = configManager.getImageFitMode();
		int offsetPercent = configManager.getImageOffset();
		
		BufferedImage result = createTargetCanvas(targetWidth, targetHeight);
		Graphics2D graphics = result.createGraphics();
		
		configureImageRenderingQuality(graphics);
		fillCanvasBackground(graphics, targetWidth, targetHeight);
		drawImageWithFitMode(graphics, source, targetWidth, targetHeight, fitMode, offsetPercent);
		
		graphics.dispose();
		return result;
	}
	
	/**
	 * 创建目标画布
	 */
	private BufferedImage createTargetCanvas(int width, int height) {
		return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
	}
	
	/**
	 * 配置图像渲染质量
	 */
	private void configureImageRenderingQuality(Graphics2D graphics) {
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	}
	
	/**
	 * 填充画布背景
	 */
	private void fillCanvasBackground(Graphics2D graphics, int width, int height) {
		graphics.setColor(bgColor);
		graphics.fillRect(0, 0, width, height);
	}
	
	/**
	 * 根据适配模式绘制图像
	 */
	private void drawImageWithFitMode(Graphics2D graphics, BufferedImage source, int targetWidth, 
									 int targetHeight, String fitMode, int offsetPercent) {
		switch (fitMode) {
			case "拉伸适应":
				drawStretchedImage(graphics, source, targetWidth, targetHeight);
				break;
			case "等比裁剪":
				drawCroppedImage(graphics, source, targetWidth, targetHeight, offsetPercent);
				break;
			case "等比填充":
				drawFittedImage(graphics, source, targetWidth, targetHeight, offsetPercent);
				break;
			default:
				drawStretchedImage(graphics, source, targetWidth, targetHeight);
				break;
		}
	}
	
	/**
	 * 绘制拉伸适应的图像
	 */
	private void drawStretchedImage(Graphics2D graphics, BufferedImage source, int targetWidth, int targetHeight) {
		graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
	}
	
	/**
	 * 绘制等比裁剪的图像
	 */
	private void drawCroppedImage(Graphics2D graphics, BufferedImage source, int targetWidth, 
								 int targetHeight, int offsetPercent) {
		ImageScaleInfo scaleInfo = calculateCropScale(source, targetWidth, targetHeight);
		ImagePosition position = calculateCropPosition(targetWidth, targetHeight, scaleInfo, offsetPercent);
		graphics.drawImage(source, position.x, position.y, scaleInfo.scaledWidth, scaleInfo.scaledHeight, null);
	}
	
	/**
	 * 绘制等比填充的图像
	 */
	private void drawFittedImage(Graphics2D graphics, BufferedImage source, int targetWidth, 
								int targetHeight, int offsetPercent) {
		ImageScaleInfo scaleInfo = calculateFitScale(source, targetWidth, targetHeight);
		ImagePosition position = calculateFitPosition(targetWidth, targetHeight, scaleInfo, offsetPercent);
		graphics.drawImage(source, position.x, position.y, scaleInfo.scaledWidth, scaleInfo.scaledHeight, null);
	}
	
	/**
	 * 计算裁剪模式的缩放信息
	 */
	private ImageScaleInfo calculateCropScale(BufferedImage source, int targetWidth, int targetHeight) {
		double scaleX = (double) targetWidth / source.getWidth();
		double scaleY = (double) targetHeight / source.getHeight();
		double scale = Math.max(scaleX, scaleY);
		
		int scaledWidth = (int) (source.getWidth() * scale);
		int scaledHeight = (int) (source.getHeight() * scale);
		
		return new ImageScaleInfo(scale, scaledWidth, scaledHeight);
	}
	
	/**
	 * 计算填充模式的缩放信息
	 */
	private ImageScaleInfo calculateFitScale(BufferedImage source, int targetWidth, int targetHeight) {
		double scaleX = (double) targetWidth / source.getWidth();
		double scaleY = (double) targetHeight / source.getHeight();
		double scale = Math.min(scaleX, scaleY);
		
		int scaledWidth = (int) (source.getWidth() * scale);
		int scaledHeight = (int) (source.getHeight() * scale);
		
		return new ImageScaleInfo(scale, scaledWidth, scaledHeight);
	}
	
	/**
	 * 计算裁剪模式的图像位置
	 */
	private ImagePosition calculateCropPosition(int targetWidth, int targetHeight, 
											   ImageScaleInfo scaleInfo, int offsetPercent) {
		int x = (targetWidth - scaleInfo.scaledWidth) / 2;
		int y = (targetHeight - scaleInfo.scaledHeight) / 2;
		
		int offsetPixels = (int) (targetHeight * offsetPercent / 100.0);
		y += offsetPixels;
		
		return new ImagePosition(x, y);
	}
	
	/**
	 * 计算填充模式的图像位置
	 */
	private ImagePosition calculateFitPosition(int targetWidth, int targetHeight, 
											  ImageScaleInfo scaleInfo, int offsetPercent) {
		int x = (targetWidth - scaleInfo.scaledWidth) / 2;
		int y = (targetHeight - scaleInfo.scaledHeight) / 2;
		
		int offsetPixels = (int) ((targetHeight - scaleInfo.scaledHeight) * offsetPercent / 100.0);
		y += offsetPixels;
		
		return new ImagePosition(x, y);
	}
	
	/**
	 * 图像缩放信息
	 */
	private static class ImageScaleInfo {
		final double scale;
		final int scaledWidth;
		final int scaledHeight;
		
		ImageScaleInfo(double scale, int scaledWidth, int scaledHeight) {
			this.scale = scale;
			this.scaledWidth = scaledWidth;
			this.scaledHeight = scaledHeight;
		}
	}
	
	/**
	 * 图像位置信息
	 */
	private static class ImagePosition {
		final int x;
		final int y;
		
		ImagePosition(int x, int y) {
			this.x = x;
			this.y = y;
		}
	}
	
	/**
	 * 色块信息类
	 */
	private static class ColorPaletteInfo {
		int width, height;
		int x, y;
		
		ColorPaletteInfo(int width, int height, int x, int y) {
			this.width = width;
			this.height = height;
			this.x = x;
			this.y = y;
		}
	}
	
	/**
	 * 计算色块占用空间
	 * 
	 * @param paperWidthMm 纸张宽度（毫米）
	 * @param paperHeightMm 纸张高度（毫米）
	 * @param isLandscape 是否横向
	 * @param dpi DPI值
	 * @return 色块信息
	 */
	private ColorPaletteInfo calculateColorPaletteSpace(int paperWidthMm, int paperHeightMm, 
		boolean isLandscape, int dpi) {
		if (!showColorPalette) {
			return null;
		}
		
		// 根据纸张尺寸计算色块大小（毫米）
		int blockSizeMm = Math.max(MIN_COLOR_BLOCK_SIZE, 
			Math.min(MAX_COLOR_BLOCK_SIZE, Math.min(paperWidthMm, paperHeightMm) / 25));
		
		PrinterType printerType = (PrinterType) printerTypeCombo.getSelectedItem();
		if (printerType == null) {
			printerType = PrinterType.CMYK;
		}
		
		Color[] colors = PRINTER_COLORS[printerType.ordinal()];
		
		if (isLandscape) {
			// 横向：色块横向排列在底部
			int paletteWidthMm = colors.length * blockSizeMm;
			int paletteHeightMm = blockSizeMm;
			return new ColorPaletteInfo(
				mmToPixels(paletteWidthMm, dpi), 
				mmToPixels(paletteHeightMm, dpi), 
				0, 0);
		} else {
			// 纵向：色块竖向排列在右侧
			int paletteWidthMm = blockSizeMm;
			int paletteHeightMm = colors.length * blockSizeMm;
			return new ColorPaletteInfo(
				mmToPixels(paletteWidthMm, dpi), 
				mmToPixels(paletteHeightMm, dpi), 
				0, 0);
		}
	}
	
	/**
	 * 生成色块
	 * 
	 * @param paperWidthMm 纸张宽度（毫米）
	 * @param paperHeightMm 纸张高度（毫米）
	 * @param isLandscape 是否横向
	 * @param dpi DPI值
	 * @return 色块图像
	 */
	private BufferedImage generateColorPalette(int paperWidthMm, int paperHeightMm, 
		boolean isLandscape, int dpi) {
		// 根据纸张尺寸计算色块大小（毫米）
		int blockSizeMm = Math.max(MIN_COLOR_BLOCK_SIZE, 
			Math.min(MAX_COLOR_BLOCK_SIZE, Math.min(paperWidthMm, paperHeightMm) / 15));
		
		int blockSizePx = mmToPixels(blockSizeMm, dpi);
		
		PrinterType printerType = (PrinterType) printerTypeCombo.getSelectedItem();
		if (printerType == null) {
			printerType = PrinterType.CMYK;
		}
		
		Color[] colors = PRINTER_COLORS[printerType.ordinal()];
		
		BufferedImage palette;
		
		if (isLandscape) {
			// 横向：色块横向排列
			int paletteWidth = colors.length * blockSizePx;
			int paletteHeight = blockSizePx;
			palette = new BufferedImage(paletteWidth, paletteHeight, BufferedImage.TYPE_INT_RGB);
			
			Graphics2D graphics = palette.createGraphics();
			configureGraphicsQuality(graphics);
			
			// 绘制色块
			for (int i = 0; i < colors.length; i++) {
				int x = i * blockSizePx;
				
				graphics.setColor(colors[i]);
				graphics.fillRect(x, 0, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				
				// 只给白色色块添加边框
				if (colors[i].equals(Color.WHITE)) {
					graphics.setColor(Color.LIGHT_GRAY);
					graphics.drawRect(x, 0, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				}
			}
			graphics.dispose();
		} else {
			// 纵向：色块竖向排列
			int paletteWidth = blockSizePx;
			int paletteHeight = colors.length * blockSizePx;
			palette = new BufferedImage(paletteWidth, paletteHeight, BufferedImage.TYPE_INT_RGB);
			
			Graphics2D graphics = palette.createGraphics();
			configureGraphicsQuality(graphics);
			
			// 绘制色块
			for (int i = 0; i < colors.length; i++) {
				int y = i * blockSizePx;
				
				graphics.setColor(colors[i]);
				graphics.fillRect(0, y, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				
				// 只给白色色块添加边框
				if (colors[i].equals(Color.WHITE)) {
					graphics.setColor(Color.LIGHT_GRAY);
					graphics.drawRect(0, y, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				}
			}
			graphics.dispose();
		}
		
		return palette;
	}
	
	/**
	 * 生成布局图像
	 * 
	 * @param layout 布局结果
	 * @param lineWidth 线条宽度
	 * @param bleedLength 出血线长度
	 * @param paperWidth 纸张宽度（像素）
	 * @param paperHeight 纸张高度（像素）
	 * @param paperWidthMm 纸张宽度（毫米）
	 * @param paperHeightMm 纸张高度（毫米）
	 * @param isLandscape 是否横向
	 * @param renderDpi 渲染DPI
	 * @param layoutDpi 布局DPI
	 * @return 生成的布局图像
	 */
	private BufferedImage generateLayoutImage(LayoutResult layout, int lineWidth, int bleedLength, 
											int paperWidth, int paperHeight, int paperWidthMm, 
											int paperHeightMm, boolean isLandscape, int renderDpi, int layoutDpi) {
		BufferedImage result = createCanvasImage(paperWidth, paperHeight);
		Graphics2D graphics = result.createGraphics();
		
		try {
			configureGraphicsQuality(graphics);
			fillBackground(graphics, paperWidth, paperHeight);
			
			RenderParameters renderParams = calculateRenderParameters(layout, renderDpi, layoutDpi);
			
			drawPhotos(graphics, layout, renderParams);
			drawCutLines(graphics, layout, renderParams, lineWidth);
			drawBleedLines(graphics, layout, renderParams, lineWidth, bleedLength);
			drawColorPalette(graphics, paperWidth, paperHeight, layout, paperWidthMm, paperHeightMm, 
							isLandscape, renderDpi, renderParams.dpiScale);
			drawBorder(graphics, paperWidth, paperHeight, lineWidth);
			
		} finally {
			graphics.dispose();
		}
		
		return result;
	}
	
	/**
	 * 渲染参数类
	 */
	private static class RenderParameters {
		final double dpiScale;
		final int photoWidth;
		final int photoHeight;
		final int spacing;
		final int offsetX;
		final int offsetY;
		final BufferedImage fittedImage;
		
		RenderParameters(double dpiScale, int photoWidth, int photoHeight, int spacing, 
						int offsetX, int offsetY, BufferedImage fittedImage) {
			this.dpiScale = dpiScale;
			this.photoWidth = photoWidth;
			this.photoHeight = photoHeight;
			this.spacing = spacing;
			this.offsetX = offsetX;
			this.offsetY = offsetY;
			this.fittedImage = fittedImage;
		}
	}
	
	/**
	 * 创建画布图像
	 */
	private BufferedImage createCanvasImage(int width, int height) {
		return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
	}
	
	/**
	 * 配置图形质量设置
	 */
	private void configureGraphicsQuality(Graphics2D graphics) {
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
		graphics.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
		graphics.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_ENABLE);
		graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	}
	
	/**
	 * 填充背景色
	 */
	private void fillBackground(Graphics2D graphics, int width, int height) {
		graphics.setColor(bgColor);
		graphics.fillRect(0, 0, width, height);
	}
	
	/**
	 * 计算渲染参数
	 */
	private RenderParameters calculateRenderParameters(LayoutResult layout, int renderDpi, int layoutDpi) {
		double dpiScale = renderDpi / (double)layoutDpi;
		
		int renderPhotoWidth = (int)(layout.photoWidth * dpiScale);
		int renderPhotoHeight = (int)(layout.photoHeight * dpiScale);
		int renderSpacing = (int)(layout.spacing * dpiScale);
		int renderOffsetX = (int)(layout.offsetX * dpiScale);
		int renderOffsetY = (int)(layout.offsetY * dpiScale);
		
		BufferedImage fittedImage = fitImageToSize(sourceImage, renderPhotoWidth, renderPhotoHeight);
		
		return new RenderParameters(dpiScale, renderPhotoWidth, renderPhotoHeight, 
									renderSpacing, renderOffsetX, renderOffsetY, fittedImage);
	}
	
	/**
	 * 绘制照片
	 */
	private void drawPhotos(Graphics2D graphics, LayoutResult layout, RenderParameters params) {
		for (int row = 0; row < layout.rows; row++) {
			for (int col = 0; col < layout.cols; col++) {
				int x = params.offsetX + col * (params.photoWidth + params.spacing);
				int y = params.offsetY + row * (params.photoHeight + params.spacing);
				
				graphics.drawImage(params.fittedImage, x, y, null);
			}
		}
	}
	
	/**
	 * 绘制切割线
	 */
	private void drawCutLines(Graphics2D graphics, LayoutResult layout, RenderParameters params, int lineWidth) {
		if (!showCutLines) return;
		
		graphics.setColor(lineColor);
		graphics.setStroke(new BasicStroke(lineWidth, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
		
		for (int row = 0; row < layout.rows; row++) {
			for (int col = 0; col < layout.cols; col++) {
				int x = params.offsetX + col * (params.photoWidth + params.spacing);
				int y = params.offsetY + row * (params.photoHeight + params.spacing);
				
				graphics.drawRect(x, y, params.photoWidth, params.photoHeight);
			}
		}
	}
	
	/**
	 * 绘制出血线
	 */
	private void drawBleedLines(Graphics2D graphics, LayoutResult layout, RenderParameters params, 
								int lineWidth, int bleedLength) {
		if (!showBleedLines || bleedLength <= 0) return;
		
		graphics.setColor(bleedLineColor);
		graphics.setStroke(new BasicStroke(Math.max(1, lineWidth - 1),
				BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		
		for (int row = 0; row < layout.rows; row++) {
			for (int col = 0; col < layout.cols; col++) {
				int x = params.offsetX + col * (params.photoWidth + params.spacing);
				int y = params.offsetY + row * (params.photoHeight + params.spacing);
				
				drawBleedLines(graphics, x, y, params.photoWidth, params.photoHeight, bleedLength);
			}
		}
	}
	
	/**
	 * 绘制色块
	 */
	private void drawColorPalette(Graphics2D graphics, int paperWidth, int paperHeight, LayoutResult layout,
								 int paperWidthMm, int paperHeightMm, boolean isLandscape, 
								 int renderDpi, double dpiScale) {
		if (!showColorPalette) return;
		
		addColorPaletteToLayout(graphics, paperWidth, paperHeight, layout, 
							   paperWidthMm, paperHeightMm, isLandscape, renderDpi, dpiScale);
	}
	
	/**
	 * 绘制外边框
	 */
	private void drawBorder(Graphics2D graphics, int width, int height, int lineWidth) {
		graphics.setColor(lineColor);
		graphics.setStroke(new BasicStroke(lineWidth));
		graphics.drawRect(0, 0, width - 1, height - 1);
	}
	
	/**
	 * 将色块添加到布局中，不覆盖照片
	 * 
	 * @param graphics 图形上下文
	 * @param paperWidth 纸张宽度（像素）
	 * @param paperHeight 纸张高度（像素）
	 * @param layout 布局结果
	 * @param paperWidthMm 纸张宽度（毫米）
	 * @param paperHeightMm 纸张高度（毫米）
	 * @param isLandscape 是否横向
	 * @param dpi DPI值
	 */
	private void addColorPaletteToLayout(Graphics2D graphics, int paperWidth, int paperHeight, 
		LayoutResult layout, int paperWidthMm, int paperHeightMm, boolean isLandscape, 
		int renderDpi, double dpiScale) {
		
		// 生成色块（使用渲染DPI）
		BufferedImage palette = generateColorPalette(paperWidthMm, paperHeightMm, isLandscape, renderDpi);
		
		// 通过UIConfigurationManager获取安全边距像素值（使用渲染DPI）
		UIConfigurationManager configManager = new UIConfigurationManager();
		int safeMarginTop = mmToPixels(configManager.getSafeMarginTop(), renderDpi);
		int safeMarginBottom = mmToPixels(configManager.getSafeMarginBottom(), renderDpi);
		int safeMarginLeft = mmToPixels(configManager.getSafeMarginLeft(), renderDpi);
		int safeMarginRight = mmToPixels(configManager.getSafeMarginRight(), renderDpi);
		
		// 色块额外安全边距5mm（使用渲染DPI）
		int colorPaletteMargin = mmToPixels(5, renderDpi);
		
		int paletteX, paletteY;
		
		if (isLandscape) {
			// 横向：色块贴合底部安全边距，但要保留5mm距离照片区域
			paletteX = safeMarginLeft + (paperWidth - safeMarginLeft - safeMarginRight - palette.getWidth()) / 2;
			paletteY = paperHeight - safeMarginBottom - palette.getHeight();
		} else {
			// 纵向：色块贴合右侧安全边距，但要保留5mm距离照片区域
			paletteX = paperWidth - safeMarginRight - palette.getWidth();
			paletteY = safeMarginTop + (paperHeight - safeMarginTop - safeMarginBottom - palette.getHeight()) / 2;
		}
		
		// 确保色块在有效区域内
		if (paletteX > 0 && paletteY > 0 && 
			paletteX + palette.getWidth() <= paperWidth && 
			paletteY + palette.getHeight() <= paperHeight) {
			graphics.drawImage(palette, paletteX, paletteY, null);
		}
	}
	
	private void drawBleedLines(Graphics2D graphics, int x, int y, int width, int height, int bleedLength) {
		// 左上角
		graphics.drawLine(x - bleedLength, y, x, y);
		graphics.drawLine(x, y - bleedLength, x, y);
		
		// 右上角
		graphics.drawLine(x + width, y, x + width + bleedLength, y);
		graphics.drawLine(x + width, y - bleedLength, x + width, y);
		
		// 左下角
		graphics.drawLine(x - bleedLength, y + height, x, y + height);
		graphics.drawLine(x, y + height, x, y + height + bleedLength);
		
		// 右下角
		graphics.drawLine(x + width, y + height, x + width + bleedLength, y + height);
		graphics.drawLine(x + width, y + height, x + width, y + height + bleedLength);
	}
	
	private void exportImage() {
		if (!validateExportConditions()) {
			return;
		}
		
		JFileChooser fileChooser = createExportFileChooser();
		
		if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
			executeExportTask(fileChooser.getSelectedFile());
		}
	}
	
	private boolean validateExportConditions() {
		if (layoutImage == null) {
			JOptionPane.showMessageDialog(this, "请先导入照片并生成排版", "提示", JOptionPane.WARNING_MESSAGE);
			return false;
		}
		return true;
	}
	
	private JFileChooser createExportFileChooser() {
		JFileChooser fileChooser = new JFileChooser();
		setupImageFileFilters(fileChooser);
		fileChooser.setDialogTitle("导出排版图片");
		
		String defaultName = "照片排版_" + System.currentTimeMillis();
		fileChooser.setSelectedFile(new File(defaultName + PNG_EXTENSION));
		
		return fileChooser;
	}
	
	private void executeExportTask(File selectedFile) {
		new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				ExportInfo exportInfo = prepareExportInfo(selectedFile);
				startExportProgress();
				
				BufferedImage outputImage = prepareOutputImage(exportInfo.format);
				ImageIO.write(outputImage, exportInfo.format, exportInfo.file);
				
				return null;
			}
			
			@Override
			protected void done() {
				handleExportCompletion();
			}
		}.execute();
	}
	
	private ExportInfo prepareExportInfo(File selectedFile) {
		String fileName = selectedFile.getName().toLowerCase();
		String format = PNG_FORMAT;
		File file = selectedFile;
		
		if (fileName.endsWith(JPG_EXTENSION) || fileName.endsWith(JPEG_EXTENSION)) {
			format = JPG_FORMAT;
		} else if (!fileName.endsWith(PNG_EXTENSION)) {
			file = new File(selectedFile.getAbsolutePath() + PNG_EXTENSION);
		}
		
		return new ExportInfo(file, format);
	}
	
	private void startExportProgress() {
		updateStatus("正在导出图片...");
		progressBar.setVisible(true);
		progressBar.setIndeterminate(true);
	}
	
	private BufferedImage prepareOutputImage(String format) {
		if (JPG_FORMAT.equals(format)) {
			return convertToJpgFormat();
		}
		return layoutImage;
	}
	
	private BufferedImage convertToJpgFormat() {
		BufferedImage outputImage = new BufferedImage(layoutImage.getWidth(),
				layoutImage.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = outputImage.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, outputImage.getWidth(), outputImage.getHeight());
		graphics.drawImage(layoutImage, 0, 0, null);
		graphics.dispose();
		return outputImage;
	}
	
	private void handleExportCompletion() {
		try {
			updateStatus("图片导出成功");
			handleSuccess("图片导出成功！");
		} catch (Exception e) {
			updateStatus("图片导出失败");
			handleError("导出失败", e);
		} finally {
			progressBar.setVisible(false);
		}
	}
	
	private static class ExportInfo {
		final File file;
		final String format;
		
		ExportInfo(File file, String format) {
			this.file = file;
			this.format = format;
		}
	}
	
	/**
	 * 预览面板类，支持拖拽导入和高质量显示
	 */
	private class PreviewPanel extends JPanel implements DropTargetListener {
		
		public PreviewPanel() {
			setDropTarget(new DropTarget(this, DnDConstants.ACTION_COPY, this, true));
		}
		
		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			
			BufferedImage imageToDisplay = displayImage != null ? displayImage : layoutImage;
			
			if (imageToDisplay != null) {
				Graphics2D graphics = (Graphics2D) g.create();
				configureGraphicsQuality(graphics);
				
				int x = (getWidth() - imageToDisplay.getWidth()) / 2;
				int y = (getHeight() - imageToDisplay.getHeight()) / 2;
				
				x = Math.max(DEFAULT_MARGIN, x);
				y = Math.max(DEFAULT_MARGIN, y);
				
				// 绘制阴影效果
				graphics.setColor(new Color(0, 0, 0, 50));
				graphics.fillRect(x + 3, y + 3, imageToDisplay.getWidth(), imageToDisplay.getHeight());
				
				// 绘制主图片
				graphics.drawImage(imageToDisplay, x, y, null);
				
				// 绘制边框
				graphics.setColor(Color.GRAY);
				graphics.setStroke(new BasicStroke(1));
				graphics.drawRect(x - 1, y - 1, imageToDisplay.getWidth() + 1, imageToDisplay.getHeight() + 1);
				
				// 显示详细信息
				// 在预览面板的 paintComponent 方法中，修改信息显示：
				if (layoutImage != null) {
					graphics.setColor(Color.DARK_GRAY);
					graphics.setFont(new Font("微软雅黑", Font.PLAIN, 12));
					String colorPaletteInfo = showColorPalette ? " | 色块边距:+5mm" : "";
					String info = String.format("预览:300DPI | 输出:%dDPI %d×%d像素 | 安全边距:上%d下%d左%d右%dmm%s", 
						(Integer) dpiCombo.getSelectedItem(),
						layoutImage.getWidth(), layoutImage.getHeight(),
						(Integer) safeMarginTopSpinner.getValue(),
						(Integer) safeMarginBottomSpinner.getValue(),
						(Integer) safeMarginLeftSpinner.getValue(),
						(Integer) safeMarginRightSpinner.getValue(),
						colorPaletteInfo);
					graphics.drawString(info, x, y - 5);
				}
				
				graphics.dispose();
			} else {
				drawWelcomeMessage(g);
			}
		}
		
		private void drawWelcomeMessage(Graphics g) {
			g.setColor(Color.LIGHT_GRAY);
			Font font = new Font("微软雅黑", Font.PLAIN, 16);
			g.setFont(font);
			FontMetrics fm = g.getFontMetrics();
			
			String[] lines = {
					"照片排版工具",
					"",
					"功能特点",
					"• 预览固定300DPI，输出可调DPI",
					"• 切割线和出血线均可选择",
					"• 支持多种打印机色块检测",
					"• 色块不覆盖照片区域",
					"• 横向纸张色块贴合底部",
					"• 照片始终四边居中对齐",
					"",
					"点击「导入照片」开始使用",
					"",
					"支持格式：JPG、PNG、BMP、GIF",
					"支持打印机：CMYK/六色/八色/十二色"
			};
			
			int totalHeight = lines.length * fm.getHeight();
			int startY = (getHeight() - totalHeight) / 2;
			
			for (int i = 0; i < lines.length; i++) {
				String line = lines[i];
				if (line.equals("功能特点") || line.equals("点击「导入照片」开始使用")) {
					g.setColor(Color.BLUE);
					g.setFont(font.deriveFont(Font.BOLD));
				} else if (line.startsWith("•")) {
					g.setColor(Color.DARK_GRAY);
					g.setFont(font.deriveFont(Font.PLAIN));
				} else {
					g.setColor(Color.LIGHT_GRAY);
					g.setFont(font.deriveFont(Font.PLAIN));
				}
				
				fm = g.getFontMetrics();
				int x = (getWidth() - fm.stringWidth(line)) / 2;
				int y = startY + i * fm.getHeight();
				g.drawString(line, x, y);
			}
		}
		
		@Override
		public void dragEnter(DropTargetDragEvent dtde) {
			if (isDragAcceptable(dtde)) {
				dtde.acceptDrag(DnDConstants.ACTION_COPY);
				setBorder(BorderFactory.createDashedBorder(Color.BLUE, 2, 5, 5, true));
				repaint();
			} else {
				dtde.rejectDrag();
			}
		}
		
		@Override
		public void dragOver(DropTargetDragEvent dtde) {
			// 拖拽过程中无需特殊处理
		}
		
		@Override
		public void dropActionChanged(DropTargetDragEvent dtde) {
			// 拖拽动作改变时无需特殊处理
		}
		
		@Override
		public void dragExit(DropTargetEvent dte) {
			setBorder(BorderFactory.createTitledBorder("预览区域 (固定300DPI)"));
			repaint();
		}
		
		@Override
		public void drop(DropTargetDropEvent dtde) {
			try {
				if (isDropAcceptable(dtde)) {
					dtde.acceptDrop(DnDConstants.ACTION_COPY);
					
					Transferable transferable = dtde.getTransferable();
					java.util.List<File> files = (java.util.List<File>) transferable.getTransferData(DataFlavor.javaFileListFlavor);
					
					if (!files.isEmpty()) {
						File file = files.get(0);
						loadImageFromFile(file);
					}
					
					dtde.dropComplete(true);
				} else {
					dtde.rejectDrop();
				}
			} catch (Exception e) {
				handleError("拖拽导入失败", e);
				dtde.dropComplete(false);
			} finally {
				setBorder(BorderFactory.createTitledBorder("预览区域 (固定300DPI)"));
				repaint();
			}
		}
		
		private boolean isDragAcceptable(DropTargetDragEvent dtde) {
			return dtde.getTransferable().isDataFlavorSupported(DataFlavor.javaFileListFlavor);
		}
		
		private boolean isDropAcceptable(DropTargetDropEvent dtde) {
			return dtde.getTransferable().isDataFlavorSupported(DataFlavor.javaFileListFlavor);
		}
		
		private void loadImageFromFile(File file) {
			String fileName = file.getName().toLowerCase();
			if (!fileName.endsWith(JPG_EXTENSION) && !fileName.endsWith(JPEG_EXTENSION) &&
					!fileName.endsWith(PNG_EXTENSION) && !fileName.endsWith(".bmp") &&
					!fileName.endsWith(".gif")) {
				JOptionPane.showMessageDialog(PhotoLayoutApp.this,
						"不支持的文件格式，请选择图片文件（JPG、PNG、BMP、GIF）", "错误", JOptionPane.ERROR_MESSAGE);
				return;
			}
			
			new SwingWorker<BufferedImage, Void>() {
				@Override
				protected BufferedImage doInBackground() throws Exception {
					updateStatus("正在加载拖拽的图片...");
					progressBar.setVisible(true);
					progressBar.setIndeterminate(true);
					
					BufferedImage image = ImageIO.read(file);
					if (image == null) {
						throw new IOException("无法读取图片文件: " + file.getName());
					}
					return image;
				}
				
				@Override
				protected void done() {
					try {
						sourceImage = get();
						updateLayoutAsync();
						updateStatus("拖拽导入成功: " + sourceImage.getWidth() + "×" + sourceImage.getHeight() + " 像素");
						updateButtonStates();
					} catch (Exception e) {
						JOptionPane.showMessageDialog(PhotoLayoutApp.this,
								"拖拽导入失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
						updateStatus("拖拽导入失败");
					} finally {
						progressBar.setVisible(false);
					}
				}
			}.execute();
		}
	}
	
	/**
	 * 照片尺寸数据类
	 */
	private static class PhotoSize {
		String name;
		int width, height;
		
		PhotoSize(String name, int width, int height) {
			this.name = name;
			this.width = width;
			this.height = height;
		}
		
		@Override
		public String toString() {
			return name + (width > 0 ? String.format(" (%d×%d mm)", width, height) : "");
		}
	}
	
	/**
	 * 纸张尺寸数据类
	 */
	private static class PaperSize {
		String name;
		int width, height;
		
		PaperSize(String name, int width, int height) {
			this.name = name;
			this.width = width;
			this.height = height;
		}
		
		@Override
		public String toString() {
			return String.format("%s (%d×%d mm)", name, width, height);
		}
	}
	
	/**
	 * 布局结果数据类
	 */
	private static class LayoutResult {
		int paperWidth, paperHeight;
		int photoWidth, photoHeight;
		int spacing;
		int cols, rows;
		int offsetX, offsetY;
		
		LayoutResult(int paperWidth, int paperHeight, int photoWidth, int photoHeight,
		           int spacing, int cols, int rows, int offsetX, int offsetY) {
			this.paperWidth = paperWidth;
			this.paperHeight = paperHeight;
			this.photoWidth = photoWidth;
			this.photoHeight = photoHeight;
			this.spacing = spacing;
			this.cols = cols;
			this.rows = rows;
			this.offsetX = offsetX;
			this.offsetY = offsetY;
		}
	}
	
	/**
	 * 执行打印操作，支持安全边距和高质量输出
	 */
	private void printImage() {
		if (layoutImage == null) {
			JOptionPane.showMessageDialog(this, "请先生成排版后再打印", "提示", JOptionPane.WARNING_MESSAGE);
			return;
		}
		
		try {
			PrintService defaultPrintService = PrintServiceLookup.lookupDefaultPrintService();
			if (defaultPrintService == null) {
				JOptionPane.showMessageDialog(this, "未找到可用的打印机", "错误", JOptionPane.ERROR_MESSAGE);
				return;
			}
			
			Printable printable = new Printable() {
				@Override
				public int print(Graphics graphics, PageFormat pageFormat, int pageIndex) throws PrinterException {
					if (pageIndex > 0) {
						return NO_SUCH_PAGE;
					}
					
					Graphics2D printGraphics = (Graphics2D) graphics;
					
					// 设置高质量打印参数
					configureGraphicsQuality(printGraphics);
					
					// 计算打印区域，考虑安全边距
					double pageWidth = pageFormat.getImageableWidth();
					double pageHeight = pageFormat.getImageableHeight();
					
					// 通过UIConfigurationManager获取安全边距值
					UIConfigurationManager configManager = new UIConfigurationManager();
					int safeMarginTop = configManager.getSafeMarginTop();
					int safeMarginBottom = configManager.getSafeMarginBottom();
					int safeMarginLeft = configManager.getSafeMarginLeft();
					int safeMarginRight = configManager.getSafeMarginRight();
					
					double safeMarginTopPoints = safeMarginTop * 72.0 / 25.4;
					double safeMarginBottomPoints = safeMarginBottom * 72.0 / 25.4;
					double safeMarginLeftPoints = safeMarginLeft * 72.0 / 25.4;
					double safeMarginRightPoints = safeMarginRight * 72.0 / 25.4;
					
					double printableWidth = pageWidth - safeMarginLeftPoints - safeMarginRightPoints;
					double printableHeight = pageHeight - safeMarginTopPoints - safeMarginBottomPoints;
					
					if (printableWidth <= 0 || printableHeight <= 0) {
						printableWidth = pageWidth;
						printableHeight = pageHeight;
						safeMarginTopPoints = 0;
						safeMarginLeftPoints = 0;
					}
					
					double scaleX = printableWidth / layoutImage.getWidth();
					double scaleY = printableHeight / layoutImage.getHeight();
					double scale = Math.min(scaleX, scaleY);
					
					int scaledWidth = (int) (layoutImage.getWidth() * scale);
					int scaledHeight = (int) (layoutImage.getHeight() * scale);
					
					int x = (int) (pageFormat.getImageableX() + safeMarginLeftPoints + (printableWidth - scaledWidth) / 2);
					int y = (int) (pageFormat.getImageableY() + safeMarginTopPoints + (printableHeight - scaledHeight) / 2);
					
					printGraphics.drawImage(layoutImage, x, y, scaledWidth, scaledHeight, null);
					
					return PAGE_EXISTS;
				}
			};
			
			PrinterJob printerJob = PrinterJob.getPrinterJob();
			printerJob.setPrintable(printable);
			
			if (printerJob.printDialog()) {
				updateStatus("正在打印...");
				printerJob.print();
				updateStatus("打印完成");
				
				// 通过UIConfigurationManager获取安全边距值用于显示
				UIConfigurationManager configManager = new UIConfigurationManager();
				String marginInfo = String.format("已应用安全边距: 上%d 下%d 左%d 右%dmm",
					configManager.getSafeMarginTop(),
					configManager.getSafeMarginBottom(),
					configManager.getSafeMarginLeft(),
					configManager.getSafeMarginRight());
				JOptionPane.showMessageDialog(this, "打印任务已发送到打印机\n" + marginInfo, 
					"打印", JOptionPane.INFORMATION_MESSAGE);
			}
			
		} catch (PrinterException e) {
			handleError("打印失败", e);
			updateStatus("打印失败");
		} catch (Exception e) {
			handleError("打印出错", e);
			updateStatus("打印出错");
		}
	}
	
	public static void main(String[] args) {
		try {
			// 设置系统外观和高DPI支持
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			
			System.setProperty("sun.java2d.uiScale", "1.0");
			System.setProperty("awt.useSystemAAFontSettings", "on");
			System.setProperty("swing.aatext", "true");
			
		} catch (Exception e) {
			System.err.println("无法设置系统外观: " + e.getMessage());
		}
		
		SwingUtilities.invokeLater(() -> {
			new PhotoLayoutApp().setVisible(true);
		});
	}
}