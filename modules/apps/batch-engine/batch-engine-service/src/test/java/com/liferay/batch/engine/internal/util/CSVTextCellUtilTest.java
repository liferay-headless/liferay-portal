/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.util;

import com.liferay.portal.test.rule.LiferayUnitTestRule;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;

/**
 * @author Adolfo Pérez
 */
public class CSVTextCellUtilTest {

	@ClassRule
	@Rule
	public static final LiferayUnitTestRule liferayUnitTestRule =
		LiferayUnitTestRule.INSTANCE;

	@Test
	public void testDecode() {
		Assert.assertNull(CSVTextCellUtil.decode(null));

		_testDecode("", "");
		_testDecode("'", "'");
		_testDecode("''", "''");
		_testDecode("'-5", "'-5");
		_testDecode("'=1+1", "''=1+1");
		_testDecode("'abc", "'abc");
		_testDecode("+A1", "'+A1");
		_testDecode("-5", "-5");
		_testDecode("=1+1", "'=1+1");
		_testDecode("=1+1", "=1+1");
	}

	@Test
	public void testEncode() {
		Assert.assertEquals(1L, CSVTextCellUtil.encode(1L));
		Assert.assertNull(CSVTextCellUtil.encode(null));

		_testEncode("", "");
		_testEncode("'", "'");
		_testEncode("''", "''");
		_testEncode("''''=1+1", "'''=1+1");
		_testEncode("''-5", "''-5");
		_testEncode("''=1+1", "'=1+1");
		_testEncode("'+A1", "+A1");
		_testEncode("'-1+1", "-1+1");
		_testEncode("'-5", "'-5");
		_testEncode("'=1+1", "=1+1");
		_testEncode("'@SUM(A1)", "@SUM(A1)");
		_testEncode("'\r=1+1", "\r=1+1");
		_testEncode("'\t=1+1", "\t=1+1");
		_testEncode("'abc", "'abc");
		_testEncode("+1.5", "+1.5");
		_testEncode("-1.5E10", "-1.5E10");
		_testEncode("-5", "-5");
		_testEncode("abc", "abc");
	}

	private void _testDecode(String expected, String s) {
		Assert.assertEquals(expected, CSVTextCellUtil.decode(s));
	}

	private void _testEncode(String expected, String s) {
		Assert.assertEquals(expected, CSVTextCellUtil.encode(s));
		Assert.assertEquals(
			s, CSVTextCellUtil.decode((String)CSVTextCellUtil.encode(s)));
	}

}