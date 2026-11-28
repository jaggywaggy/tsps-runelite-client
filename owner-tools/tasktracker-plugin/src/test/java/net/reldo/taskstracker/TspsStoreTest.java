package net.reldo.taskstracker;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.reldo.taskstracker.data.jsondatastore.FilterDataClient;
import net.reldo.taskstracker.data.jsondatastore.ManifestClient;
import net.reldo.taskstracker.data.jsondatastore.TaskDataClient;
import net.reldo.taskstracker.data.jsondatastore.reader.ClasspathDataStoreReader;
import net.reldo.taskstracker.data.jsondatastore.types.FilterConfig;
import net.reldo.taskstracker.data.jsondatastore.types.TaskDefinition;
import net.reldo.taskstracker.data.jsondatastore.types.TaskSourceType;
import net.reldo.taskstracker.data.jsondatastore.types.TaskTypeDefinition;
import net.reldo.taskstracker.data.task.ITask;
import net.reldo.taskstracker.data.task.ITaskType;
import net.reldo.taskstracker.data.task.TaskFromDbRow;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/**
 * tsps build: the bundled task data (tools/generate-store.js) loads through the plugin's own
 * readers, and the plugin's completion check reads a task as complete from the varps the tsps
 * server sends for it. The server's side is recomputed here the way
 * server/plugins/modes/leaguetasks/Complete.LeagueTasks.js does (bitsOf: varp slot index / 32,
 * bit index % 32 over league-task-list.json's completionVarps), from the server's own files when
 * they are on this PC (-Dtsps.dir, default X:\Development\tsps).
 */
public class TspsStoreTest
{
	private static final String TYPE = "LEAGUE_5";
	private static final int LEAGUE = 5;

	private TaskDataClient taskDataClient;
	private ITaskType taskType;
	private List<TaskDefinition> definitions;

	@Before
	public void load() throws Exception
	{
		Gson gson = new Gson();
		ClasspathDataStoreReader reader = new ClasspathDataStoreReader();
		ManifestClient manifestClient = new ManifestClient();
		set(manifestClient, "gson", gson);
		set(manifestClient, "dataStoreReader", reader);
		taskDataClient = new TaskDataClient();
		set(taskDataClient, "manifestClient", manifestClient);
		set(taskDataClient, "gson", gson);
		set(taskDataClient, "dataStoreReader", reader);

		HashMap<String, ITaskType> types = taskDataClient.getTaskTypes();
		taskType = types.get(TYPE);
		assertNotNull("the bundled store has " + TYPE, taskType);
		definitions = taskDataClient.getTaskDefinitions(TYPE);

		FilterDataClient filterDataClient = new FilterDataClient();
		set(filterDataClient, "manifestClient", manifestClient);
		set(filterDataClient, "gson", gson);
		set(filterDataClient, "dataStoreReader", reader);
		HashMap<String, FilterConfig> filters = filterDataClient.getFilterConfigs();
		for (FilterConfig filter : taskType.getFilters())
		{
			if (filter.getValueType().name().equals("GLOBAL"))
			{
				assertNotNull("global filter " + filter.getConfigKey(), filters.get(filter.getConfigKey()));
			}
		}
	}

	@Test
	public void theTaskTypeIsTheServersList()
	{
		TaskTypeDefinition definition = taskType.getTaskTypeDefinition();
		assertEquals(TaskSourceType.DBROW, definition.getTaskSourceType());
		assertEquals("the default task type is the bundled one", TYPE, defaultTaskType());
		// Script 9470's varps: 2616-2631, 2808-2835, 3339-3342, 4036-4049.
		List<Integer> varps = taskType.getTaskVarps();
		assertEquals(62, varps.size());
		assertEquals(2616, (int) varps.get(0));
		assertEquals(2631, (int) varps.get(15));
		assertEquals(2808, (int) varps.get(16));
		assertEquals(3339, (int) varps.get(44));
		assertEquals(4036, (int) varps.get(48));
		assertEquals(4049, (int) varps.get(61));
		assertEquals(0, (int) taskType.getStringParamMap().get("name"));
		assertEquals(1, (int) taskType.getStringParamMap().get("description"));
		assertEquals(32, (int) taskType.getIntParamMap().get("tier"));
		assertEquals(35, (int) taskType.getIntParamMap().get("category"));
		assertEquals(36, (int) taskType.getIntParamMap().get("area"));
		assertEquals(2671, (int) definition.getIntEnumMap().get("tierPoints"));
	}

