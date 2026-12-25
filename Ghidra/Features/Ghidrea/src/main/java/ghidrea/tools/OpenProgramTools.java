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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import ghidra.program.model.address.Address;
import ghidra.program.model.listing.CodeUnit;
import ghidra.program.model.listing.CommentType;
import ghidra.program.model.listing.Function;
import ghidra.program.model.listing.FunctionIterator;
import ghidra.program.model.listing.Program;
import ghidra.program.model.symbol.SourceType;
import ghidra.util.exception.DuplicateNameException;
import ghidra.util.exception.InvalidInputException;

/**
 * REA MCP read and annotate tools bound to the program open in Ghidrea.
 * The panel does not call these tools. The session agent calls them through
 * the bridge.
 */
public class OpenProgramTools {

	public static final String OPEN_BINARY = "open_binary";
	public static final String BINARY_OVERVIEW = "binary_overview";
	public static final String LIST_PROCEDURES = "list_procedures";
	public static final String ANNOTATE_NATIVE_FUNCTION = "annotate_native_function";
	public static final String SET_ADDRESS_NAME = "set_address_name";

	public boolean isProgramTool(String name) {
		return OPEN_BINARY.equals(name) || BINARY_OVERVIEW.equals(name) ||
			LIST_PROCEDURES.equals(name) || ANNOTATE_NATIVE_FUNCTION.equals(name) ||
			SET_ADDRESS_NAME.equals(name);
	}

	public ToolResult call(Program program, String name, JsonObject arguments) {
		if (program == null) {
			return ToolResult.fail("No program is open.");
		}
		JsonObject args = arguments == null ? new JsonObject() : arguments;
		try {
			return switch (name) {
				case OPEN_BINARY -> openBinary(program, args);
				case BINARY_OVERVIEW -> binaryOverview(program);
				case LIST_PROCEDURES -> listProcedures(program);
				case ANNOTATE_NATIVE_FUNCTION -> annotateNativeFunction(program, args);
				case SET_ADDRESS_NAME -> setAddressName(program, args);
				default -> ToolResult.fail("Unknown REA MCP tool: " + name);
			};
		}
		catch (Exception e) {
			return ToolResult.fail(name + " failed: " + e.getMessage());
		}
	}

	private ToolResult openBinary(Program program, JsonObject args) {
		JsonObject payload = programIdentity(program);
		if (args.has("path") && !args.get("path").isJsonNull()) {
			String requested = args.get("path").getAsString();
			payload.addProperty("requested_path", requested);
		}
		return ToolResult.ok("Opened program " + program.getName() + " in Ghidrea.", payload);
	}

	private ToolResult binaryOverview(Program program) {
		JsonObject payload = programIdentity(program);
		payload.addProperty("function_count", program.getFunctionManager().getFunctionCount());
		payload.addProperty("language", program.getLanguageID().getIdAsString());
		return ToolResult.ok("Read overview of " + program.getName() + ".", payload);
	}

	private ToolResult listProcedures(Program program) {
		JsonArray procedures = new JsonArray();
		FunctionIterator functions = program.getFunctionManager().getFunctions(true);
		int count = 0;
		while (functions.hasNext() && count < 200) {
			Function function = functions.next();
			JsonObject row = new JsonObject();
			row.addProperty("name", function.getName());
			row.addProperty("address", function.getEntryPoint().toString());
			procedures.add(row);
			count++;
		}
		JsonObject payload = new JsonObject();
		payload.add("procedures", procedures);
		payload.addProperty("returned", count);
		payload.addProperty("function_count", program.getFunctionManager().getFunctionCount());
		return ToolResult.ok("Listed " + count + " procedures in " + program.getName() + ".",
			payload);
	}

