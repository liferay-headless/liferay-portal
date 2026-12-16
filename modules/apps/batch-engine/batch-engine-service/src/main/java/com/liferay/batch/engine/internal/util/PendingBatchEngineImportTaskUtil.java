/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.util;

import com.liferay.batch.engine.exception.BatchEngineImportTaskLimitException;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.uuid.PortalUUIDUtil;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * @author Carlos Correa
 */
public class PendingBatchEngineImportTaskUtil {

	public static String add(
			int maxPendingImportTasks, int maxPendingImportTasksPerUser,
			long userId)
		throws PortalException {

		synchronized (_userIds) {
			if ((maxPendingImportTasks > 0) &&
				(_userIds.size() >= maxPendingImportTasks)) {

				throw new BatchEngineImportTaskLimitException(
					"Import task limit was reached");
			}

			if ((maxPendingImportTasksPerUser > 0) &&
				(Collections.frequency(_userIds.values(), userId) >=
					maxPendingImportTasksPerUser)) {

				throw new BatchEngineImportTaskLimitException(
					"Import task limit was reached for user " + userId);
			}

			String tempKey = PortalUUIDUtil.generate();

			_userIds.put(tempKey, userId);

			return tempKey;
		}
	}

	public static void add(long batchEngineImportTaskId, long userId) {
		synchronized (_userIds) {
			_userIds.put(String.valueOf(batchEngineImportTaskId), userId);
		}
	}

	public static void remove(long batchEngineImportTaskId) {
		remove(String.valueOf(batchEngineImportTaskId));
	}

	public static void remove(String tempKey) {
		synchronized (_userIds) {
			_userIds.remove(tempKey);
		}
	}

	public static void replace(long batchEngineImportTaskId, String tempKey) {
		synchronized (_userIds) {
			Long userId = _userIds.remove(tempKey);

			if (userId != null) {
				_userIds.put(String.valueOf(batchEngineImportTaskId), userId);
			}
		}
	}

	private static final Map<String, Long> _userIds = new HashMap<>();

}