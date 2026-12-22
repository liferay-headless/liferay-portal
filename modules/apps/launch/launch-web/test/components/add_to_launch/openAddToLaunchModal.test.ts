/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {act, screen, waitFor} from '@testing-library/react';
import {navigate} from 'frontend-js-web';
import fetchMock from 'jest-fetch-mock';

import '@testing-library/jest-dom';

import openAddToLaunchModal, {
	AddToLaunchOptions,
} from '../../../src/main/resources/META-INF/resources/js/components/add_to_launch/openAddToLaunchModal';
import {Launch} from '../../../src/main/resources/META-INF/resources/js/types/Launch';

const mockOpenItemSelectorModal = jest.fn();

jest.mock('frontend-js-web', () => ({
	...jest.requireActual('frontend-js-web'),
	navigate: jest.fn(),
}));

jest.mock('@liferay/frontend-js-item-selector-web', () => ({
	openItemSelectorModal: (props: unknown) => mockOpenItemSelectorModal(props),
}));

const ASSET = {
	className: 'com.liferay.journal.model.JournalArticle',
	classPK: 1001,
	classVersion: '1.0',
};

const LAUNCH: Launch = {
	id: 42,
	name: 'Halloween Campaign',
	status: {code: 2},
};

const LAUNCH_ENTRY = {
	baseVersionKey: ASSET.classVersion,
	className: ASSET.className,
	classPK: ASSET.classPK,
	draftId: 123,
	id: 1,
	r_launchSetToLaunchEntries_l_launchSetId: LAUNCH.id,
};

function getLaunchItemSelectorProps() {
	return mockOpenItemSelectorModal.mock.calls.at(-1)[0];
}

function mockLaunchEntries(launchSetIds: number[]) {
	fetchMock.mockResponseOnce(
		JSON.stringify({
			items: launchSetIds.map((launchSetId) => ({
				r_launchSetToLaunchEntries_l_launchSetId: launchSetId,
			})),
		})
	);
}

async function openLaunchItemSelector(options?: AddToLaunchOptions) {
	const calls = mockOpenItemSelectorModal.mock.calls.length;

	const result = openAddToLaunchModal(ASSET, options);

	await waitFor(() =>
		expect(mockOpenItemSelectorModal).toHaveBeenCalledTimes(calls + 1)
	);

	return {result};
}

async function closeLaunchItemSelector() {
	await act(async () => {
		getLaunchItemSelectorProps().onClose();
	});
}

async function expectSuccessToast(previousCount: number) {
	await waitFor(() =>
		expect(screen.queryAllByText('the-item-was-added-to-x')).toHaveLength(
			previousCount + 1
		)
	);
}

function getSuccessToastCount() {
	return screen.queryAllByText('the-item-was-added-to-x').length;
}

async function confirmLaunch(launch: Launch) {
	await act(async () => {
		getLaunchItemSelectorProps().onItemsChange([launch]);
		getLaunchItemSelectorProps().onClose();
	});
}

