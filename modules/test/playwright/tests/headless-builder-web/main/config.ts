/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {liferayConfig} from '../../../liferay.config';

export const config = {
	name: 'headless-builder-web.main',
	testDir: 'tests/headless-builder-web/main',
	use: {
		launchOptions: {
			args: [
				`--unsafely-treat-insecure-origin-as-secure=${liferayConfig.environment.baseUrl}`,
			],
		},
		permissions: ['clipboard-read', 'clipboard-write'],
		testIdAttribute: 'data-qa-id',
	},
};
