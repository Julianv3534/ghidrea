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

import java.util.ArrayList;
import java.util.List;

public class RecordingListener implements SessionListener {

	public SessionState state;
	public String status = "";
	public final List<String> transcript = new ArrayList<>();
	public final List<String> annotations = new ArrayList<>();

	@Override
	public void onStateChanged(SessionState state, String statusMessage) {
		this.state = state;
		this.status = statusMessage;
	}

	@Override
	public void onTranscript(String line) {
		transcript.add(line);
	}

	@Override
	public void onAnnotation(String description) {
		annotations.add(description);
	}

	public String joinedTranscript() {
		return String.join("\n", transcript);
	}
}
