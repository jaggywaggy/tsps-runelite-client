package net.tsps.testpanel;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.HotkeyListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The tsps server's developer test panel (::test, Ctrl+. in the browser client) as a RuneLite
 * sidebar panel. The server's own panel is a custom interface the official cache does not have, so
 * it cannot open in RuneLite; this panel has the same buttons, and each one sends its typed chat
 * command(s) as the player, exactly as the server's panel does. For the local tsps server only.
 */
@PluginDescriptor(
	name = "TSPS Test Panel",
	description = "The tsps server's ::test developer panel: buttons that send its chat commands",
	tags = {"tsps", "test", "developer", "league", "echo"}
)
public class TestPanelPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(TestPanelPlugin.class);

	/** ScriptID.CHAT_SEND's arguments after the text: public chat, no clan, no target. */
	private static final int CHAT_MODE_PUBLIC = 0;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private KeyManager keyManager;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private Gson gson;

	@Inject
	private TestPanelConfig config;

	private TestPanelPanel panel;
	private NavigationButton navButton;

	private final HotkeyListener toggleHotkey = new HotkeyListener(() -> config.togglePanelKey())
	{
		@Override
		public void hotkeyPressed()
		{
			SwingUtilities.invokeLater(TestPanelPlugin.this::togglePanel);
		}
	};

	private final HotkeyListener menuHotkey = new HotkeyListener(() -> config.chatMenuKey())
	{
		@Override
		public void hotkeyPressed()
		{
			sendCommands(List.of("test menu"));
		}
	};

	@Provides
	TestPanelConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TestPanelConfig.class);
	}

	@Override
	protected void startUp() throws Exception
	{
		ButtonCatalog catalog = ButtonCatalog.load(gson);
		panel = new TestPanelPanel(catalog, this::sendCommands, () -> config.togglePanelKey(), this::togglePanel);
		navButton = NavigationButton.builder()
			.tooltip("TSPS Test Panel")
			.icon(icon())
			.priority(12)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		keyManager.registerKeyListener(toggleHotkey);
		keyManager.registerKeyListener(menuHotkey);
	}

	@Override
	protected void shutDown()
	{
		keyManager.unregisterKeyListener(toggleHotkey);
		keyManager.unregisterKeyListener(menuHotkey);
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
	}

	/** Opens the panel (and its search box), or closes it when it is the one showing. On the EDT. */
	private void togglePanel()
	{
		if (panel == null || navButton == null)
		{
			return;
		}
		if (panel.isShowing())
		{
			// As RuneLite's own "toggle plugin panel" key: no tab selected, the game gets focus back.
			clientToolbar.openPanel(null);
		}
		else
		{
			clientToolbar.openPanel(navButton);
			panel.focusSearch();
		}
	}

	/** Sends each command as typed chat, in order, the next one after the configured gap. */
	private void sendCommands(List<String> commands)
	{
		List<String> texts = new ArrayList<>();
		for (String command : commands)
		{
			String text = ChatCommands.toChatText(command);
			if (text != null)
			{
				texts.add(text);
			}
		}
		long gap = Math.max(0, config.commandGap());
		for (int i = 0; i < texts.size(); i++)
		{
			String text = texts.get(i);
			if (i == 0)
			{
				clientThread.invokeLater(() -> sendChat(text));
			}
			else
			{
				executor.schedule(() -> clientThread.invokeLater(() -> sendChat(text)), gap * i, TimeUnit.MILLISECONDS);
			}
		}
	}

	/**
	 * Sends one chat line as the player, on the client thread: the client's own chat-send script
	 * (ScriptID.CHAT_SEND, the one RuneLite's ChatInputManager re-runs), allowed to send packets.
	 * The gateway passes "::..." public chat to tsps, whose chat path runs it as a command.
	 */
	private void sendChat(String text)
	{
		TestPanelPanel shown = panel;
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			if (shown != null)
			{
				shown.setStatus("Log in first: " + text + " was not sent.");
			}
			return;
		}
		client.createScriptEventBuilder(ScriptID.CHAT_SEND, text, CHAT_MODE_PUBLIC, 0, 0, -1)
			.build()
			.setCanSendPackets(true)
			.run();
		log.debug("tsps test panel sent {}", text);
		if (shown != null)
		{
			shown.setStatus("Sent " + text);
		}
	}

	/** A small orange "T" tile for the sidebar button. */
	private static BufferedImage icon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(new Color(220, 138, 0));
		g.fillRoundRect(1, 1, 14, 14, 4, 4);
		g.setColor(new Color(40, 30, 20));
		g.setStroke(new BasicStroke(1f));
		g.drawRoundRect(1, 1, 14, 14, 4, 4);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
		g.drawString("T", 5, 12);
		g.dispose();
		return image;
	}
}
