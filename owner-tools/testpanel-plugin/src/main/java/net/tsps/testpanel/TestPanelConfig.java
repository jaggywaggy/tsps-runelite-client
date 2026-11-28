package net.tsps.testpanel;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(TestPanelConfig.GROUP)
public interface TestPanelConfig extends Config
{
	String GROUP = "tspstestpanel";

	@ConfigItem(
		keyName = "togglePanelKey",
		name = "Open/close the panel",
		description = "Opens the TSPS Test Panel in the sidebar, or closes it when it is open (the browser client's Ctrl+.)",
		position = 1
	)
	default Keybind togglePanelKey()
	{
		return new Keybind(KeyEvent.VK_PERIOD, InputEvent.CTRL_DOWN_MASK);
	}

	@ConfigItem(
		keyName = "chatMenuKey",
		name = "Chatbox menu (::test menu)",
		description = "Sends ::test menu: the same buttons as the server's chatbox option menus",
		position = 2
	)
	default Keybind chatMenuKey()
	{
		return new Keybind(KeyEvent.VK_PERIOD, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
	}

	@Range(min = 0, max = 5000)
	@Units(Units.MILLISECONDS)
	@ConfigItem(
		keyName = "commandGap",
		name = "Gap between commands",
		description = "For a button that sends two commands (the Fight Caves and Inferno jumps): the wait before the next one",
		position = 3
	)
	default int commandGap()
	{
		return 600;
	}
}
