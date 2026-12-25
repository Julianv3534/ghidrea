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
package ghidrea.session;

import ghidrea.agent.ReaSessionAgent;
import ghidrea.bridge.SessionMcpBridge;
import ghidrea.mcp.McpConnector;
import ghidrea.mcp.McpException;
import ghidra.program.model.listing.Program;

/**
 * Runs one REA agent session at a time. The session is bound to the program
 * that is current when the session starts.
 */
public class ReaSessionController {

	private final McpConnector connector;
	private final SessionListener listener;
	private final Object lock = new Object();
	private Program currentProgram;
	private Program boundProgram;
	private SessionMcpBridge bridge;
	private ReaSessionAgent agent;
	private SessionState state = SessionState.NO_PROGRAM;
	private boolean sessionRunning;
	private String lastPrompt = "";
	private boolean lastFailureWasTool;

	public ReaSessionController(McpConnector connector, SessionListener listener) {
		this.connector = connector;
		this.listener = listener;
		publish(SessionState.NO_PROGRAM, "No program is open.");
	}

	public SessionState getState() {
		synchronized (lock) {
			return state;
		}
	}

	public boolean isSessionRunning() {
		synchronized (lock) {
			return sessionRunning;
		}
	}

	public void programOpened(Program program) {
		synchronized (lock) {
			currentProgram = program;
			if (!sessionRunning && state != SessionState.FAILED) {
				publish(SessionState.IDLE, "Program open: " + program.getName() + ".");
			}
			else if (!sessionRunning) {
				publish(state == SessionState.FAILED ? SessionState.FAILED : SessionState.IDLE,
					state == SessionState.FAILED ? statusForFailed()
							: "Program open: " + program.getName() + ".");
			}
		}
	}

	public void programClosed(Program program) {
		synchronized (lock) {
			if (currentProgram == program) {
				currentProgram = null;
			}
			if (sessionRunning && boundProgram == program) {
				stopSession("No program is open.");
				publish(SessionState.NO_PROGRAM, "No program is open.");
				return;
			}
			if (!sessionRunning && currentProgram == null) {
				publish(SessionState.NO_PROGRAM, "No program is open.");
			}
		}
	}

	public void startSession(String prompt) {
		Program program;
		String sessionPrompt;
		synchronized (lock) {
			if (sessionRunning) {
				listener.onTranscript(
					"A session is already running. Ghidrea runs one REA session at a time.");
				return;
			}
			if (currentProgram == null) {
				publish(SessionState.NO_PROGRAM, "No program is open.");
				listener.onTranscript("No program is open. Open a binary before starting a session.");
				return;
			}

			lastPrompt = prompt == null ? "" : prompt;
			sessionPrompt = lastPrompt;
			lastFailureWasTool = false;
			sessionRunning = true;
			boundProgram = currentProgram;
			program = boundProgram;
			publish(SessionState.CONNECTING, "Connecting to the REA MCP server.");
			bridge = new SessionMcpBridge(connector);
		}

		SessionMcpBridge activeBridge;
		synchronized (lock) {
			activeBridge = bridge;
		}

		try {
			activeBridge.connect(program);
		}
		catch (McpException e) {
			synchronized (lock) {
				sessionRunning = false;
				closeBridge();
				publish(SessionState.FAILED, "REA MCP unavailable: " + e.getMessage());
				listener.onTranscript("REA MCP unavailable: " + e.getMessage());
			}
			return;
		}

		synchronized (lock) {
			if (!sessionRunning || boundProgram != program) {
				closeBridge();
				return;
			}
			publish(SessionState.RUNNING, "REA session running on " + program.getName() + ".");
			agent = new ReaSessionAgent(activeBridge);
		}

		boolean ok = agent.run(program, sessionPrompt, listener);
		synchronized (lock) {
			if (!sessionRunning) {
				return;
			}
			if (!ok) {
				lastFailureWasTool = true;
				sessionRunning = false;
				publish(SessionState.FAILED,
					"Tool call failed. Analysis was not presented as changed.");
				return;
			}
			sessionRunning = false;
			publish(SessionState.IDLE, "REA session finished.");
			closeBridge();
		}
	}

	public void retry(String prompt) {
		boolean retryTool;
		synchronized (lock) {
			if (sessionRunning) {
				listener.onTranscript("A session is already running.");
				return;
			}
			retryTool = lastFailureWasTool && agent != null && bridge != null &&
				bridge.isConnected() && boundProgram != null && boundProgram == currentProgram;
			if (retryTool) {
				sessionRunning = true;
				publish(SessionState.RUNNING, "Retrying the failed tool call.");
			}
		}
		if (retryTool) {
			boolean ok = agent.retryLastFailedTool(listener);
			synchronized (lock) {
				sessionRunning = false;
				if (!ok) {
					publish(SessionState.FAILED,
						"Tool call failed. Analysis was not presented as changed.");
					return;
				}
				publish(SessionState.IDLE, "REA session finished.");
				closeBridge();
			}
			return;
		}
		startSession(prompt == null || prompt.isBlank() ? lastPrompt : prompt);
	}

	public void dispose() {
		synchronized (lock) {
			stopSession(null);
		}
	}

	private void stopSession(String message) {
		sessionRunning = false;
		boundProgram = null;
		agent = null;
		closeBridge();
		if (message != null) {
			listener.onTranscript(message);
		}
	}

	private void closeBridge() {
		if (bridge != null) {
			bridge.close();
			bridge = null;
		}
	}

	private void publish(SessionState newState, String message) {
		state = newState;
		listener.onStateChanged(newState, message);
	}

	private String statusForFailed() {
		return "Session failed. Retry from the panel.";
	}
}
