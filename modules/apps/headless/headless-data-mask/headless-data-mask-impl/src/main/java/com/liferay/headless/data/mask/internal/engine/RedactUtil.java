/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.headless.data.mask.internal.engine;

import com.liferay.portal.kernel.util.Validator;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Jose Luis Navarro
 * @author Alejandro Tardín
 */
public class RedactUtil {

	public static Pattern compile(String regex) {
		Pattern pattern = Pattern.compile(regex);

		_validateRepetitions(regex);

		return pattern;
	}

	public static void evict(String regex) {
		_patterns.remove(regex);
	}

	public static long newDeadline() {
		return System.currentTimeMillis() + _TIMEOUT;
	}

	public static String redact(
		long deadline, String detectionRegex, String replacementRegex,
		String replacementValue, String text) {

		return _redact(
			true, deadline, detectionRegex, replacementRegex, replacementValue,
			text);
	}

	public static String redact(
		String detectionRegex, String replacementRegex, String replacementValue,
		String text) {

		return redact(
			newDeadline(), detectionRegex, replacementRegex, replacementValue,
			text);
	}

	public static String redactWithoutCaching(
		String detectionRegex, String replacementRegex, String replacementValue,
		String text) {

		return _redact(
			false, newDeadline(), detectionRegex, replacementRegex,
			replacementValue, text);
	}

	private static Pattern _getPattern(boolean cache, String regex) {
		if (Validator.isNull(regex)) {
			return null;
		}

		if (!cache) {
			return compile(regex);
		}

		return _patterns.computeIfAbsent(regex, RedactUtil::compile);
	}

	private static String _getReplacement(
		long deadline, MatchResult matchResult, Pattern replacementPattern,
		String replacementValue) {

		if (replacementPattern == null) {
			return replacementValue;
		}

		Matcher replacementMatcher = replacementPattern.matcher(
			new DeadlineCharSequence(matchResult.group(), deadline));

		return replacementMatcher.replaceAll(replacementValue);
	}

	private static String _redact(
		boolean cache, long deadline, String detectionRegex,
		String replacementRegex, String replacementValue, String text) {

		if (text == null) {
			return text;
		}

		Pattern detectionPattern = _getPattern(cache, detectionRegex);

		if (detectionPattern == null) {
			return text;
		}

		try {
			return _redact(
				deadline, detectionPattern,
				_getPattern(cache, replacementRegex), replacementValue, text);
		}
		catch (StackOverflowError stackOverflowError) {
			throw new RedactException(
				"Redaction overflowed the stack", stackOverflowError);
		}
	}

	private static String _redact(
		long deadline, Pattern detectionPattern, Pattern replacementPattern,
		String replacementValue, String text) {

		Matcher matcher = detectionPattern.matcher(
			new DeadlineCharSequence(text, deadline));

		return matcher.replaceAll(
			matchResult -> Matcher.quoteReplacement(
				_getReplacement(
					deadline, matchResult, replacementPattern,
					replacementValue)));
	}

	private static int _skipCharacterClass(String regex, int index) {
		int depth = 0;
		boolean empty = true;

		while (index < regex.length()) {
			char c = regex.charAt(index);

			if (c == '[') {
				depth++;
				empty = true;

				if (((index + 1) < regex.length()) &&
					(regex.charAt(index + 1) == '^')) {

					index++;
				}
			}
			else if (c == '\\') {
				index = _skipEscape(regex, index);
				empty = false;
			}
			else if ((c == ']') && !empty) {
				depth--;

				if (depth == 0) {
					return index;
				}
			}
			else {
				empty = false;
			}

			index++;
		}

		return index;
	}

	private static int _skipEscape(String regex, int index) {
		if (((index + 1) < regex.length()) &&
			(regex.charAt(index + 1) == 'Q')) {

			int end = regex.indexOf("\\E", index + 2);

			if (end == -1) {
				return regex.length();
			}

			return end + 1;
		}

		return index + 1;
	}

	private static int _skipGroupPrefix(String regex, int index) {
		if (((index + 1) >= regex.length()) ||
			(regex.charAt(index + 1) != '?')) {

			return index;
		}

		index += 2;

		while ((index < regex.length()) &&
			   (":=!>)".indexOf(regex.charAt(index)) == -1)) {

			index++;
		}

		if ((index < regex.length()) && (regex.charAt(index) == ')')) {
			return index - 1;
		}

		return index;
	}

	private static void _validateRepetitions(String regex) {
		Matcher commentsMatcher = _commentsPattern.matcher(regex);

		if (commentsMatcher.find()) {
			throw new RedactException(
				"Redaction does not support the comments flag");
		}

		Deque<long[]> groups = new ArrayDeque<>();

		long cost = 0;
		long lastCost = 0;

		for (int i = 0; i < regex.length(); i++) {
			char c = regex.charAt(i);

			if (c == '(') {
				groups.push(new long[] {cost});

				i = _skipGroupPrefix(regex, i);

				cost = 0;
				lastCost = 0;

				continue;
			}

			if (c == ')') {
				lastCost = Math.max(cost, 1);

				long[] group = groups.pop();

				cost = group[0] + lastCost;
			}
			else if (c == '{') {
				long count = 0;

				while (((i + 1) < regex.length()) &&
					   Character.isDigit(regex.charAt(i + 1))) {

					i++;

					count = Math.min(
						(count * 10) + Character.digit(regex.charAt(i), 10),
						_MAX_REPETITIONS + 1);
				}

				if (count > 1) {
					cost += lastCost * (count - 1);
					lastCost = Math.min(lastCost * count, _MAX_REPETITIONS + 1);
				}

				int end = regex.indexOf('}', i);

				if (end != -1) {
					i = end;
				}
			}
			else if ((c == '*') || (c == '+') || (c == '?')) {
				continue;
			}
			else if (c == '|') {
				lastCost = 0;

				continue;
			}
			else {
				if (c == '[') {
					i = _skipCharacterClass(regex, i);
				}
				else if (c == '\\') {
					i = _skipEscape(regex, i);
				}

				cost++;
				lastCost = 1;
			}

			if (cost > _MAX_REPETITIONS) {
				throw new RedactException(
					"Redaction regular expression exceeds the maximum of " +
						_MAX_REPETITIONS + " repetitions");
			}
		}
	}

	private static final int _DEADLINE_CHECK_INTERVAL = 1024;

	private static final long _MAX_REPETITIONS = 10000;

	private static final long _TIMEOUT = 1000;

	private static final Pattern _commentsPattern = Pattern.compile(
		"\\(\\?[\\p{Alpha}-]*x");
	private static final Map<String, Pattern> _patterns =
		new ConcurrentHashMap<>();

	private static class DeadlineCharSequence implements CharSequence {

		public DeadlineCharSequence(CharSequence charSequence, long deadline) {
			_charSequence = charSequence;
			_deadline = deadline;
		}

		@Override
		public char charAt(int index) {
			if (((++_charAtCount % _DEADLINE_CHECK_INTERVAL) == 0) &&
				(System.currentTimeMillis() > _deadline)) {

				throw new RedactException(
					"Redaction exceeded the timeout of " + _TIMEOUT +
						" milliseconds");
			}

			return _charSequence.charAt(index);
		}

		@Override
		public int length() {
			return _charSequence.length();
		}

		@Override
		public CharSequence subSequence(int start, int end) {
			return new DeadlineCharSequence(
				_charSequence.subSequence(start, end), _deadline);
		}

		@Override
		public String toString() {
			return _charSequence.toString();
		}

		private int _charAtCount;
		private final CharSequence _charSequence;
		private final long _deadline;

	}

}