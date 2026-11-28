package net.tsps.testpanel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.config.Keybind;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

/** The sidebar panel: a search box, then the server test panel's sections and buttons. */
class TestPanelPanel extends PluginPanel
{
	private final ButtonCatalog catalog;
	private final Consumer<List<String>> send;
	private final IconTextField search = new IconTextField();
	private final JLabel status = new JLabel();
	private final JPanel list = new JPanel(new DynamicGridLayout(0, 1, 0, 3));

	TestPanelPanel(ButtonCatalog catalog, Consumer<List<String>> send, Supplier<Keybind> toggleKey, Runnable toggle)
	{
		this.catalog = catalog;
		this.send = send;
		setLayout(new BorderLayout(0, 6));
		setBorder(new EmptyBorder(8, 8, 8, 8));

		JPanel top = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		JLabel title = new JLabel("TSPS Test Panel");
		title.setForeground(ColorScheme.BRAND_ORANGE);
		title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
		top.add(title);

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setPreferredSize(new Dimension(PANEL_WIDTH - 20, 30));
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				rebuild();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				rebuild();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				rebuild();
			}
		});
		search.addClearListener(this::rebuild);
		search.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyPressed(KeyEvent e)
			{
				// The canvas hotkey does not see keys typed here, so the same key closes the panel.
				if (toggleKey.get().matches(e))
				{
					e.consume();
					toggle.run();
				}
				else if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
				{
					search.setText("");
				}
			}
		});
		top.add(search);

		JButton menu = new JButton("Chatbox menu (::test menu)");
		menu.setToolTipText("Sends ::test menu: the server's chatbox option menus");
		menu.addActionListener(e -> send.accept(List.of("test menu")));
		top.add(menu);

		status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		status.setFont(status.getFont().deriveFont(11f));
		status.setText("Click a button to send its command. Replies show in chat.");
		top.add(status);

		add(top, BorderLayout.NORTH);
		add(list, BorderLayout.CENTER);
		rebuild();
	}

	void focusSearch()
	{
		search.requestFocusInWindow();
	}

	/** Shows a line under the search box (callable from any thread). */
	void setStatus(String text)
	{
		SwingUtilities.invokeLater(() -> status.setText(html(text)));
	}

	private void rebuild()
	{
		list.removeAll();
		List<ButtonCatalog.Section> sections = catalog.filter(search.getText());
		if (sections.isEmpty())
		{
			JLabel none = new JLabel("No matching buttons.");
			none.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			list.add(none);
		}
		for (ButtonCatalog.Section section : sections)
		{
			JLabel header = new JLabel(section.getTitle());
			header.setForeground(ColorScheme.BRAND_ORANGE);
			header.setFont(header.getFont().deriveFont(Font.BOLD));
			header.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
			list.add(header);
			for (ButtonCatalog.Button button : section.getButtons())
			{
				list.add(buttonFor(button));
			}
		}
		list.revalidate();
		list.repaint();
	}

	private JButton buttonFor(ButtonCatalog.Button button)
	{
		String detail = button.getDetail();
		JButton component = new JButton("<html><body style='width: 160px'>" + escape(button.getLabel())
			+ (detail == null ? "" : "<br><font color='#7fff7f'>" + escape(detail) + "</font>") + "</body></html>");
		component.setHorizontalAlignment(JButton.LEFT);
		StringBuilder tip = new StringBuilder("<html>");
		for (String command : button.getCommands())
		{
			tip.append(escape(ChatCommands.toChatText(command))).append("<br>");
		}
		component.setToolTipText(tip.append("</html>").toString());
		component.addActionListener(e -> send.accept(button.getCommands()));
		return component;
	}

	private static String html(String text)
	{
		return "<html><body style='width: 170px'>" + escape(text) + "</body></html>";
	}

	private static String escape(String text)
	{
		return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
