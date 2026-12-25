/* ###
 * IP: GHIDRA
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ghidrea modification: this file is part of the REA update added to the
 * copied Ghidra base.
 */
package ghidrea.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public class ProcessMcpConnectorTest {

	@Test
	public void testConnectsToInstalledReaMcpAndListsTools() throws Exception {
		ReaMcpLocator locator = new ReaMcpLocator();
		boolean available;
		try {
			locator.command();
			available = true;
		}
		catch (McpException e) {
			available = false;
		}
		assumeTrue("REA MCP is not installed on this machine.", available);

		ProcessMcpConnector connector = new ProcessMcpConnector(locator);
		try (McpTransport transport = connector.connect()) {
			JsonObject params = new JsonObject();
			params.addProperty("protocolVersion", "2024-11-05");
			params.add("capabilities", new JsonObject());
			JsonObject clientInfo = new JsonObject();
			clientInfo.addProperty("name", "ghidrea");
			clientInfo.addProperty("version", "0.1.0");
			params.add("clientInfo", clientInfo);

			JsonObject initialized = transport.request("initialize", params);
			assertEquals("rea", initialized.getAsJsonObject("serverInfo").get("name").getAsString());
			transport.notify("notifications/initialized", new JsonObject());

			JsonObject listed = transport.request("tools/list", new JsonObject());
			JsonArray tools = listed.getAsJsonArray("tools");
			assertTrue(tools.size() > 0);
			assertTrue(hasTool(tools, "annotate_native_function"));
			assertTrue(hasTool(tools, "list_procedures"));
		}
	}

	private static boolean hasTool(JsonArray tools, String name) {
		for (int i = 0; i < tools.size(); i++) {
			if (name.equals(tools.get(i).getAsJsonObject().get("name").getAsString())) {
				return true;
			}
		}
		return false;
	}
}
