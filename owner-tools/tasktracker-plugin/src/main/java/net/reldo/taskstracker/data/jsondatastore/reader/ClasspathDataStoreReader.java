package net.reldo.taskstracker.data.jsondatastore.reader;

import java.io.FileNotFoundException;
import java.io.InputStream;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * tsps build: reads the task data from the plugin's own jar instead of the public GitHub store.
 * The files are under {@link #STORE} in the store's layout (manifest.json, task-types.json,
 * filters.json, tasks/NAME.min.json, premade-routes/), written by tools/generate-store.js from
 * the tsps server's league task catalog, so the list is the server's and nothing is downloaded.
 */
@Singleton
@Slf4j
public class ClasspathDataStoreReader implements DataStoreReader
{
	public static final String STORE = "/net/reldo/taskstracker/store";

	@Override
	public InputStream readManifestData() throws Exception
	{
		return open("manifest.json");
	}

	@Override
	public InputStream readTaskTypes(String taskTypeFilename) throws Exception
	{
		return open(taskTypeFilename);
	}

	@Override
	public InputStream readTasks(String jsonFilename) throws Exception
	{
		return open("tasks/" + jsonFilename + ".min.json");
	}

	@Override
	public InputStream readFilterConfigs(String filterFilename) throws Exception
	{
		return open(filterFilename);
	}

	@Override
	public InputStream readPremadeRouteManifest() throws Exception
	{
		return open("premade-routes/manifest.json");
	}

	@Override
	public InputStream readPremadeRoute(String filename) throws Exception
	{
		return open("premade-routes/" + filename + ".json");
	}

	private static InputStream open(String name) throws FileNotFoundException
	{
		String path = STORE + "/" + name;
		InputStream stream = ClasspathDataStoreReader.class.getResourceAsStream(path);
		if (stream == null)
		{
			log.error("bundled task data {} is missing", path);
			throw new FileNotFoundException(path);
		}
		return stream;
	}
}
