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

import java.io.IOException;
import java.util.List;

/**
 * Starts the REA MCP server as a child process.
 */
public class ProcessMcpConnector implements McpConnector {

	private final ReaMcpLocator locator;

	public ProcessMcpConnector() {
		this(new ReaMcpLocator());
	}

	public ProcessMcpConnector(ReaMcpLocator locator) {
		this.locator = locator;
	}

	@Override
	public McpTransport connect() throws McpException {
		List<String> command = locator.command();
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(false);
		try {
			Process process = builder.start();
			return new StdioMcpTransport(process);
		}
		catch (IOException e) {
			throw new McpException("REA MCP server failed to start: " + e.getMessage(), e);
		}
	}
}
