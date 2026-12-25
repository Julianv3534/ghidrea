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

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

public class ReaMcpLocatorTest {

	@Test
	public void testSplitKeepsQuotedCommandParts() {
		List<String> parts = ReaMcpLocator.split("npx -y rea-agents mcp");
		assertEquals(List.of("npx", "-y", "rea-agents", "mcp"), parts);
	}
}
