/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.util;

import com.liferay.portal.test.rule.LiferayUnitTestRule;

import java.io.StringReader;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;

/**
 * @author Adolfo Pérez
 */
public class ReaderUtilTest {

	@ClassRule
	@Rule
	public static final LiferayUnitTestRule liferayUnitTestRule =
		LiferayUnitTestRule.INSTANCE;

	@Test
	public void testGetLinesCount() throws Exception {
		_assertLinesCount(0, "");
		_assertLinesCount(1, "a");
		_assertLinesCount(1, "a".repeat(100000));
		_assertLinesCount(1, "a\n");
		_assertLinesCount(2, "\r\n\r\n");
		_assertLinesCount(2, "a\nb");
		_assertLinesCount(2, "a\r\nb\r\n");
		_assertLinesCount(2, "a\rb\r");
		_assertLinesCount(3, "\n\n\n");
	}

	private void _assertLinesCount(int expectedLinesCount, String content)
		throws Exception {

		Assert.assertEquals(
			expectedLinesCount,
			ReaderUtil.getLinesCount(new StringReader(content)));
	}

}