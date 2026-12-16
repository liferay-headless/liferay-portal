/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.exception;

/**
 * @author Adolfo Pérez
 */
public class SizeLimitExceededException extends RuntimeException {

	public SizeLimitExceededException(int limit) {
		super("A record exceeds the maximum size of " + limit + " characters");
	}

}