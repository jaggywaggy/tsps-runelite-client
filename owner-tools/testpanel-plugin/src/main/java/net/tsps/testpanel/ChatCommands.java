package net.tsps.testpanel;

/** How a button's command becomes the chat text the player would type. */
public final class ChatCommands
{
	/** The official client's chatbox takes at most 80 characters. */
	static final int MAX_LENGTH = 80;

	private ChatCommands()
	{
	}

	/**
	 * "echo cerberus" or "::echo cerberus" -> "::echo cerberus"; null for a blank command or one
	 * longer than the chatbox allows.
	 */
	public static String toChatText(String command)
	{
		if (command == null)
		{
			return null;
		}
		String text = command.trim();
		while (text.startsWith("::"))
		{
			text = text.substring(2).trim();
		}
		if (text.isEmpty())
		{
			return null;
		}
		text = "::" + text;
		return text.length() > MAX_LENGTH ? null : text;
	}
}