	private ToolResult annotateNativeFunction(Program program, JsonObject args)
			throws DuplicateNameException, InvalidInputException {
		Function function = resolveFunction(program, args);
		if (function == null) {
			return ToolResult.fail("annotate_native_function failed: function not found.");
		}

		String newName = stringArg(args, "name");
		String comment = stringArg(args, "comment");
		if ((newName == null || newName.isBlank()) && (comment == null || comment.isBlank())) {
			return ToolResult.fail(
				"annotate_native_function failed: provide a name, a comment, or both.");
		}

		int tx = program.startTransaction("REA annotate_native_function");
		boolean commit = false;
		try {
			if (newName != null && !newName.isBlank()) {
				function.setName(newName, SourceType.USER_DEFINED);
			}
			if (comment != null && !comment.isBlank()) {
				Address entry = function.getEntryPoint();
				CodeUnit codeUnit = program.getListing().getCodeUnitAt(entry);
				if (codeUnit == null) {
					return ToolResult.fail(
						"annotate_native_function failed: no code unit at " + entry + ".");
				}
				codeUnit.setComment(CommentType.PLATE, comment);
			}
			commit = true;
		}
		finally {
			program.endTransaction(tx, commit);
		}

		if (!commit) {
			return ToolResult.fail("annotate_native_function failed: annotation was not applied.");
		}

		Function updated = program.getFunctionManager().getFunctionAt(function.getEntryPoint());
		JsonObject payload = new JsonObject();
		payload.addProperty("address", function.getEntryPoint().toString());
		payload.addProperty("name", updated == null ? function.getName() : updated.getName());
		CodeUnit annotated = program.getListing().getCodeUnitAt(function.getEntryPoint());
		String plate = annotated == null ? null : annotated.getComment(CommentType.PLATE);
		if (plate != null) {
			payload.addProperty("comment", plate);
		}
		String description = "Annotated function at " + function.getEntryPoint();
		if (newName != null && !newName.isBlank()) {
			description += " renamed to " + newName;
		}
		if (comment != null && !comment.isBlank()) {
			description += " with comment";
		}
		description += ".";
		return ToolResult.annotated(description, payload);
	}

	private ToolResult setAddressName(Program program, JsonObject args)
			throws InvalidInputException {
		String addressText = stringArg(args, "address");
		String name = stringArg(args, "name");
		if (addressText == null || name == null || name.isBlank()) {
			return ToolResult.fail("set_address_name failed: address and name are required.");
		}
		Address address = program.getAddressFactory().getAddress(addressText);
		if (address == null) {
			return ToolResult.fail("set_address_name failed: invalid address " + addressText + ".");
		}

		int tx = program.startTransaction("REA set_address_name");
		boolean commit = false;
		try {
			program.getSymbolTable().createLabel(address, name, SourceType.USER_DEFINED);
			commit = true;
		}
		finally {
			program.endTransaction(tx, commit);
		}

		JsonObject payload = new JsonObject();
		payload.addProperty("address", address.toString());
		payload.addProperty("name", name);
		return ToolResult.annotated("Named " + address + " as " + name + ".", payload);
	}

	private Function resolveFunction(Program program, JsonObject args) {
		String addressText = stringArg(args, "address");
		String procedure = stringArg(args, "procedure");
		if (addressText == null) {
			addressText = procedure;
		}
		if (addressText != null) {
			Address address = program.getAddressFactory().getAddress(addressText);
			if (address != null) {
				Function at = program.getFunctionManager().getFunctionAt(address);
				if (at != null) {
					return at;
				}
				Function containing = program.getFunctionManager().getFunctionContaining(address);
				if (containing != null) {
					return containing;
				}
			}
		}
		String name = stringArg(args, "function");
		if (name == null) {
			name = stringArg(args, "procedure_name");
		}
		if (name == null) {
			name = procedure;
		}
		if (name != null) {
			FunctionIterator functions = program.getFunctionManager().getFunctions(true);
			while (functions.hasNext()) {
				Function function = functions.next();
				if (name.equals(function.getName())) {
					return function;
				}
			}
		}
		if (addressText != null || name != null) {
			return null;
		}
		FunctionIterator functions = program.getFunctionManager().getFunctions(true);
		return functions.hasNext() ? functions.next() : null;
	}

	private JsonObject programIdentity(Program program) {
		JsonObject payload = new JsonObject();
		payload.addProperty("name", program.getName());
		String path = program.getExecutablePath();
		if (path != null) {
			payload.addProperty("path", path);
		}
		return payload;
	}

	private static String stringArg(JsonObject args, String key) {
		if (!args.has(key) || args.get(key).isJsonNull()) {
			return null;
		}
		return args.get(key).getAsString();
	}
}
