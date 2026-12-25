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

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the REA MCP server command. REA stays the agent and is reached
 * through this MCP process.
 */
public class ReaMcpLocator {

	public List<String> command() throws McpException {
		String override = System.getenv("GHIDREA_REA_MCP");
		if (override != null && !override.isBlank()) {
			return split(override);
		}
		if (isOnPath("rea")) {
			return List.of("rea", "mcp");
		}
		if (isOnPath("rea-agents")) {
			return List.of("rea-agents", "mcp");
		}
		if (isOnPath("npx")) {
			return List.of("npx", "-y", "rea-agents", "mcp");
		}
		throw new McpException(
			"REA MCP server is missing. Install REA (rea-agents) or set GHIDREA_REA_MCP.");
	}

	private static boolean isOnPath(String name) {
		String path = System.getenv("PATH");
		if (path == null) {
			return false;
		}
		for (String dir : path.split(File.pathSeparator)) {
			File candidate = new File(dir, name);
			if (candidate.isFile() && candidate.canExecute()) {
				return true;
			}
		}
		return false;
	}

	static List<String> split(String command) {
		List<String> parts = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < command.length(); i++) {
			char c = command.charAt(i);
			if (c == '"') {
				quoted = !quoted;
			}
			else if (Character.isWhitespace(c) && !quoted) {
				if (current.length() > 0) {
					parts.add(current.toString());
					current.setLength(0);
				}
			}
			else {
				current.append(c);
			}
		}
		if (current.length() > 0) {
			parts.add(current.toString());
		}
		return parts;
	}
}
