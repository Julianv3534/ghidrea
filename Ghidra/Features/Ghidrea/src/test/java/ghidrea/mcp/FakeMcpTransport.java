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

import com.google.gson.JsonObject;

public class FakeMcpTransport implements McpTransport {

	public boolean initialized;
	public boolean closed;
	public boolean failInitialize;

	@Override
	public JsonObject request(String method, JsonObject params) throws McpException {
		if ("initialize".equals(method)) {
			if (failInitialize) {
				throw new McpException("initialize failed");
			}
			initialized = true;
			JsonObject result = new JsonObject();
			result.addProperty("protocolVersion", "2024-11-05");
			return result;
		}
		if ("tools/list".equals(method)) {
			JsonObject result = new JsonObject();
			result.add("tools", new com.google.gson.JsonArray());
			return result;
		}
		if ("tools/call".equals(method)) {
			JsonObject result = new JsonObject();
			result.addProperty("isError", false);
			return result;
		}
		return new JsonObject();
	}

	@Override
	public void notify(String method, JsonObject params) {
		// Session notifications need no reply.
	}

	@Override
	public void close() {
		closed = true;
	}
}
