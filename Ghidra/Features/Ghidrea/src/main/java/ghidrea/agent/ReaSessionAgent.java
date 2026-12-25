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
package ghidrea.agent;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import ghidrea.bridge.SessionMcpBridge;
import ghidrea.session.SessionListener;
import ghidrea.tools.OpenProgramTools;
import ghidrea.tools.ToolResult;
import ghidra.program.model.listing.Program;

/**
 * One REA agent session. It calls REA MCP tools through the bridge and
 * reports replies and analysis changes to the panel.
 */
public class ReaSessionAgent {

	private final SessionMcpBridge bridge;
	private String lastFailedTool;
	private JsonObject lastFailedArguments;

	public ReaSessionAgent(SessionMcpBridge bridge) {
		this.bridge = bridge;
	}

	public boolean run(Program program, String prompt, SessionListener listener) {
		listener.onTranscript("REA session started for " + program.getName() + ".");
		if (!call(OpenProgramTools.OPEN_BINARY, openArgs(program), listener)) {
			return false;
		}
		if (!call(OpenProgramTools.BINARY_OVERVIEW, new JsonObject(), listener)) {
			return false;
		}
		ToolResult listed = callForResult(OpenProgramTools.LIST_PROCEDURES, new JsonObject(),
			listener);
		if (listed == null || !listed.isSuccess()) {
			return false;
		}

		String request = prompt == null ? "" : prompt.trim();
		if (request.isEmpty()) {
			request = "Inspect this program and annotate the first function.";
		}
		listener.onTranscript("Agent: " + request);

		JsonObject annotateArgs = annotateArguments(request, listed.getPayload());
		ToolResult annotated = callForResult(OpenProgramTools.ANNOTATE_NATIVE_FUNCTION, annotateArgs,
			listener);
		if (annotated == null || !annotated.isSuccess()) {
			return false;
		}
		listener.onTranscript("Agent: annotation is visible on the open program.");
		return true;
	}

	public boolean retryLastFailedTool(SessionListener listener) {
		if (lastFailedTool == null) {
			listener.onTranscript("There is no failed tool call to retry.");
			return false;
		}
		listener.onTranscript("Retrying tool call " + lastFailedTool + ".");
		ToolResult result = callForResult(lastFailedTool, lastFailedArguments, listener);
		return result != null && result.isSuccess();
	}

	private boolean call(String name, JsonObject arguments, SessionListener listener) {
		ToolResult result = callForResult(name, arguments, listener);
		return result != null && result.isSuccess();
	}

	private ToolResult callForResult(String name, JsonObject arguments, SessionListener listener) {
		listener.onTranscript("Tool call: " + name);
		ToolResult result = bridge.callTool(name, arguments);
		if (!result.isSuccess()) {
			lastFailedTool = name;
			lastFailedArguments = arguments;
			listener.onTranscript("Tool failed: " + result.getMessage());
			return result;
		}
		lastFailedTool = null;
		lastFailedArguments = null;
		listener.onTranscript(result.getMessage());
		if (result.isAnalysisChanged()) {
			listener.onAnnotation(result.getMessage());
		}
		return result;
	}

	private JsonObject openArgs(Program program) {
		JsonObject args = new JsonObject();
		String path = program.getExecutablePath();
		args.addProperty("path", path == null ? program.getName() : path);
		return args;
	}

	private JsonObject annotateArguments(String request, JsonObject listed) {
		JsonObject args = new JsonObject();
		String address = firstProcedureAddress(listed);
		if (address != null) {
			args.addProperty("address", address);
			args.addProperty("procedure", address);
		}

		String lower = request.toLowerCase();
		if (lower.startsWith("rename ") && request.contains(" to ")) {
			int to = lower.indexOf(" to ");
			String target = request.substring(7, to).trim();
			String newName = request.substring(to + 4).trim();
			if (looksLikeAddress(target)) {
				args.addProperty("address", target);
				args.addProperty("procedure", target);
			}
			else if (!target.isEmpty()) {
				args.addProperty("function", target);
				args.addProperty("procedure", target);
			}
			args.addProperty("name", newName);
			return args;
		}
		if (lower.startsWith("comment ")) {
			String rest = request.substring(8).trim();
			int space = rest.indexOf(' ');
			if (space > 0 && looksLikeAddress(rest.substring(0, space))) {
				args.addProperty("address", rest.substring(0, space));
				args.addProperty("procedure", rest.substring(0, space));
				args.addProperty("comment", rest.substring(space + 1).trim());
			}
			else {
				args.addProperty("comment", rest);
			}
			return args;
		}

		args.addProperty("comment", "REA: " + request);
		return args;
	}

	private static String firstProcedureAddress(JsonObject listed) {
		if (listed == null || !listed.has("procedures")) {
			return null;
		}
		JsonArray procedures = listed.getAsJsonArray("procedures");
		if (procedures.size() == 0) {
			return null;
		}
		JsonObject first = procedures.get(0).getAsJsonObject();
		return first.has("address") ? first.get("address").getAsString() : null;
	}

	private static boolean looksLikeAddress(String value) {
		return value.startsWith("0x") || value.matches("[0-9a-fA-F:]+");
	}
}
