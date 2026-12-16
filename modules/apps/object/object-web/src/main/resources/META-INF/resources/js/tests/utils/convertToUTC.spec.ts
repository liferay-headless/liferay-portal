/**
 * SPDX-FileCopyrightText: (c) 2025 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import '@testing-library/jest-dom';

import {convertToUTC} from '../../utils/convertToUTC';

describe('convertToUTC', () => {
	const originalGetTimeZone = Liferay.ThemeDisplay.getTimeZone;

	afterEach(() => {
		Liferay.ThemeDisplay.getTimeZone = originalGetTimeZone;
	});

	it('receives a date and returns it in UTC', () => {
		Liferay.ThemeDisplay.getTimeZone = () => 'America/Sao_Paulo';

		expect(convertToUTC('2025-05-14 17:37')).toStrictEqual(
			'2025-05-14T20:37:00.000Z'
		);
	});

	it('returns an incomplete date as it is', () => {
		expect(convertToUTC('2025-05-14 1')).toStrictEqual('2025-05-14 1');
	});
});