	@Test
	public void everyTaskHasItsOwnRowAndBit()
	{
		assertEquals(1589, definitions.size());
		Set<Integer> rows = new HashSet<>();
		Set<Integer> bits = new HashSet<>();
		for (TaskDefinition definition : definitions)
		{
			assertEquals(300000 + LEAGUE * 10000 + definition.getSortId(), (int) definition.getDbRowId());
			assertTrue(rows.add(definition.getDbRowId()));
			assertTrue(bits.add(definition.getSortId()));
			assertTrue(definition.getSortId() < taskType.getTaskVarps().size() * 32);
		}
	}

	@Test
	public void theServersVarpsDecodeAsComplete() throws Exception
	{
		List<TaskFromDbRow> tasks = definitions.stream().map(d -> new TaskFromDbRow(taskType, d)).collect(Collectors.toList());
		// Tasks at the edges of the varp runs, and the sign bit (bit 31).
		int[] done = {0, 31, 32, 511, 512, 1407, 1408, 1535, 1536, 1588};
		Map<Integer, Integer> varps = serverVarps(done);
		assertEquals(Integer.MIN_VALUE | 1, (int) varps.get(2616));

		TasksTrackerPlugin plugin = pluginReading(varps);
		Set<Integer> expected = new HashSet<>();
		for (int index : done)
		{
			expected.add(index);
		}
		for (TaskFromDbRow task : tasks)
		{
			boolean complete = processTaskStatus(plugin, task);
			assertEquals("task at bit " + task.getSortId(), expected.contains(task.getSortId()), complete);
			assertEquals(complete, task.isCompleted());
		}

		// A task the server takes back (a reset) reads as incomplete again.
		TasksTrackerPlugin cleared = pluginReading(new HashMap<>());
		assertFalse(processTaskStatus(cleared, tasks.get(31)));
		assertFalse(tasks.get(31).isCompleted());
	}

	@Test
	public void theBundledListMatchesTheServersCatalog() throws Exception
	{
		Path data = Paths.get(System.getProperty("tsps.dir", "X:\\Development\\tsps"), "server", "plugins", "modes", "data");
		Assume.assumeTrue("the tsps server's data is on this PC", Files.isRegularFile(data.resolve("league-tasks.json")));
		Gson gson = new Gson();
		JsonObject list = read(gson, data.resolve("league-task-list.json"));
		JsonObject catalog = read(gson, data.resolve("league-tasks.json"));
		JsonArray serverTasks = catalog.getAsJsonObject("leagues").getAsJsonObject(String.valueOf(LEAGUE)).getAsJsonArray("tasks");
		assertEquals("rerun tools/generate-store.js: the server's task count changed", serverTasks.size(), definitions.size());

		// Complete.LeagueTasks.completionVarps(): the ranges, flattened in order.
		List<Integer> serverVarps = new ArrayList<>();
		for (JsonElement range : list.getAsJsonArray("completionVarps"))
		{
			for (int id = range.getAsJsonArray().get(0).getAsInt(); id <= range.getAsJsonArray().get(1).getAsInt(); id++)
			{
				serverVarps.add(id);
			}
		}
		assertEquals(serverVarps, taskType.getTaskVarps());
		int rowBase = list.get("virtualRowBase").getAsInt() + LEAGUE * 10000;

		// Known tasks, by the server's id: its index there is its bit, and its row, here.
		Map<Integer, TaskDefinition> byBit = definitions.stream().collect(Collectors.toMap(TaskDefinition::getSortId, d -> d));
		String[] known = {"achieve-your-first-level-10", "obtain-58-000-glory"};
		Set<String> found = new HashSet<>();
		for (int i = 0; i < serverTasks.size(); i++)
		{
			JsonObject task = serverTasks.get(i).getAsJsonObject();
			// Common.LeagueTasks: a task's index is its `position` where it has one, else its place.
			int index = task.has("position") ? task.get("position").getAsInt() : i;
			TaskDefinition definition = byBit.get(index);
			assertNotNull("server task " + task.get("id").getAsString() + " (bit " + index + ")", definition);
			assertEquals(rowBase + index, (int) definition.getDbRowId());
			for (String id : known)
			{
				if (id.equals(task.get("id").getAsString()))
				{
					found.add(id);
					// The server's varp and bit for it (Complete.LeagueTasks.bitsOf).
					Map<Integer, Integer> varps = new HashMap<>();
					varps.put(serverVarps.get(index / 32), 1 << (index % 32));
					TaskFromDbRow mine = new TaskFromDbRow(taskType, definition);
					assertTrue(id, processTaskStatus(pluginReading(varps), mine));
					assertTrue(mine.isCompleted());
				}
			}
		}
		assertEquals(known.length, found.size());
	}

