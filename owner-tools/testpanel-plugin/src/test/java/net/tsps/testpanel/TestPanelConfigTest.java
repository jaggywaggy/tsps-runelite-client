package net.tsps.testpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import javax.swing.JPanel;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.Keybind;
import org.junit.Test;

public class TestPanelConfigTest
{
	private final TestPanelConfig config = new TestPanelConfig()
	{
	};

	private static KeyEvent press(int modifiers)
	{
		KeyEvent event = new KeyEvent(new JPanel(), KeyEvent.KEY_PRESSED, 0L, modifiers, KeyEvent.VK_PERIOD, KeyEvent.CHAR_UNDEFINED);
		// A real key press carries its extended key code (what Keybind compares); a synthetic one has 0.
		try
		{
			Field extended = KeyEvent.class.getDeclaredField("extendedKeyCode");
			extended.setAccessible(true);
			extended.setLong(event, KeyEvent.VK_PERIOD);
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
		return event;
	}

	@Test
	public void defaultHotkeysAreCtrlPeriodAndCtrlShiftPeriod()
	{
		assertEquals(new Keybind(KeyEvent.VK_PERIOD, InputEvent.CTRL_DOWN_MASK), config.togglePanelKey());
		assertEquals(new Keybind(KeyEvent.VK_PERIOD, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK), config.chatMenuKey());
		assertEquals("Ctrl+Period", config.togglePanelKey().toString());
		assertEquals(600, config.commandGap());
		assertEquals("tspstestpanel", TestPanelConfig.class.getAnnotation(ConfigGroup.class).value());
	}

	@Test
	public void eachHotkeyMatchesOnlyItsOwnKeys()
	{
		KeyEvent ctrlPeriod = press(InputEvent.CTRL_DOWN_MASK);
		KeyEvent ctrlShiftPeriod = press(InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
		KeyEvent period = press(0);

		assertTrue(config.togglePanelKey().matches(ctrlPeriod));
		assertFalse(config.togglePanelKey().matches(ctrlShiftPeriod));
		assertFalse(config.togglePanelKey().matches(period));

		assertTrue(config.chatMenuKey().matches(ctrlShiftPeriod));
		assertFalse(config.chatMenuKey().matches(ctrlPeriod));
	}
}
