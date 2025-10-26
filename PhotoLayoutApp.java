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
 * 证件照拼接排版程序主类
 * 支持高质量图像排版、印刷色块检测、安全边距等专业功能
 * 
 * @author nanhaoluo
 * @version 2.5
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
	private static final int DEFAULT_MARGIN = 10;
	private static final int MIN_COLOR_BLOCK_SIZE = 5;
	private static final int MAX_COLOR_BLOCK_SIZE = 10;
	private static final int COLOR_BLOCK_BORDER = 1;
	private static final int PREVIEW_DPI = 300;
	
	// 打印机类型枚举
	private enum PrinterType {
		/** 标准CMYK打印机 */
		CMYK("CMYK打印机"),
		/** 六色打印机 */
		SIX_COLOR("六色打印机"),
		/** 八色打印机 */
		EIGHT_COLOR("八色打印机"),
		/** 专业十二色打印机 */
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
		initializeComponents();
		setupLayout();
		setupEventListeners();
		updateButtonStates();
		
		setTitle("证件照拼接排版程序 v2.5 - 专业印刷版");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setSize(1200, 800);
		setLocationRelativeTo(null);
		setMinimumSize(new Dimension(1000, 600));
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
		showColorPaletteCheck = new JCheckBox("显示印刷色块", false);
		
		colorButton = new JButton("切割线颜色");
		colorButton.setBackground(lineColor);
		colorButton.setOpaque(true);
		
		bleedColorButton = new JButton("出血线颜色");
		bleedColorButton.setBackground(bleedLineColor);
		bleedColorButton.setOpaque(true);
		
		bgColorButton = new JButton("背景颜色");
		bgColorButton.setBackground(bgColor);
		bgColorButton.setOpaque(true);
		
		importButton = new JButton("导入照片");
		exportButton = new JButton("导出图片");
		printButton = new JButton("直接打印");
		
		customWidthField = new JTextField("25", 5);
		customHeightField = new JTextField("35", 5);
		
		statusLabel = new JLabel("就绪");
		progressBar = new JProgressBar();
		progressBar.setVisible(false);
		
		previewPanel = new PreviewPanel();
		previewPanel.setPreferredSize(new Dimension(600, 500));
		previewPanel.setBorder(BorderFactory.createTitledBorder("预览区域 (固定300DPI)"));
		previewPanel.setBackground(Color.WHITE);
	}
	
	private void setupLayout() {
		setLayout(new BorderLayout());
		
		// 简化工具栏
		JToolBar toolBar = new JToolBar();
		toolBar.setFloatable(false);
		toolBar.add(importButton);
		toolBar.addSeparator();
		toolBar.add(exportButton);
		toolBar.add(printButton);
		
		// 重新组织左侧控制面板
		JPanel controlPanel = new JPanel();
		controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
		controlPanel.setBorder(BorderFactory.createEmptyBorder(DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN, DEFAULT_MARGIN));
		
		// 页面设置组（照片尺寸 + 纸张设置 + 印刷色块）
		JPanel pageSettingsPanel = createPageSettingsPanel();
		
		// 图片设置组
		JPanel imagePanel = createImagePanel();
		
		// 辅助线设置组（切割线 + 出血线 + 排版设置）
		JPanel auxiliaryPanel = createAuxiliaryPanel();
		
		// 打印设置组
		JPanel printPanel = createPrintPanel();
		
		controlPanel.add(pageSettingsPanel);
		controlPanel.add(Box.createVerticalStrut(DEFAULT_MARGIN));
		controlPanel.add(imagePanel);
		controlPanel.add(Box.createVerticalStrut(DEFAULT_MARGIN));
		controlPanel.add(auxiliaryPanel);
		controlPanel.add(Box.createVerticalStrut(DEFAULT_MARGIN));
		controlPanel.add(printPanel);
		controlPanel.add(Box.createVerticalGlue());
		
		// 添加滚动支持
		JScrollPane controlScrollPane = new JScrollPane(controlPanel);
		controlScrollPane.setPreferredSize(new Dimension(320, 0));
		controlScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		controlScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		
		JPanel statusPanel = new JPanel(new BorderLayout());
		JPanel statusLeft = new JPanel(new FlowLayout(FlowLayout.LEFT));
		statusLeft.add(new JLabel("状态: "));
		statusLeft.add(statusLabel);
		statusPanel.add(statusLeft, BorderLayout.WEST);
		statusPanel.add(progressBar, BorderLayout.CENTER);
		
		add(toolBar, BorderLayout.NORTH);
		add(controlScrollPane, BorderLayout.WEST);
		add(new JScrollPane(previewPanel), BorderLayout.CENTER);
		add(statusPanel, BorderLayout.SOUTH);
	}
	
	/**
	 * 创建页面设置面板
	 * 包含照片尺寸、纸张设置和印刷色块选项
	 * 
	 * @return 页面设置面板
	 */
	private JPanel createPageSettingsPanel() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBorder(new TitledBorder("页面设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		gbc.anchor = GridBagConstraints.WEST;
		
		// 照片尺寸部分
		gbc.gridx = 0; gbc.gridy = 0;
		panel.add(new JLabel("照片尺寸:"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(photoSizeCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("宽度(mm):"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(customWidthField, gbc);
		
		gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("高度(mm):"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(customHeightField, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(new JSeparator(), gbc);
		
		// 纸张设置部分
		gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("纸张尺寸:"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(paperSizeCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 5; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("纸张方向:"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(orientationCombo, gbc);
		
		gbc.gridx = 0; gbc.gridy = 6; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("输出DPI:"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(dpiCombo, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(new JSeparator(), gbc);
		
		// 印刷色块选项
		gbc.gridx = 0; gbc.gridy = 8; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showColorPaletteCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 9; gbc.gridwidth = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
		panel.add(new JLabel("打印机类型:"), gbc);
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
		panel.setBorder(new TitledBorder("图片设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.anchor = GridBagConstraints.WEST;
		panel.add(new JLabel("适应模式:"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(imageFitModeCombo, gbc);
		
		gbc.gridx = 0;
		gbc.gridy = 1;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		panel.add(new JLabel("上下偏移(%):"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(imageOffsetSpinner, gbc);
		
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
		panel.setBorder(new TitledBorder("辅助线设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		
		// 排版设置部分
		gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.WEST;
		panel.add(new JLabel("照片间距(mm):"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(spacingSpinner, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(new JSeparator(), gbc);
		
		// 切割线设置
		gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showCutLinesCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1; gbc.anchor = GridBagConstraints.WEST; gbc.weightx = 0;
		panel.add(new JLabel("切割线宽度:"), gbc);
		gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
		panel.add(lineWidthSpinner, gbc);
		
		gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(colorButton, gbc);
		
		// 分割线
		gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(new JSeparator(), gbc);
		
		// 出血线设置
		gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL;
		panel.add(showBleedLinesCheck, gbc);
		
		gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 1; gbc.anchor = GridBagConstraints.WEST; gbc.weightx = 0;
		panel.add(new JLabel("出血线长度(mm):"), gbc);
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
		panel.setBorder(new TitledBorder("安全边距设置"));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.anchor = GridBagConstraints.WEST;
		panel.add(new JLabel("上边距(mm):"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginTopSpinner, gbc);
		
		gbc.gridx = 0;
		gbc.gridy = 1;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		panel.add(new JLabel("下边距(mm):"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginBottomSpinner, gbc);
		
		gbc.gridx = 0;
		gbc.gridy = 2;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		panel.add(new JLabel("左边距(mm):"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginLeftSpinner, gbc);
		
		gbc.gridx = 0;
		gbc.gridy = 3;
		gbc.anchor = GridBagConstraints.WEST;
		gbc.weightx = 0;
		panel.add(new JLabel("右边距(mm):"), gbc);
		gbc.gridx = 1;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;
		panel.add(safeMarginRightSpinner, gbc);
		
		return panel;
	}
	
	private void setupEventListeners() {
		// 辅助线选项
		showCutLinesCheck.addActionListener(e -> {
			showCutLines = showCutLinesCheck.isSelected();
			updateLayoutAsync();
		});
		
		showBleedLinesCheck.addActionListener(e -> {
			showBleedLines = showBleedLinesCheck.isSelected();
			updateLayoutAsync();
		});
		
		imageFitModeCombo.addActionListener(e -> updateLayoutAsync());
		imageOffsetSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginTopSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginBottomSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginLeftSpinner.addChangeListener(e -> updateLayoutAsync());
		safeMarginRightSpinner.addChangeListener(e -> updateLayoutAsync());
		
		showColorPaletteCheck.addActionListener(e -> {
			showColorPalette = showColorPaletteCheck.isSelected();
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
		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		} catch (Exception e) {
			// 如果设置失败，继续使用默认外观
		}
		
		JFileChooser fileChooser = new JFileChooser();
		fileChooser.setFileFilter(new FileNameExtensionFilter("图片文件", JPG_FORMAT, JPEG_FORMAT, PNG_FORMAT, "bmp", "gif"));
		fileChooser.setDialogTitle("选择证件照片");
		fileChooser.setAcceptAllFileFilterUsed(false);
		
		if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			new SwingWorker<BufferedImage, Void>() {
				@Override
				protected BufferedImage doInBackground() throws Exception {
					File selectedFile = fileChooser.getSelectedFile();
					updateStatus("正在加载图片...");
					progressBar.setVisible(true);
					progressBar.setIndeterminate(true);
					
					BufferedImage image = ImageIO.read(selectedFile);
					if (image == null) {
						throw new IOException("无法读取图片文件: " + selectedFile.getName());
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
						JOptionPane.showMessageDialog(PhotoLayoutApp.this,
								"导入照片失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
						updateStatus("照片导入失败");
					} finally {
						progressBar.setVisible(false);
					}
				}
			}.execute();
		}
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
		Graphics2D g2d = scaledImage.createGraphics();
		
		g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
		g2d.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
		
		g2d.drawImage(source, 0, 0, newWidth, newHeight, null);
		g2d.dispose();
		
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
						updateStatus(String.format("排版完成: %d行×%d列，共%d张照片 (布局:%dDPI 渲染:300DPI %dx%d像素)",
								currentLayout.rows, currentLayout.cols,
								currentLayout.rows * currentLayout.cols,
								(Integer) dpiCombo.getSelectedItem(),
								layoutImage.getWidth(), layoutImage.getHeight()));
					}
					updateButtonStates();
				} catch (Exception e) {
					if (!isCancelled()) {
						JOptionPane.showMessageDialog(PhotoLayoutApp.this,
								"排版失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
						updateStatus("排版失败");
					}
				}
			}
		};
		
		layoutWorker.execute();
	}
	
	private SwingWorker<BufferedImage[], Void> layoutWorker;
	
	private BufferedImage generateLayout() throws Exception {
		int photoWidth = parsePositiveInt(customWidthField.getText());
		int photoHeight = parsePositiveInt(customHeightField.getText());
		int spacing = (Integer) spacingSpinner.getValue();
		int lineWidth = (Integer) lineWidthSpinner.getValue();
		int bleedLength = (Integer) bleedLineSpinner.getValue();
		
		// 获取各边安全边距
		int safeMarginTop = (Integer) safeMarginTopSpinner.getValue();
		int safeMarginBottom = (Integer) safeMarginBottomSpinner.getValue();
		int safeMarginLeft = (Integer) safeMarginLeftSpinner.getValue();
		int safeMarginRight = (Integer) safeMarginRightSpinner.getValue();
		
		PaperSize paperSize = (PaperSize) paperSizeCombo.getSelectedItem();
		boolean isLandscape = "横向".equals(orientationCombo.getSelectedItem());
		
		if (paperSize == null || photoWidth <= 0 || photoHeight <= 0) {
			throw new IllegalArgumentException("请检查输入参数");
		}
		
		int paperWidth = isLandscape ? paperSize.height : paperSize.width;
		int paperHeight = isLandscape ? paperSize.width : paperSize.height;
		
		// 布局计算使用选择的DPI
		int layoutDpi = (Integer) dpiCombo.getSelectedItem();
		// 最终渲染固定使用300DPI
		int renderDpi = 300;
		
		// 使用布局DPI计算布局
		int paperWidthPx = mmToPixels(paperWidth, layoutDpi);
		int paperHeightPx = mmToPixels(paperHeight, layoutDpi);
		int photoWidthPx = mmToPixels(photoWidth, layoutDpi);
		int photoHeightPx = mmToPixels(photoHeight, layoutDpi);
		int spacingPx = mmToPixels(spacing, layoutDpi);
		int bleedLengthPx = mmToPixels(bleedLength, layoutDpi);
		
		// 转换安全边距为像素
		int safeMarginTopPx = mmToPixels(safeMarginTop, layoutDpi);
		int safeMarginBottomPx = mmToPixels(safeMarginBottom, layoutDpi);
		int safeMarginLeftPx = mmToPixels(safeMarginLeft, layoutDpi);
		int safeMarginRightPx = mmToPixels(safeMarginRight, layoutDpi);
		
		// 计算色块占用空间（使用布局DPI）
		ColorPaletteInfo paletteInfo = calculateColorPaletteSpace(paperWidth, paperHeight, 
			isLandscape, layoutDpi);
		
		// 计算考虑色块后的有效打印区域
		int effectiveWidth = paperWidthPx - safeMarginLeftPx - safeMarginRightPx;
		int effectiveHeight = paperHeightPx - safeMarginTopPx - safeMarginBottomPx;

		if (showColorPalette && paletteInfo != null) {
			// 色块额外安全边距5mm
			int colorPaletteMarginPx = mmToPixels(5, layoutDpi);
			
			if (isLandscape) {
				// 横向：色块在底部，减少有效高度（色块高度 + 5mm边距）
				effectiveHeight -= (paletteInfo.height + colorPaletteMarginPx);
			} else {
				// 纵向：色块在右侧，减少有效宽度（色块宽度 + 5mm边距）
				effectiveWidth -= (paletteInfo.width + colorPaletteMarginPx);
			}
		}
		
		currentLayout = calculateLayout(effectiveWidth, effectiveHeight,
				photoWidthPx, photoHeightPx, spacingPx, 
				safeMarginTopPx, safeMarginLeftPx);
		
		// 使用300DPI重新计算渲染尺寸
		int renderPaperWidthPx = mmToPixels(paperWidth, renderDpi);
		int renderPaperHeightPx = mmToPixels(paperHeight, renderDpi);
		int renderLineWidth = Math.max(1, (int)(lineWidth * renderDpi / (double)layoutDpi));
		int renderBleedLengthPx = mmToPixels(bleedLength, renderDpi);
		
		return generateLayoutImage(currentLayout, renderLineWidth, renderBleedLengthPx, 
			renderPaperWidthPx, renderPaperHeightPx, paperWidth, paperHeight, 
			isLandscape, renderDpi, layoutDpi);
	}
	
	private void updateLayout() {
		updateLayoutAsync();
	}
	
	private int parsePositiveInt(String text) throws NumberFormatException {
		int value = Integer.parseInt(text.trim());
		if (value <= 0) {
			throw new NumberFormatException("数值必须大于0");
		}
		return value;
	}
	
	private int mmToPixels(int mm, int dpi) {
		return (int) Math.round(mm * dpi / 25.4);
	}
	
	private LayoutResult calculateLayout(int effectiveWidth, int effectiveHeight,
	                                   int photoWidth, int photoHeight, int spacing, 
	                                   int safeMarginTop, int safeMarginLeft) {
		
		int cols = Math.max(1, (effectiveWidth + spacing) / (photoWidth + spacing));
		int rows = Math.max(1, (effectiveHeight + spacing) / (photoHeight + spacing));
		
		int totalWidth = cols * photoWidth + Math.max(0, (cols - 1) * spacing);
		int totalHeight = rows * photoHeight + Math.max(0, (rows - 1) * spacing);
		
		// 证件照始终基于四边居中对齐
		int offsetX = safeMarginLeft + Math.max(0, (effectiveWidth - totalWidth) / 2);
		int offsetY = safeMarginTop + Math.max(0, (effectiveHeight - totalHeight) / 2);
		
		return new LayoutResult(effectiveWidth + safeMarginLeft + mmToPixels((Integer) safeMarginRightSpinner.getValue(), (Integer) dpiCombo.getSelectedItem()), 
				effectiveHeight + safeMarginTop + mmToPixels((Integer) safeMarginBottomSpinner.getValue(), (Integer) dpiCombo.getSelectedItem()), 
				photoWidth, photoHeight, spacing, cols, rows, offsetX, offsetY);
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
		String fitMode = (String) imageFitModeCombo.getSelectedItem();
		int offsetPercent = (Integer) imageOffsetSpinner.getValue();
		
		BufferedImage result = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D g2d = result.createGraphics();
		
		g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		
		g2d.setColor(bgColor);
		g2d.fillRect(0, 0, targetWidth, targetHeight);
		
		switch (fitMode) {
			case "拉伸适应":
				g2d.drawImage(source, 0, 0, targetWidth, targetHeight, null);
				break;
				
			case "等比裁剪":
				{
					double scaleX = (double) targetWidth / source.getWidth();
					double scaleY = (double) targetHeight / source.getHeight();
					double scale = Math.max(scaleX, scaleY);
					
					int scaledWidth = (int) (source.getWidth() * scale);
					int scaledHeight = (int) (source.getHeight() * scale);
					
					int x = (targetWidth - scaledWidth) / 2;
					int y = (targetHeight - scaledHeight) / 2;
					
					int offsetPixels = (int) (targetHeight * offsetPercent / 100.0);
					y += offsetPixels;
					
					g2d.drawImage(source, x, y, scaledWidth, scaledHeight, null);
				}
				break;
				
			case "等比填充":
				{
					double scaleX = (double) targetWidth / source.getWidth();
					double scaleY = (double) targetHeight / source.getHeight();
					double scale = Math.min(scaleX, scaleY);
					
					int scaledWidth = (int) (source.getWidth() * scale);
					int scaledHeight = (int) (source.getHeight() * scale);
					
					int x = (targetWidth - scaledWidth) / 2;
					int y = (targetHeight - scaledHeight) / 2;
					
					int offsetPixels = (int) ((targetHeight - scaledHeight) * offsetPercent / 100.0);
					y += offsetPixels;
					
					g2d.drawImage(source, x, y, scaledWidth, scaledHeight, null);
				}
				break;
			default:
				// 默认使用拉伸适应
				g2d.drawImage(source, 0, 0, targetWidth, targetHeight, null);
				break;
		}
		
		g2d.dispose();
		return result;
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
	 * 生成印刷色块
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
			
			Graphics2D g2d = palette.createGraphics();
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			
			// 绘制色块
			for (int i = 0; i < colors.length; i++) {
				int x = i * blockSizePx;
				
				g2d.setColor(colors[i]);
				g2d.fillRect(x, 0, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				
				// 只给白色色块添加边框
				if (colors[i].equals(Color.WHITE)) {
					g2d.setColor(Color.LIGHT_GRAY);
					g2d.drawRect(x, 0, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				}
			}
			g2d.dispose();
		} else {
			// 纵向：色块竖向排列
			int paletteWidth = blockSizePx;
			int paletteHeight = colors.length * blockSizePx;
			palette = new BufferedImage(paletteWidth, paletteHeight, BufferedImage.TYPE_INT_RGB);
			
			Graphics2D g2d = palette.createGraphics();
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			
			// 绘制色块
			for (int i = 0; i < colors.length; i++) {
				int y = i * blockSizePx;
				
				g2d.setColor(colors[i]);
				g2d.fillRect(0, y, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				
				// 只给白色色块添加边框
				if (colors[i].equals(Color.WHITE)) {
					g2d.setColor(Color.LIGHT_GRAY);
					g2d.drawRect(0, y, blockSizePx - COLOR_BLOCK_BORDER, blockSizePx - COLOR_BLOCK_BORDER);
				}
			}
			g2d.dispose();
		}
		
		return palette;
	}
	
	private BufferedImage generateLayoutImage(LayoutResult layout, int lineWidth, int bleedLength, 
											int paperWidth, int paperHeight, int paperWidthMm, 
											int paperHeightMm, boolean isLandscape, int renderDpi, int layoutDpi) {
		BufferedImage result = new BufferedImage(paperWidth, paperHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D g2d = result.createGraphics();
		
		try {
			g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
			g2d.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
			g2d.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_ENABLE);
			g2d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			
			g2d.setColor(bgColor);
			g2d.fillRect(0, 0, paperWidth, paperHeight);
			
			// 计算DPI缩放比例
			double dpiScale = renderDpi / (double)layoutDpi;
			
			// 缩放布局参数到渲染DPI
			int renderPhotoWidth = (int)(layout.photoWidth * dpiScale);
			int renderPhotoHeight = (int)(layout.photoHeight * dpiScale);
			int renderSpacing = (int)(layout.spacing * dpiScale);
			int renderOffsetX = (int)(layout.offsetX * dpiScale);
			int renderOffsetY = (int)(layout.offsetY * dpiScale);
			
			BufferedImage fittedImage = fitImageToSize(sourceImage, renderPhotoWidth, renderPhotoHeight);
			
			// 绘制照片
			for (int row = 0; row < layout.rows; row++) {
				for (int col = 0; col < layout.cols; col++) {
					int x = renderOffsetX + col * (renderPhotoWidth + renderSpacing);
					int y = renderOffsetY + row * (renderPhotoHeight + renderSpacing);
					
					g2d.drawImage(fittedImage, x, y, null);
				}
			}
			
			// 绘制切割线
			if (showCutLines) {
				g2d.setColor(lineColor);
				g2d.setStroke(new BasicStroke(lineWidth, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
				
				for (int row = 0; row < layout.rows; row++) {
					for (int col = 0; col < layout.cols; col++) {
						int x = renderOffsetX + col * (renderPhotoWidth + renderSpacing);
						int y = renderOffsetY + row * (renderPhotoHeight + renderSpacing);
						
						g2d.drawRect(x, y, renderPhotoWidth, renderPhotoHeight);
					}
				}
			}
			
			// 绘制出血线
			if (showBleedLines && bleedLength > 0) {
				g2d.setColor(bleedLineColor);
				g2d.setStroke(new BasicStroke(Math.max(1, lineWidth - 1),
						BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				
				for (int row = 0; row < layout.rows; row++) {
					for (int col = 0; col < layout.cols; col++) {
						int x = renderOffsetX + col * (renderPhotoWidth + renderSpacing);
						int y = renderOffsetY + row * (renderPhotoHeight + renderSpacing);
						
						drawBleedLines(g2d, x, y, renderPhotoWidth, renderPhotoHeight, bleedLength);
					}
				}
			}
			
			// 嵌入印刷色块（使用渲染DPI）
			if (showColorPalette) {
				addColorPaletteToLayout(g2d, paperWidth, paperHeight, layout, 
					paperWidthMm, paperHeightMm, isLandscape, renderDpi, dpiScale);
			}
			
			// 绘制外边框
			g2d.setColor(lineColor);
			g2d.setStroke(new BasicStroke(lineWidth));
			g2d.drawRect(0, 0, paperWidth - 1, paperHeight - 1);
			
		} finally {
			g2d.dispose();
		}
		
		return result;
	}
	
	/**
	 * 将色块添加到布局中，不覆盖证件照
	 * 
	 * @param g2d 图形上下文
	 * @param paperWidth 纸张宽度（像素）
	 * @param paperHeight 纸张高度（像素）
	 * @param layout 布局结果
	 * @param paperWidthMm 纸张宽度（毫米）
	 * @param paperHeightMm 纸张高度（毫米）
	 * @param isLandscape 是否横向
	 * @param dpi DPI值
	 */
	private void addColorPaletteToLayout(Graphics2D g2d, int paperWidth, int paperHeight, 
		LayoutResult layout, int paperWidthMm, int paperHeightMm, boolean isLandscape, 
		int renderDpi, double dpiScale) {
		
		// 生成色块（使用渲染DPI）
		BufferedImage palette = generateColorPalette(paperWidthMm, paperHeightMm, isLandscape, renderDpi);
		
		// 获取安全边距像素值（使用渲染DPI）
		int safeMarginTop = mmToPixels((Integer) safeMarginTopSpinner.getValue(), renderDpi);
		int safeMarginBottom = mmToPixels((Integer) safeMarginBottomSpinner.getValue(), renderDpi);
		int safeMarginLeft = mmToPixels((Integer) safeMarginLeftSpinner.getValue(), renderDpi);
		int safeMarginRight = mmToPixels((Integer) safeMarginRightSpinner.getValue(), renderDpi);
		
		// 色块额外安全边距5mm（使用渲染DPI）
		int colorPaletteMargin = mmToPixels(5, renderDpi);
		
		int paletteX, paletteY;
		
		if (isLandscape) {
			// 横向：色块贴合底部安全边距，但要保留5mm距离证件照区域
			paletteX = safeMarginLeft + (paperWidth - safeMarginLeft - safeMarginRight - palette.getWidth()) / 2;
			paletteY = paperHeight - safeMarginBottom - palette.getHeight();
		} else {
			// 纵向：色块贴合右侧安全边距，但要保留5mm距离证件照区域
			paletteX = paperWidth - safeMarginRight - palette.getWidth();
			paletteY = safeMarginTop + (paperHeight - safeMarginTop - safeMarginBottom - palette.getHeight()) / 2;
		}
		
		// 确保色块在有效区域内
		if (paletteX > 0 && paletteY > 0 && 
			paletteX + palette.getWidth() <= paperWidth && 
			paletteY + palette.getHeight() <= paperHeight) {
			g2d.drawImage(palette, paletteX, paletteY, null);
		}
	}
	
	private void drawBleedLines(Graphics2D g2d, int x, int y, int width, int height, int bleedLength) {
		// 左上角
		g2d.drawLine(x - bleedLength, y, x, y);
		g2d.drawLine(x, y - bleedLength, x, y);
		
		// 右上角
		g2d.drawLine(x + width, y, x + width + bleedLength, y);
		g2d.drawLine(x + width, y - bleedLength, x + width, y);
		
		// 左下角
		g2d.drawLine(x - bleedLength, y + height, x, y + height);
		g2d.drawLine(x, y + height, x, y + height + bleedLength);
		
		// 右下角
		g2d.drawLine(x + width, y + height, x + width + bleedLength, y + height);
		g2d.drawLine(x + width, y + height, x + width, y + height + bleedLength);
	}
	
	private void exportImage() {
		if (layoutImage == null) {
			JOptionPane.showMessageDialog(this, "请先导入照片并生成排版", "提示", JOptionPane.WARNING_MESSAGE);
			return;
		}
		
		JFileChooser fileChooser = new JFileChooser();
		fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("PNG图片 (*.png)", PNG_FORMAT));
		fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("JPG图片 (*.jpg)", JPG_FORMAT));
		fileChooser.setFileFilter(fileChooser.getChoosableFileFilters()[0]);
		fileChooser.setDialogTitle("导出排版图片");
		
		String defaultName = "证件照排版_" + System.currentTimeMillis();
		fileChooser.setSelectedFile(new File(defaultName + PNG_EXTENSION));
		
		if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
			new SwingWorker<Void, Void>() {
				@Override
				protected Void doInBackground() throws Exception {
					File file = fileChooser.getSelectedFile();
					String fileName = file.getName().toLowerCase();
					String format = PNG_FORMAT;
					
					updateStatus("正在导出图片...");
					progressBar.setVisible(true);
					progressBar.setIndeterminate(true);
					
					if (fileName.endsWith(JPG_EXTENSION) || fileName.endsWith(JPEG_EXTENSION)) {
						format = JPG_FORMAT;
					} else if (!fileName.endsWith(PNG_EXTENSION)) {
						file = new File(file.getAbsolutePath() + PNG_EXTENSION);
					}
					
					BufferedImage outputImage = layoutImage;
					if (JPG_FORMAT.equals(format)) {
						outputImage = new BufferedImage(layoutImage.getWidth(),
								layoutImage.getHeight(), BufferedImage.TYPE_INT_RGB);
						Graphics2D g = outputImage.createGraphics();
						g.setColor(Color.WHITE);
						g.fillRect(0, 0, outputImage.getWidth(), outputImage.getHeight());
						g.drawImage(layoutImage, 0, 0, null);
						g.dispose();
					}
					
					ImageIO.write(outputImage, format, file);
					return null;
				}
				
				@Override
				protected void done() {
					try {
						get();
						updateStatus("图片导出成功");
						JOptionPane.showMessageDialog(PhotoLayoutApp.this,
								"图片导出成功！", "导出完成", JOptionPane.INFORMATION_MESSAGE);
					} catch (Exception e) {
						updateStatus("图片导出失败");
						JOptionPane.showMessageDialog(PhotoLayoutApp.this,
								"导出失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
					} finally {
						progressBar.setVisible(false);
					}
				}
			}.execute();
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
				Graphics2D g2d = (Graphics2D) g.create();
				g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				
				int x = (getWidth() - imageToDisplay.getWidth()) / 2;
				int y = (getHeight() - imageToDisplay.getHeight()) / 2;
				
				x = Math.max(DEFAULT_MARGIN, x);
				y = Math.max(DEFAULT_MARGIN, y);
				
				// 绘制阴影效果
				g2d.setColor(new Color(0, 0, 0, 50));
				g2d.fillRect(x + 3, y + 3, imageToDisplay.getWidth(), imageToDisplay.getHeight());
				
				// 绘制主图片
				g2d.drawImage(imageToDisplay, x, y, null);
				
				// 绘制边框
				g2d.setColor(Color.GRAY);
				g2d.setStroke(new BasicStroke(1));
				g2d.drawRect(x - 1, y - 1, imageToDisplay.getWidth() + 1, imageToDisplay.getHeight() + 1);
				
				// 显示详细信息
				// 在预览面板的 paintComponent 方法中，修改信息显示：
				if (layoutImage != null) {
					g2d.setColor(Color.DARK_GRAY);
					g2d.setFont(new Font("微软雅黑", Font.PLAIN, 12));
					String colorPaletteInfo = showColorPalette ? " | 色块边距:+5mm" : "";
					String info = String.format("预览:300DPI | 输出:%dDPI %d×%d像素 | 安全边距:上%d下%d左%d右%dmm%s", 
						(Integer) dpiCombo.getSelectedItem(),
						layoutImage.getWidth(), layoutImage.getHeight(),
						(Integer) safeMarginTopSpinner.getValue(),
						(Integer) safeMarginBottomSpinner.getValue(),
						(Integer) safeMarginLeftSpinner.getValue(),
						(Integer) safeMarginRightSpinner.getValue(),
						colorPaletteInfo);
					g2d.drawString(info, x, y - 5);
				}
				
				g2d.dispose();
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
					"证件照拼接排版程序 v2.5",
					"",
					"✨ 专业印刷版功能",
					"• 预览固定300DPI，输出可调DPI",
					"• 切割线和出血线均可选择",
					"• 支持多种打印机色块检测",
					"• 色块不覆盖证件照区域",
					"• 横向纸张色块贴合底部",
					"• 证件照始终四边居中对齐",
					"",
					"📷 点击「导入照片」开始使用",
					"",
					"支持格式：JPG、PNG、BMP、GIF",
					"支持打印机：CMYK/六色/八色/十二色"
			};
			
			int totalHeight = lines.length * fm.getHeight();
			int startY = (getHeight() - totalHeight) / 2;
			
			for (int i = 0; i < lines.length; i++) {
				String line = lines[i];
				if (line.startsWith("✨") || line.startsWith("📷")) {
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
				JOptionPane.showMessageDialog(PhotoLayoutApp.this,
						"拖拽导入失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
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
					
					Graphics2D g2d = (Graphics2D) graphics;
					
					// 设置高质量打印参数
					g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
					g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
					g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
					
					// 计算打印区域，考虑安全边距
					double pageWidth = pageFormat.getImageableWidth();
					double pageHeight = pageFormat.getImageableHeight();
					
					int safeMarginTop = (Integer) safeMarginTopSpinner.getValue();
					int safeMarginBottom = (Integer) safeMarginBottomSpinner.getValue();
					int safeMarginLeft = (Integer) safeMarginLeftSpinner.getValue();
					int safeMarginRight = (Integer) safeMarginRightSpinner.getValue();
					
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
					
					g2d.drawImage(layoutImage, x, y, scaledWidth, scaledHeight, null);
					
					return PAGE_EXISTS;
				}
			};
			
			PrinterJob printerJob = PrinterJob.getPrinterJob();
			printerJob.setPrintable(printable);
			
			if (printerJob.printDialog()) {
				updateStatus("正在打印...");
				printerJob.print();
				updateStatus("打印完成");
				String marginInfo = String.format("已应用安全边距: 上%d 下%d 左%d 右%dmm",
					(Integer) safeMarginTopSpinner.getValue(),
					(Integer) safeMarginBottomSpinner.getValue(),
					(Integer) safeMarginLeftSpinner.getValue(),
					(Integer) safeMarginRightSpinner.getValue());
				JOptionPane.showMessageDialog(this, "打印任务已发送到打印机\n" + marginInfo, 
					"打印", JOptionPane.INFORMATION_MESSAGE);
			}
			
		} catch (PrinterException e) {
			JOptionPane.showMessageDialog(this, "打印失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
			updateStatus("打印失败");
		} catch (Exception e) {
			JOptionPane.showMessageDialog(this, "打印出错：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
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