	/** The varp values the server sends for these completed list positions (Complete.LeagueTasks.bitsOf). */
	private Map<Integer, Integer> serverVarps(int[] completedIndexes)
	{
		List<Integer> varps = taskType.getTaskVarps();
		Map<Integer, Integer> values = new HashMap<>();
		for (int index : completedIndexes)
		{
			int slot = index / 32;
			values.merge(varps.get(slot), 1 << (index % 32), (a, b) -> a | b);
		}
		return values;
	}

	/** The plugin, with a client that is on the client thread and holds these varp values. */
	private static TasksTrackerPlugin pluginReading(Map<Integer, Integer> varps) throws Exception
	{
		Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class}, (proxy, method, args) -> {
			switch (method.getName())
			{
				case "isClientThread":
					return true;
				case "getVarpValue":
					return varps.getOrDefault((Integer) args[0], 0);
				case "getLocalPlayer":
					return null;
				default:
					throw new UnsupportedOperationException(method.getName());
			}
		});
		TasksTrackerConfig config = (TasksTrackerConfig) Proxy.newProxyInstance(TasksTrackerConfig.class.getClassLoader(), new Class<?>[]{TasksTrackerConfig.class}, (proxy, method, args) -> {
			switch (method.getName())
			{
				case "untrackUponCompletion":
				case "unpinUponCompletion":
					return false;
				default:
					throw new UnsupportedOperationException(method.getName());
			}
		});
		ClientThread clientThread = new ClientThread();
		set(clientThread, "client", client);
		TasksTrackerPlugin plugin = new TasksTrackerPlugin();
		set(plugin, "client", client);
		set(plugin, "clientThread", clientThread);
		set(plugin, "config", config);
		return plugin;
	}

	/** The plugin's own completion check for one task (TasksTrackerPlugin.processTaskStatus). */
	@SuppressWarnings("unchecked")
	private static boolean processTaskStatus(TasksTrackerPlugin plugin, ITask task) throws Exception
	{
		Method method = TasksTrackerPlugin.class.getDeclaredMethod("processTaskStatus", ITask.class, boolean.class);
		method.setAccessible(true);
		CompletableFuture<Boolean> result = (CompletableFuture<Boolean>) method.invoke(plugin, task, false);
		assertTrue("ran on the calling (client) thread", result.isDone());
		return result.get();
	}

	private static String defaultTaskType()
	{
		// The interface's default method, through a proxy (InvocationHandler.invokeDefault, Java 16+;
		// by reflection because the sources compile for Java 11).
		try
		{
			Method invokeDefault = java.lang.reflect.InvocationHandler.class.getMethod("invokeDefault", Object.class, Method.class, Object[].class);
			TasksTrackerConfig config = (TasksTrackerConfig) Proxy.newProxyInstance(TasksTrackerConfig.class.getClassLoader(), new Class<?>[]{TasksTrackerConfig.class},
				(proxy, method, args) -> invokeDefault.invoke(null, proxy, method, args));
			return config.taskTypeJsonName();
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	private static JsonObject read(Gson gson, Path file) throws Exception
	{
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
		{
			return gson.fromJson(reader, JsonObject.class);
		}
	}

	private static void set(Object target, String name, Object value) throws Exception
	{
		Class<?> type = target.getClass();
		while (type != null)
		{
			try
			{
				Field field = type.getDeclaredField(name);
				field.setAccessible(true);
				field.set(target, value);
				return;
			}
			catch (NoSuchFieldException e)
			{
				type = type.getSuperclass();
			}
		}
		throw new NoSuchFieldException(name);
	}
}
