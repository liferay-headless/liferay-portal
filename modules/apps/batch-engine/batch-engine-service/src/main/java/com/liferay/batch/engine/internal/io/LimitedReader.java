/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.io;

import com.liferay.batch.engine.internal.exception.SizeLimitExceededException;

import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;

/**
 * @author Adolfo Pérez
 */
public class LimitedReader extends FilterReader {

	public LimitedReader(int limit, Reader reader) {
		super(reader);

		_limit = limit;
	}

	@Override
	public int read() throws IOException {
		_checkLimit();

		int c = super.read();

		if (c != -1) {
			_count++;
		}

		return c;
	}

	@Override
	public int read(char[] chars, int offset, int length) throws IOException {
		_checkLimit();

		int count = super.read(
			chars, offset, (int)Math.min(length, _limit + 1L - _count));

		if (count > 0) {
			_count += count;
		}

		return count;
	}

	public void resetLimit() {
		_count = 0;
	}

	private void _checkLimit() {
		if (_count > _limit) {
			throw new SizeLimitExceededException(_limit);
		}
	}

	private long _count;
	private final int _limit;

}