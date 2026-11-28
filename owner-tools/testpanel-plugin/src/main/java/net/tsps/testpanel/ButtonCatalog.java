package net.tsps.testpanel;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The test panel's sections and buttons, read from test-panel.json (generated from the tsps server's
 * own test panel by tools/generate-buttons.js), and the search over them.
 */
public final class ButtonCatalog
{
	static final String RESOURCE = "test-panel.json";

	/** One section: a title and its buttons, in the server panel's order. */
	public static final class Section
	{
		String title;
		List<Button> buttons;

		Section()
		{
		}

		Section(String title, List<Button> buttons)
		{
			this.title = title;
			this.buttons = buttons;
		}

		public String getTitle()
		{
			return title;
		}

		public List<Button> getButtons()
		{
			return buttons == null ? Collections.emptyList() : buttons;
		}
	}

	/** One button: its label, the chat commands it sends in order (without "::"), and search words. */
	public static final class Button
	{
		String label;
		List<String> commands;
		String detail;
		String terms;

		public String getLabel()
		{
			return label;
		}

		public List<String> getCommands()
		{
			return commands == null ? Collections.emptyList() : commands;
		}

		public String getDetail()
		{
			return detail;
		}

		String searchText()
		{
			StringBuilder text = new StringBuilder(label == null ? "" : label);
			if (detail != null)
			{
				text.append(' ').append(detail);
			}
			if (terms != null)
			{
				text.append(' ').append(terms);
			}
			for (String command : getCommands())
			{
				text.append(" ::").append(command);
			}
			return text.toString().toLowerCase(Locale.ROOT);
		}
	}

	private static final class Data
	{
		int league;
		List<Section> sections;
	}

	private final int league;
	private final List<Section> sections;

	private ButtonCatalog(int league, List<Section> sections)
	{
		this.league = league;
		this.sections = sections;
	}

	/** Reads the catalog shipped in the plugin jar. */
	public static ButtonCatalog load(Gson gson) throws IOException
	{
		try (InputStream in = ButtonCatalog.class.getResourceAsStream(RESOURCE))
		{
			if (in == null)
			{
				throw new IOException("missing resource " + RESOURCE);
			}
			return read(gson, new InputStreamReader(in, StandardCharsets.UTF_8));
		}
	}

	static ButtonCatalog read(Gson gson, Reader reader) throws IOException
	{
		Data data = gson.fromJson(reader, Data.class);
		if (data == null || data.sections == null)
		{
			throw new IOException(RESOURCE + " has no sections");
		}
		List<Section> sections = new ArrayList<>();
		for (Section section : data.sections)
		{
			List<Button> buttons = new ArrayList<>();
			for (Button button : section.getButtons())
			{
				if (button.label != null && !button.getCommands().isEmpty())
				{
					buttons.add(button);
				}
			}
			if (section.title != null && !buttons.isEmpty())
			{
				sections.add(new Section(section.title, Collections.unmodifiableList(buttons)));
			}
		}
		return new ButtonCatalog(data.league, Collections.unmodifiableList(sections));
	}

	public int getLeague()
	{
		return league;
	}

	public List<Section> getSections()
	{
		return sections;
	}

	/**
	 * The sections and buttons matching a search: every word of the query must appear in the button's
	 * label, detail, search terms or commands, or in its section's title. An empty query matches all.
	 */
	public List<Section> filter(String query)
	{
		String[] words = query == null ? new String[0] : query.trim().toLowerCase(Locale.ROOT).split("\\s+");
		if (words.length == 0 || (words.length == 1 && words[0].isEmpty()))
		{
			return sections;
		}
		List<Section> result = new ArrayList<>();
		for (Section section : sections)
		{
			String title = section.title.toLowerCase(Locale.ROOT);
			List<Button> matches = new ArrayList<>();
			for (Button button : section.getButtons())
			{
				String text = title + " " + button.searchText();
				boolean all = true;
				for (String word : words)
				{
					if (!text.contains(word))
					{
						all = false;
						break;
					}
				}
				if (all)
				{
					matches.add(button);
				}
			}
			if (!matches.isEmpty())
			{
				result.add(new Section(section.title, matches));
			}
		}
		return result;
	}
}
