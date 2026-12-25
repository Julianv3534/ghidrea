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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import generic.test.AbstractGenericTest;
import ghidrea.mcp.FakeMcpTransport;
import ghidrea.mcp.McpException;
import ghidrea.tools.OpenProgramTools;
import ghidra.program.database.ProgramBuilder;
import ghidra.program.model.listing.CommentType;
import ghidra.program.model.listing.Function;
import ghidra.program.model.listing.Program;

public class ReaSessionControllerTest extends AbstractGenericTest {

	private ProgramBuilder builder;
	private Program program;
	private RecordingListener listener;

	@Before
	public void setUp() throws Exception {
		builder = new ProgramBuilder("session-test", ProgramBuilder._TOY);
		builder.createMemory("text", "0x1000", 0x100);
		builder.setBytes("0x1000", "00 00");
		builder.disassemble("0x1000", 2);
		builder.createEmptyFunction("entry", "0x1000", 2, null);
		program = builder.getProgram();
		listener = new RecordingListener();
	}

	@After
	public void tearDown() {
		if (builder != null) {
			builder.dispose();
		}
	}

	@Test
	public void testNoProgramDoesNotStartASession() {
		ReaSessionController controller =
			new ReaSessionController(() -> new FakeMcpTransport(), listener);
		controller.startSession("inspect");
		assertEquals(SessionState.NO_PROGRAM, controller.getState());
		assertEquals("No program is open.", listener.status);
		assertFalse(controller.isSessionRunning());
		assertTrue(listener.annotations.isEmpty());
	}

	@Test
	public void testMissingReaMcpShowsErrorAndDoesNotClaimAWorkingSession() {
		ReaSessionController controller = new ReaSessionController(() -> {
			throw new McpException("REA MCP server is missing.");
		}, listener);
		controller.programOpened(program);
		controller.startSession("inspect");
		assertEquals(SessionState.FAILED, controller.getState());
		assertTrue(listener.status.contains("REA MCP unavailable"));
		assertFalse(controller.isSessionRunning());
		assertTrue(listener.annotations.isEmpty());
	}

	@Test
	public void testSuccessfulSessionAnnotatesTheOpenProgram() {
		FakeMcpTransport transport = new FakeMcpTransport();
		ReaSessionController controller = new ReaSessionController(() -> transport, listener);
		controller.programOpened(program);
		controller.startSession("comment 0x1000 rea was here");

		assertTrue(transport.initialized);
		assertEquals(SessionState.IDLE, controller.getState());
		assertFalse(listener.annotations.isEmpty());

		Function function = program.getFunctionManager()
				.getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		assertEquals("rea was here",
			program.getListing().getCodeUnitAt(function.getEntryPoint()).getComment(CommentType.PLATE));
	}

	@Test
	public void testFailedToolCallDoesNotPresentAnalysisAsChanged() {
		Program emptyBuilderProgram;
		ProgramBuilder empty = null;
		try {
			empty = new ProgramBuilder("empty-test", ProgramBuilder._TOY);
			empty.createMemory("text", "0x1000", 0x20);
			emptyBuilderProgram = empty.getProgram();

			ReaSessionController controller =
				new ReaSessionController(() -> new FakeMcpTransport(), listener);
			controller.programOpened(emptyBuilderProgram);
			controller.startSession("inspect");

			assertEquals(SessionState.FAILED, controller.getState());
			assertTrue(listener.annotations.isEmpty());
			assertTrue(listener.joinedTranscript().contains("Tool failed"));
			assertEquals(0, emptyBuilderProgram.getFunctionManager().getFunctionCount());
		}
		catch (Exception e) {
			throw new AssertionError(e);
		}
		finally {
			if (empty != null) {
				empty.dispose();
			}
		}
	}

	@Test
	public void testClosedBoundProgramStopsTheSession() {
		ReaSessionController controller =
			new ReaSessionController(() -> new FakeMcpTransport(), listener);
		controller.programOpened(program);
		controller.programClosed(program);
		assertEquals(SessionState.NO_PROGRAM, controller.getState());
		assertEquals("No program is open.", listener.status);
		controller.startSession("inspect");
		assertEquals(SessionState.NO_PROGRAM, controller.getState());
	}

	@Test
	public void testRetryAfterMissingMcpCanStartAgain() {
		FakeMcpTransport transport = new FakeMcpTransport();
		boolean[] fail = { true };
		ReaSessionController controller = new ReaSessionController(() -> {
			if (fail[0]) {
				throw new McpException("REA MCP server is missing.");
			}
			return transport;
		}, listener);
		controller.programOpened(program);
		controller.startSession("comment 0x1000 retried");
		assertEquals(SessionState.FAILED, controller.getState());

		fail[0] = false;
		controller.retry("comment 0x1000 retried");
		assertEquals(SessionState.IDLE, controller.getState());
		Function function = program.getFunctionManager()
				.getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		assertEquals("retried",
			program.getListing().getCodeUnitAt(function.getEntryPoint()).getComment(CommentType.PLATE));
	}

	@Test
	public void testDoesNotStartASecondSessionWhileOneIsRunning() throws Exception {
		java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1);
		java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
		ReaSessionController controller = new ReaSessionController(() -> {
			started.countDown();
			try {
				release.await();
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return new FakeMcpTransport();
		}, listener);
		controller.programOpened(program);

		Thread first = new Thread(() -> controller.startSession("comment 0x1000 first"));
		first.start();
		assertTrue(started.await(5, java.util.concurrent.TimeUnit.SECONDS));
		assertTrue(controller.isSessionRunning());

		controller.startSession("comment 0x1000 second");
		assertTrue(listener.joinedTranscript().contains("already running"));

		release.countDown();
		first.join(5000);
		assertEquals(SessionState.IDLE, controller.getState());
	}

	@Test
	public void testOpenBinaryToolBindsTheCurrentProgram() {
		OpenProgramTools tools = new OpenProgramTools();
		assertTrue(tools.call(program, OpenProgramTools.OPEN_BINARY, null).isSuccess());
	}
}
