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
package ghidrea.tools;

import com.google.gson.JsonObject;

/**
 * Result of one REA MCP tool call against the open program.
 */
public final class ToolResult {

	private final boolean success;
	private final boolean analysisChanged;
	private final String message;
	private final JsonObject payload;

	private ToolResult(boolean success, boolean analysisChanged, String message, JsonObject payload) {
		this.success = success;
		this.analysisChanged = analysisChanged;
		this.message = message;
		this.payload = payload;
	}

	public static ToolResult ok(String message, JsonObject payload) {
		return new ToolResult(true, false, message, payload);
	}

	public static ToolResult annotated(String message, JsonObject payload) {
		return new ToolResult(true, true, message, payload);
	}

	public static ToolResult fail(String message) {
		return new ToolResult(false, false, message, new JsonObject());
	}

	public boolean isSuccess() {
		return success;
	}

	public boolean isAnalysisChanged() {
		return analysisChanged;
	}

	public String getMessage() {
		return message;
	}

	public JsonObject getPayload() {
		return payload;
	}
}
