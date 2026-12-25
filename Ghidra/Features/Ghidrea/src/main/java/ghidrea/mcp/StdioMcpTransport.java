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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * MCP stdio transport: newline-delimited JSON-RPC on a child process.
 */
public class StdioMcpTransport implements McpTransport {

	private final Process process;
	private final BufferedWriter writer;
	private final BufferedReader reader;
	private final StringBuilder stderr = new StringBuilder();
	private final AtomicInteger nextId = new AtomicInteger(1);
	private final Thread stderrThread;

	public StdioMcpTransport(Process process) {
		this.process = process;
		this.writer = new BufferedWriter(
			new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
		this.reader = new BufferedReader(
			new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
		this.stderrThread = new Thread(this::drainStderr, "ghidrea-rea-mcp-stderr");
		this.stderrThread.setDaemon(true);
		this.stderrThread.start();
	}

	@Override
	public synchronized JsonObject request(String method, JsonObject params) throws McpException {
		int id = nextId.getAndIncrement();
		JsonObject message = new JsonObject();
		message.addProperty("jsonrpc", "2.0");
		message.addProperty("id", id);
		message.addProperty("method", method);
		if (params != null) {
			message.add("params", params);
		}
		write(message);
		return readResponse(id);
	}

	@Override
	public synchronized void notify(String method, JsonObject params) throws McpException {
		JsonObject message = new JsonObject();
		message.addProperty("jsonrpc", "2.0");
		message.addProperty("method", method);
		if (params != null) {
			message.add("params", params);
		}
		write(message);
	}

	@Override
	public void close() {
		try {
			writer.close();
		}
		catch (IOException ignored) {
			// Closing the MCP process is best-effort.
		}
		process.destroy();
		try {
			if (!process.waitFor(2, TimeUnit.SECONDS)) {
				process.destroyForcibly();
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			process.destroyForcibly();
		}
	}

	public String stderrText() {
		synchronized (stderr) {
			return stderr.toString();
		}
	}

	private void write(JsonObject message) throws McpException {
		try {
			writer.write(message.toString());
			writer.write('\n');
			writer.flush();
		}
		catch (IOException e) {
			throw new McpException("Failed to write to the REA MCP server: " + e.getMessage(), e);
		}
	}

	private JsonObject readResponse(int expectedId) throws McpException {
		long deadline = System.currentTimeMillis() + 30_000;
		try {
			while (System.currentTimeMillis() < deadline) {
				if (!process.isAlive() && !reader.ready()) {
					throw new McpException(unavailableMessage("REA MCP server exited."));
				}
				String line = reader.readLine();
				if (line == null) {
					throw new McpException(unavailableMessage("REA MCP server closed stdout."));
				}
				line = line.trim();
				if (line.isEmpty()) {
					continue;
				}
				JsonObject parsed = JsonParser.parseString(line).getAsJsonObject();
				if (!parsed.has("id") || parsed.get("id").isJsonNull()) {
					continue;
				}
				if (parsed.get("id").getAsInt() != expectedId) {
					continue;
				}
				if (parsed.has("error")) {
					throw new McpException("REA MCP error: " + parsed.get("error"));
				}
				if (parsed.has("result") && parsed.get("result").isJsonObject()) {
					return parsed.getAsJsonObject("result");
				}
				JsonObject wrapper = new JsonObject();
				wrapper.add("result", parsed.get("result"));
				return wrapper;
			}
		}
		catch (McpException e) {
			throw e;
		}
		catch (Exception e) {
			throw new McpException(unavailableMessage("Failed to read from the REA MCP server: " +
				e.getMessage()), e);
		}
		throw new McpException(unavailableMessage("Timed out waiting for the REA MCP server."));
	}

	private String unavailableMessage(String prefix) {
		String err = stderrText().trim();
		if (err.isEmpty()) {
			return prefix;
		}
		return prefix + " " + err;
	}

	private void drainStderr() {
		try (BufferedReader err = new BufferedReader(
			new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = err.readLine()) != null) {
				synchronized (stderr) {
					if (stderr.length() < 4000) {
						stderr.append(line).append('\n');
					}
				}
			}
		}
		catch (IOException ignored) {
			// The process ended.
		}
	}
}
