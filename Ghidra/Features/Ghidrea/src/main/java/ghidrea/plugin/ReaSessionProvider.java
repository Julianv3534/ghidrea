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
package ghidrea.plugin;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import docking.WindowPosition;
import ghidrea.session.SessionListener;
import ghidrea.session.SessionState;
import ghidra.framework.plugintool.ComponentProviderAdapter;
import ghidra.framework.plugintool.PluginTool;
import ghidra.util.Swing;

/**
 * Agent session panel. It starts and shows one REA session. It displays
 * replies, analysis changes, and errors. It does not read or annotate the
 * open program.
 */
public class ReaSessionProvider extends ComponentProviderAdapter implements SessionListener {

	private final ReaSessionPlugin plugin;
	private final JPanel mainPanel;
	private final JLabel statusLabel;
	private final JTextArea transcript;
	private final JTextField promptField;
	private final JButton startButton;
	private final JButton sendButton;
	private final JButton retryButton;

	public ReaSessionProvider(PluginTool tool, ReaSessionPlugin plugin) {
		super(tool, "REA Session", plugin.getName());
		this.plugin = plugin;
		setWindowMenuGroup("REA");
		setDefaultWindowPosition(WindowPosition.RIGHT);
		setTitle("REA Session");

		statusLabel = new JLabel("No program is open.");
		transcript = new JTextArea(28, 48);
		transcript.setEditable(false);
		transcript.setLineWrap(true);
		transcript.setWrapStyleWord(true);
		promptField = new JTextField();
		startButton = new JButton("Start session");
		sendButton = new JButton("Send");
		retryButton = new JButton("Retry");

		startButton.addActionListener(e -> plugin.startSession(promptField.getText()));
		sendButton.addActionListener(e -> plugin.startSession(promptField.getText()));
		retryButton.addActionListener(e -> plugin.retry(promptField.getText()));

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
		buttons.add(startButton);
		buttons.add(sendButton);
		buttons.add(retryButton);

		JPanel south = new JPanel(new BorderLayout());
		south.add(promptField, BorderLayout.CENTER);
		south.add(buttons, BorderLayout.SOUTH);

		mainPanel = new JPanel(new BorderLayout());
		mainPanel.add(statusLabel, BorderLayout.NORTH);
		mainPanel.add(new JScrollPane(transcript), BorderLayout.CENTER);
		mainPanel.add(south, BorderLayout.SOUTH);
		mainPanel.setPreferredSize(new Dimension(520, 640));

		applyState(SessionState.NO_PROGRAM);
		addToTool();
	}

	@Override
	public JPanel getComponent() {
		return mainPanel;
	}

	@Override
	public void onStateChanged(SessionState state, String statusMessage) {
		Swing.runIfSwingOrRunLater(() -> {
			statusLabel.setText(statusMessage);
			applyState(state);
		});
	}

	@Override
	public void onTranscript(String line) {
		Swing.runIfSwingOrRunLater(() -> {
			transcript.append(line);
			transcript.append("\n");
		});
	}

	@Override
	public void onAnnotation(String description) {
		onTranscript("Analysis change: " + description);
	}

	String getStatusText() {
		return statusLabel.getText();
	}

	String getTranscriptText() {
		return transcript.getText();
	}

	private void applyState(SessionState state) {
		boolean running = state == SessionState.CONNECTING || state == SessionState.RUNNING;
		boolean noProgram = state == SessionState.NO_PROGRAM;
		startButton.setEnabled(!running && !noProgram);
		sendButton.setEnabled(!running && !noProgram);
		retryButton.setEnabled(state == SessionState.FAILED);
	}
}
