/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {FrontendDataSetContext} from '@liferay/frontend-data-set-web';
import {act, render} from '@testing-library/react';
import fetch from 'jest-fetch-mock';
import React from 'react';

import ProcessStatusRenderer from '../../../../../src/main/resources/META-INF/resources/revamp/js/fds/cell_renderers/ProcessStatusRenderer';
import {publishLiveProcess} from '../../../../../src/main/resources/META-INF/resources/revamp/js/fds/liveProcesses';

jest.mock('@liferay/frontend-data-set-web', () => {
	const React = jest.requireActual('react');

	return {
		FrontendDataSetContext: React.createContext({}),
		LabelRenderer: jest.fn(() => null),
	};
});

const IN_PROGRESS_STATUS = {code: 1, label: 'in-progress'};

const SUCCESSFUL_STATUS = {code: 3, label: 'successful'};

function renderStatusCell(
	loadData: Function,
	itemData: {dateCompleted?: string; id: number}
) {
	return render(
		<FrontendDataSetContext.Provider value={{loadData} as any}>
			<ProcessStatusRenderer
				itemData={itemData}
				progressEndpoint="/o/export-import/v1.0/export-processes"
				value={IN_PROGRESS_STATUS}
			/>
		</FrontendDataSetContext.Provider>
	);
}

describe('ProcessStatusRenderer', () => {
	it('reloads the data set once the live process finishes', () => {
		fetch.mockResponse(JSON.stringify({percentage: 50}));

		const loadData = jest.fn();

		renderStatusCell(loadData, {id: 1});

		expect(loadData).not.toHaveBeenCalled();

		act(() => {
			publishLiveProcess({
				dateCompleted: '2026-12-21T08:00:00Z',
				id: 1,
				status: SUCCESSFUL_STATUS,
			});
		});

		expect(loadData).toHaveBeenCalledWith(undefined, {background: true});
	});

	it('does not reload the data set for a process that was already finished', () => {
		const loadData = jest.fn();

		publishLiveProcess({
			dateCompleted: '2026-12-21T08:00:00Z',
			id: 2,
			status: SUCCESSFUL_STATUS,
		});

		renderStatusCell(loadData, {
			dateCompleted: '2026-12-21T08:00:00Z',
			id: 2,
		});

		expect(loadData).not.toHaveBeenCalled();
	});
});
