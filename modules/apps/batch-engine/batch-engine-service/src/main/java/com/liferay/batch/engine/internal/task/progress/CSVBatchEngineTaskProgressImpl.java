/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.task.progress;

import com.liferay.batch.engine.internal.util.ReaderUtil;
import com.liferay.batch.engine.internal.util.ZipInputStreamUtil;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;

/**
 * @author Matija Petanjek
 */
public class CSVBatchEngineTaskProgressImpl implements BatchEngineTaskProgress {

	@Override
	public int getTotalItemsCount(InputStream inputStream) {
		try (Reader reader = new InputStreamReader(
				ZipInputStreamUtil.asZipInputStream(inputStream))) {

			return Math.max(ReaderUtil.getLinesCount(reader) - 1, 0);
		}
		catch (IOException ioException) {
			_log.error("Unable to get total items count", ioException);

			return 0;
		}
	}

	private static final Log _log = LogFactoryUtil.getLog(
		CSVBatchEngineTaskProgressImpl.class);

}