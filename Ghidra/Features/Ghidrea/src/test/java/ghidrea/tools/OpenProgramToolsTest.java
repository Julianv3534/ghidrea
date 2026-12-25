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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonObject;

import generic.test.AbstractGenericTest;
import ghidra.program.database.ProgramBuilder;
import ghidra.program.model.listing.CommentType;
import ghidra.program.model.listing.Function;
import ghidra.program.model.listing.Program;

public class OpenProgramToolsTest extends AbstractGenericTest {

	private ProgramBuilder builder;
	private Program program;
	private OpenProgramTools tools;

	@Before
	public void setUp() throws Exception {
		builder = new ProgramBuilder("ghidrea-test", ProgramBuilder._TOY);
		builder.createMemory("text", "0x1000", 0x100);
		builder.setBytes("0x1000", "00 00");
		builder.disassemble("0x1000", 2);
		builder.createEmptyFunction("entry", "0x1000", 2, null);
		program = builder.getProgram();
		tools = new OpenProgramTools();
	}

	@After
	public void tearDown() {
		if (builder != null) {
			builder.dispose();
		}
	}

	@Test
	public void testReadToolsInspectTheOpenProgram() {
		ToolResult overview = tools.call(program, OpenProgramTools.BINARY_OVERVIEW, new JsonObject());
		assertTrue(overview.isSuccess());
		assertEquals("ghidrea-test", overview.getPayload().get("name").getAsString());
		assertFalse(overview.isAnalysisChanged());

		ToolResult listed = tools.call(program, OpenProgramTools.LIST_PROCEDURES, new JsonObject());
		assertTrue(listed.isSuccess());
		assertTrue(listed.getPayload().get("returned").getAsInt() >= 1);
	}

	@Test
	public void testSuccessfulAnnotateChangesTheOpenProgram() {
		JsonObject args = new JsonObject();
		args.addProperty("address", "0x1000");
		args.addProperty("name", "rea_entry");
		args.addProperty("comment", "REA annotated this function");

		ToolResult result = tools.call(program, OpenProgramTools.ANNOTATE_NATIVE_FUNCTION, args);
		assertTrue(result.getMessage(), result.isSuccess());
		assertTrue(result.isAnalysisChanged());

		Function function = program.getFunctionManager().getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		assertEquals("rea_entry", function.getName());
		assertEquals("REA annotated this function",
			program.getListing().getCodeUnitAt(function.getEntryPoint()).getComment(CommentType.PLATE));
	}

	@Test
	public void testAnnotateUnknownAddressDoesNotChangeAnotherFunction() {
		Function before = program.getFunctionManager()
				.getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		String original = before.getName();

		JsonObject args = new JsonObject();
		args.addProperty("address", "0x1010");
		args.addProperty("comment", "should not land on another function");
		ToolResult result = tools.call(program, OpenProgramTools.ANNOTATE_NATIVE_FUNCTION, args);

		assertFalse(result.isSuccess());
		assertFalse(result.isAnalysisChanged());
		Function after = program.getFunctionManager()
				.getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		assertEquals(original, after.getName());
		assertNull(
			program.getListing().getCodeUnitAt(after.getEntryPoint()).getComment(CommentType.PLATE));
	}

	@Test
	public void testFailedAnnotateDoesNotChangeAnalysis() {
		Function before = program.getFunctionManager().getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		String original = before.getName();

		JsonObject args = new JsonObject();
		args.addProperty("address", "0x1000");
		ToolResult result = tools.call(program, OpenProgramTools.ANNOTATE_NATIVE_FUNCTION, args);

		assertFalse(result.isSuccess());
		assertFalse(result.isAnalysisChanged());
		Function after = program.getFunctionManager().getFunctionAt(program.getAddressFactory().getAddress("0x1000"));
		assertEquals(original, after.getName());
	}

	@Test
	public void testNoProgramFailsWithoutClaimingAChange() {
		ToolResult result = tools.call(null, OpenProgramTools.ANNOTATE_NATIVE_FUNCTION, new JsonObject());
		assertFalse(result.isSuccess());
		assertFalse(result.isAnalysisChanged());
		assertEquals("No program is open.", result.getMessage());
	}
}
