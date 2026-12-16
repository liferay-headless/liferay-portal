/**
 * SPDX-FileCopyrightText: (c) 2025 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

/**
 * /**
 * Receives a date and converts it from local to utc format
 */
export function convertToUTC(value: string | undefined) {
	if (!value) {
		return null;
	}

	const date = new Date(value);

	if (isNaN(date.getTime())) {
		return value;
	}

	const offsetAt = (instant: Date) =>
		toUserTimeZoneDate(instant).getTime() - instant.getTime();

	const firstGuess = new Date(date.getTime() - offsetAt(date));

	return new Date(date.getTime() - offsetAt(firstGuess)).toISOString();
}

function toUserTimeZoneDate(date: Date) {
	return new Date(
		date.toLocaleString('en-US', {
			timeZone: Liferay.ThemeDisplay.getTimeZone(),
		})
	);
}