describe('openAddToLaunchModal', () => {
	beforeEach(() => {
		jest.clearAllMocks();

		fetchMock.resetMocks();
	});

	afterEach(async () => {
		if (mockOpenItemSelectorModal.mock.calls.length) {
			await closeLaunchItemSelector();
		}
	});

	it('opens the Launch selector without the launches that already contain the asset', async () => {
		mockLaunchEntries([7, 8]);

		await openLaunchItemSelector();

		expect(decodeURIComponent(fetchMock.mock.calls[0][0] as string)).toBe(
			"/o/launch-entries?filter=className eq 'com.liferay.journal.model.JournalArticle' and classPK eq 1001&pageSize=-1"
		);
		expect(decodeURIComponent(getLaunchItemSelectorProps().apiURL)).toBe(
			"/o/launch-sets?filter=status in (2, 7) and not (id in ('7', '8'))"
		);
	});

	it('adds the asset to the selected launch without redirecting by default', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector();

		fetchMock.mockResponseOnce(JSON.stringify(LAUNCH_ENTRY));

		const successToastCount = getSuccessToastCount();

		await confirmLaunch(LAUNCH);

		await expect(result).resolves.toEqual({
			launch: LAUNCH,
			launchEntry: LAUNCH_ENTRY,
		});
		await expectSuccessToast(successToastCount);
		expect(fetchMock).toHaveBeenCalledTimes(2);
		expect(navigate).not.toHaveBeenCalled();
	});

	it('adds the asset to the selected launch and redirects to its draft', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector({redirectOnAdd: true});

		fetchMock.mockResponseOnce(JSON.stringify(LAUNCH_ENTRY));
		fetchMock.mockResponseOnce(JSON.stringify({editURL: '/edit'}));

		const successToastCount = getSuccessToastCount();

		await confirmLaunch(LAUNCH);

		await expect(result).resolves.toEqual({
			launch: LAUNCH,
			launchEntry: LAUNCH_ENTRY,
		});

		const [url, init] = fetchMock.mock.calls[1];

		expect(url).toBe('/o/launch-entries');
		expect(init?.method).toBe('POST');
		expect(JSON.parse(init?.body as string)).toEqual({
			baseVersionKey: '1.0',
			className: ASSET.className,
			classPK: ASSET.classPK,
			r_launchSetToLaunchEntries_l_launchSetId: 42,
		});
		await expectSuccessToast(successToastCount);
		expect(navigate).toHaveBeenCalledWith('/edit');
	});

	it('shows an error and does not redirect when the edit URL cannot be loaded', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector({redirectOnAdd: true});

		fetchMock.mockResponseOnce(JSON.stringify(LAUNCH_ENTRY));
		fetchMock.mockResponseOnce('', {status: 404});

		const successToastCount = getSuccessToastCount();

		await confirmLaunch(LAUNCH);

		await expect(result).resolves.toEqual({
			launch: LAUNCH,
			launchEntry: LAUNCH_ENTRY,
		});
		await expectSuccessToast(successToastCount);
		expect(
			await screen.findByText('unable-to-load-a-launch-entry')
		).toBeInTheDocument();
		expect(navigate).not.toHaveBeenCalled();
	});

	it('does not redirect when the edit URL is empty', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector({redirectOnAdd: true});

		fetchMock.mockResponseOnce(JSON.stringify(LAUNCH_ENTRY));
		fetchMock.mockResponseOnce(JSON.stringify({editURL: ''}));

		const successToastCount = getSuccessToastCount();

		await confirmLaunch(LAUNCH);

		await expect(result).resolves.toEqual({
			launch: LAUNCH,
			launchEntry: LAUNCH_ENTRY,
		});
		await expectSuccessToast(successToastCount);
		expect(navigate).not.toHaveBeenCalled();
	});

	it('resolves null when the Launch selector is closed without a selection', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector();

		await closeLaunchItemSelector();

		await expect(result).resolves.toBeNull();
		expect(fetchMock).toHaveBeenCalledTimes(1);
	});

	it('shows an error and resolves null when the asset cannot be added', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector();

		fetchMock.mockResponseOnce(JSON.stringify({title: 'unable-to-add'}), {
			status: 400,
		});

		await confirmLaunch(LAUNCH);

		await expect(result).resolves.toBeNull();
		expect(await screen.findByText('unable-to-add')).toBeInTheDocument();
	});

	it('shows an error and resolves null when the launch entries cannot be loaded', async () => {
		fetchMock.mockResponseOnce('', {status: 500});

		await act(async () => {
			await expect(openAddToLaunchModal(ASSET)).resolves.toBeNull();
		});

		expect(mockOpenItemSelectorModal).not.toHaveBeenCalled();
		expect(
			await screen.findByText('unable-to-list-launch-entries')
		).toBeInTheDocument();
	});

	it('resolves null for another call until the current one ends', async () => {
		mockLaunchEntries([]);

		const {result} = await openLaunchItemSelector();

		await expect(openAddToLaunchModal(ASSET)).resolves.toBeNull();
		expect(mockOpenItemSelectorModal).toHaveBeenCalledTimes(1);
		expect(fetchMock).toHaveBeenCalledTimes(1);

		await closeLaunchItemSelector();

		await result;

		mockLaunchEntries([]);

		await openLaunchItemSelector();

		expect(mockOpenItemSelectorModal).toHaveBeenCalledTimes(2);
	});
});
