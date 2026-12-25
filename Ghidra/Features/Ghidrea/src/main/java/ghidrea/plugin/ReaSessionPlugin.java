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

import ghidrea.mcp.ProcessMcpConnector;
import ghidrea.session.ReaSessionController;
import ghidra.app.CorePluginPackage;
import ghidra.app.plugin.PluginCategoryNames;
import ghidra.app.plugin.ProgramPlugin;
import ghidra.framework.plugintool.PluginInfo;
import ghidra.framework.plugintool.PluginTool;
import ghidra.framework.plugintool.util.PluginStatus;
import ghidra.program.model.listing.Program;

//@formatter:off
@PluginInfo(
	status = PluginStatus.RELEASED,
	packageName = CorePluginPackage.NAME,
	category = PluginCategoryNames.COMMON,
	shortDescription = "REA Session",
	description = "Starts and shows one REA agent session against the program open in Ghidrea."
)
//@formatter:on
public class ReaSessionPlugin extends ProgramPlugin {

	private ReaSessionProvider provider;
	private ReaSessionController controller;

	public ReaSessionPlugin(PluginTool tool) {
		super(tool);
	}

	@Override
	protected void init() {
		super.init();
		provider = new ReaSessionProvider(tool, this);
		controller = new ReaSessionController(new ProcessMcpConnector(), provider);
		if (currentProgram != null) {
			controller.programOpened(currentProgram);
		}
		provider.setVisible(true);
	}

	@Override
	protected void programOpened(Program program) {
		if (controller != null) {
			controller.programOpened(program);
		}
	}

	@Override
	protected void programClosed(Program program) {
		if (controller != null) {
			controller.programClosed(program);
		}
	}

	@Override
	protected void programActivated(Program program) {
		if (controller != null && program != null) {
			controller.programOpened(program);
		}
	}

	void startSession(String prompt) {
		Thread worker = new Thread(() -> controller.startSession(prompt), "ghidrea-rea-session");
		worker.setDaemon(true);
		worker.start();
	}

	void retry(String prompt) {
		Thread worker = new Thread(() -> controller.retry(prompt), "ghidrea-rea-retry");
		worker.setDaemon(true);
		worker.start();
	}

	@Override
	protected void dispose() {
		if (controller != null) {
			controller.dispose();
		}
		if (provider != null) {
			provider.removeFromTool();
		}
		super.dispose();
	}
}
