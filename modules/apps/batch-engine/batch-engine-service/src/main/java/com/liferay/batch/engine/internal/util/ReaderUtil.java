/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.util;

import com.liferay.petra.string.CharPool;

import java.io.IOException;
import java.io.Reader;

/**
 * @author Adolfo Pérez
 */
public class ReaderUtil {

	public static int getLinesCount(Reader reader) throws IOException {
		int linesCount = 0;

		char[] chars = new char[8192];
		boolean pendingLine = false;
		char previousChar = 0;

		int read = -1;

		while ((read = reader.read(chars)) != -1) {
			for (int i = 0; i < read; i++) {
				char c = chars[i];

				if (c == CharPool.RETURN) {
					linesCount++;
					pendingLine = false;
				}
				else if (c == CharPool.NEW_LINE) {
					if (previousChar != CharPool.RETURN) {
						linesCount++;
					}

					pendingLine = false;
				}
				else {
					pendingLine = true;
				}

				previousChar = c;
			}
		}

		if (pendingLine) {
			linesCount++;
		}

		return linesCount;
	}

}