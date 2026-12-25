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
package ghidrea.bridge;

import com.google.gson.JsonObject;

import ghidrea.mcp.McpConnector;
import ghidrea.mcp.McpException;
import ghidrea.mcp.McpTransport;
import ghidrea.tools.OpenProgramTools;
import ghidrea.tools.ToolResult;
import ghidra.program.model.listing.Program;

/**
 * Connects the panel's REA session to the REA MCP server. The agent uses
 * this bridge to call REA MCP tools. Program tools read and annotate the
 * program open in Ghidrea. Stock REA MCP launches a separate headless
 * Ghidra, so those program tools run against the live open program after
 * the REA MCP connection succeeds.
 */
public class SessionMcpBridge implements AutoCloseable {

	private final McpConnector connector;
	private final OpenProgramTools tools;
	private McpTransport transport;
	private Program boundProgram;

	public SessionMcpBridge(McpConnector connector) {
		this(connector, new OpenProgramTools());
	}

	public SessionMcpBridge(McpConnector connector, OpenProgramTools tools) {
		this.connector = connector;
		this.tools = tools;
	}

	public synchronized void connect(Program program) throws McpException {
		close();
		if (program == null) {
			throw new McpException("No program is open.");
		}
		transport = connector.connect();
		JsonObject params = new JsonObject();
		params.addProperty("protocolVersion", "2024-11-05");
		params.add("capabilities", new JsonObject());
		JsonObject clientInfo = new JsonObject();
		clientInfo.addProperty("name", "ghidrea");
		clientInfo.addProperty("version", "0.1.0");
		params.add("clientInfo", clientInfo);
		transport.request("initialize", params);
		transport.notify("notifications/initialized", new JsonObject());
		transport.request("tools/list", new JsonObject());
		boundProgram = program;
	}

	public synchronized boolean isConnected() {
		return transport != null && boundProgram != null;
	}

	public synchronized Program getBoundProgram() {
		return boundProgram;
	}

	public synchronized ToolResult callTool(String name, JsonObject arguments) {
		if (transport == null) {
			return ToolResult.fail("REA MCP is not connected.");
		}
		if (boundProgram == null) {
			return ToolResult.fail("No program is open.");
		}
		if (tools.isProgramTool(name)) {
			return tools.call(boundProgram, name, arguments);
		}
		try {
			JsonObject params = new JsonObject();
			params.addProperty("name", name);
			params.add("arguments", arguments == null ? new JsonObject() : arguments);
			JsonObject result = transport.request("tools/call", params);
			if (result.has("isError") && result.get("isError").getAsBoolean()) {
				return ToolResult.fail("REA MCP tool " + name + " failed: " + result);
			}
			return ToolResult.ok("REA MCP tool " + name + " succeeded.", result);
		}
		catch (McpException e) {
			return ToolResult.fail("REA MCP tool " + name + " failed: " + e.getMessage());
		}
	}

	public synchronized void unbindProgram() {
		boundProgram = null;
	}

	@Override
	public synchronized void close() {
		boundProgram = null;
		if (transport != null) {
			transport.close();
			transport = null;
		}
	}
}
