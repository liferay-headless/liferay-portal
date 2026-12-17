/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.internal.util;

import com.liferay.petra.string.CharPool;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.Validator;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Adolfo Pérez
 */
public class CSVTextCellUtil {

	public static String decode(String s) {
		if (Validator.isBlank(s) || (s.charAt(0) != CharPool.APOSTROPHE) ||
			!_isPrefixRequired(s)) {

			return s;
		}

		return s.substring(1);
	}

	public static Object encode(Object value) {
		if (!(value instanceof String)) {
			return value;
		}

		String s = (String)value;

		if (!_isPrefixRequired(s)) {
			return value;
		}

		return StringPool.APOSTROPHE + s;
	}

	private static boolean _isPrefixRequired(String s) {
		int i = 0;

		while ((i < s.length()) && (s.charAt(i) == CharPool.APOSTROPHE)) {
			i++;
		}

		if ((i == s.length()) ||
			!ArrayUtil.contains(_FORMULA_PREFIXES, s.charAt(i))) {

			return false;
		}

		Matcher matcher = _numberPattern.matcher(s.substring(i));

		return !matcher.matches();
	}

	private static final char[] _FORMULA_PREFIXES = {
		CharPool.AT, CharPool.EQUAL, CharPool.MINUS, CharPool.PLUS,
		CharPool.RETURN, CharPool.TAB
	};

	private static final Pattern _numberPattern = Pattern.compile(
		"[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([Ee][+-]?\\d+)?");

}