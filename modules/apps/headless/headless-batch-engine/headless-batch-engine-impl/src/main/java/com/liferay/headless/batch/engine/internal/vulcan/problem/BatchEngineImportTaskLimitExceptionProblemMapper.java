/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.headless.batch.engine.internal.vulcan.problem;

import com.liferay.batch.engine.exception.BatchEngineImportTaskLimitException;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.vulcan.problem.Problem;
import com.liferay.portal.vulcan.problem.ProblemMapper;

import java.util.Locale;

import org.osgi.service.component.annotations.Component;

/**
 * @author Carlos Correa
 */
@Component(service = ProblemMapper.class)
public class BatchEngineImportTaskLimitExceptionProblemMapper
	implements ProblemMapper<BatchEngineImportTaskLimitException> {

	@Override
	public Problem getProblem(
		BatchEngineImportTaskLimitException
			batchEngineImportTaskLimitException) {

		if (_log.isWarnEnabled()) {
			_log.warn(
				"Too many requests: " +
					batchEngineImportTaskLimitException.getMessage());
		}

		return new Problem() {

			@Override
			public String getDetail(Locale locale) {
				return null;
			}

			@Override
			public Status getStatus() {
				return Status.TOO_MANY_REQUESTS;
			}

			@Override
			public String getTitle(Locale locale) {
				return null;
			}

			@Override
			public String getType() {
				return null;
			}

		};
	}

	private static final Log _log = LogFactoryUtil.getLog(
		BatchEngineImportTaskLimitExceptionProblemMapper.class);

}