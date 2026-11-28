package net.tsps.testpanel;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import net.runelite.client.config.Keybind;
import net.runelite.client.ui.components.IconTextField;
import org.junit.Test;

public class TestPanelPanelTest
{
	private static void collect(Container container, List<JButton> into)
	{
		for (Component child : container.getComponents())
		{
			// Only the panel's own buttons: the search box (IconTextField) has its own clear and suggestion buttons.
			if (child instanceof IconTextField)
			{
				continue;
			}
			if (child instanceof JButton)
			{
				into.add((JButton) child);
			}
			if (child instanceof Container)
			{
				collect((Container) child, into);
			}
		}
	}

	@Test
	public void clickingAButtonSendsItsCommandsInOrder() throws Exception
	{
		ButtonCatalog catalog = ButtonCatalog.load(new Gson());
		List<List<String>> sent = new ArrayList<>();
		TestPanelPanel panel = new TestPanelPanel(catalog, sent::add, () -> Keybind.NOT_SET, () -> { });

		List<JButton> buttons = new ArrayList<>();
		collect(panel, buttons);
		int rows = 0;
		for (ButtonCatalog.Section section : catalog.getSections())
		{
			rows += section.getButtons().size();
		}
		// Every row, plus the "::test menu" button.
		assertEquals(rows + 1, buttons.size());

		for (JButton button : buttons)
		{
			if (button.getText().contains("Inferno: next run"))
			{
				button.doClick();
			}
			if (button.getText().contains("::test menu"))
			{
				button.doClick();
			}
		}
		assertEquals(List.of(List.of("test menu"), List.of("infernowave 69", "tele 2495 5111 0")), sent);
	}
}
