package net.tsps.testpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ChatCommandsTest
{
	@Test
	public void prefixesTheCommandOnce()
	{
		assertEquals("::echo cerberus", ChatCommands.toChatText("echo cerberus"));
		assertEquals("::echo cerberus", ChatCommands.toChatText("::echo cerberus"));
		assertEquals("::test menu", ChatCommands.toChatText("  test menu "));
	}

	@Test
	public void rejectsBlankAndOverlongCommands()
	{
		assertNull(ChatCommands.toChatText(null));
		assertNull(ChatCommands.toChatText("   "));
		assertNull(ChatCommands.toChatText("::"));
		assertNull(ChatCommands.toChatText(new String(new char[79]).replace('\0', 'x')));
		assertEquals(80, ChatCommands.toChatText(new String(new char[78]).replace('\0', 'x')).length());
	}
}
