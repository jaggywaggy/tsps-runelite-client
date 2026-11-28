package net.tsps.testpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.BeforeClass;
import org.junit.Test;

public class ButtonCatalogTest
{
	private static ButtonCatalog catalog;

	@BeforeClass
	public static void load() throws Exception
	{
		catalog = ButtonCatalog.load(new Gson());
	}

	private static ButtonCatalog.Button find(List<ButtonCatalog.Section> sections, String label)
	{
		for (ButtonCatalog.Section section : sections)
		{
			for (ButtonCatalog.Button button : section.getButtons())
			{
				if (button.getLabel().equals(label))
				{
					return button;
				}
			}
		}
		return null;
	}

	@Test
	public void hasTheServerPanelsSectionsInOrder()
	{
		List<String> titles = new ArrayList<>();
		for (ButtonCatalog.Section section : catalog.getSections())
		{
			titles.add(section.getTitle());
		}
		assertEquals(Arrays.asList("Echo bosses", "Echo items", "Character", "Relics", "Masteries", "Jump to"), titles);
		assertEquals(5, catalog.getLeague());
	}

	@Test
	public void everyCommandIsSendableChat()
	{
		for (ButtonCatalog.Section section : catalog.getSections())
		{
			for (ButtonCatalog.Button button : section.getButtons())
			{
				assertFalse(button.getLabel(), button.getCommands().isEmpty());
				for (String command : button.getCommands())
				{
					assertNotNull(button.getLabel() + ": " + command, ChatCommands.toChatText(command));
					assertFalse("commands are stored without ::", command.startsWith("::"));
				}
			}
		}
	}

	@Test
	public void buttonsSendTheServerPanelsCommands()
	{
		List<ButtonCatalog.Section> all = catalog.getSections();
		assertEquals(Arrays.asList("echo cerberus"), find(all, "Go: Cerberus").getCommands());
		assertEquals(Arrays.asList("master"), find(all, "Max stats").getCommands());
		assertEquals(Arrays.asList("leagueunlock"), find(all, "League unlock: points for every relic tier, every area").getCommands());
		assertEquals(Arrays.asList("areas all"), find(all, "Unlock all areas").getCommands());
		assertEquals(Arrays.asList("allrelics"), find(all, "ALL relics active + every relic item spawned").getCommands());
		assertEquals(Arrays.asList("allrelics off"), find(all, "All relics off: back to my own picks").getCommands());
		assertEquals(Arrays.asList("relic reset"), find(all, "Reset relics: every tier can be chosen again").getCommands());
		assertEquals(Arrays.asList("mastery magic 6"), find(all, "Magic tier 6").getCommands());
		assertEquals(Arrays.asList("echo items"), find(all, "Give all Echo items").getCommands());
		// A jump sends two commands, in order.
		assertEquals(Arrays.asList("fightcavewave 63", "tele 2438 5168 0"),
			find(all, "Fight Caves: next run starts at wave 63, go to the entrance").getCommands());
		assertEquals(Arrays.asList("infernowave 69", "tele 2495 5111 0"),
			find(all, "Inferno: next run starts at wave 69, go to the entrance").getCommands());
	}

	@Test
	public void searchMatchesEveryWordAcrossLabelTermsCommandsAndSection()
	{
		List<ButtonCatalog.Section> tier3 = catalog.filter("relic t3");
		assertEquals(1, tier3.size());
		assertEquals("Relics", tier3.get(0).getTitle());
		assertEquals(3, tier3.get(0).getButtons().size());
		assertNotNull(find(tier3, "Tier 3: Bank Heist"));

		List<ButtonCatalog.Section> jad = catalog.filter("JAD");
		assertEquals(1, jad.size());
		assertEquals(1, jad.get(0).getButtons().size());

		// By the command it sends.
		assertNotNull(find(catalog.filter("::infernowave"), "Inferno: next run starts at wave 69, go to the entrance"));
		// A section title matches its rows.
		assertEquals(29, catalog.filter("masteries").get(0).getButtons().size());

		assertTrue(catalog.filter("no such button anywhere").isEmpty());
		assertEquals(catalog.getSections(), catalog.filter("  "));
		assertEquals(catalog.getSections(), catalog.filter(null));
	}

	@Test
	public void dropsRowsWithoutCommandsAndEmptySections() throws Exception
	{
		String json = "{\"league\":5,\"sections\":["
			+ "{\"title\":\"A\",\"buttons\":[{\"label\":\"ok\",\"commands\":[\"master\"]},{\"label\":\"none\",\"commands\":[]}]},"
			+ "{\"title\":\"Empty\",\"buttons\":[]}]}";
		ButtonCatalog small = ButtonCatalog.read(new Gson(), new StringReader(json));
		assertEquals(1, small.getSections().size());
		assertEquals(1, small.getSections().get(0).getButtons().size());
	}
}
