/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.batch.engine.action;

import com.liferay.exportimport.content.processor.ExportImportContentProcessor;
import com.liferay.exportimport.kernel.lar.ExportImportThreadLocal;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.portal.test.rule.LiferayUnitTestRule;

import org.junit.ClassRule;
import org.junit.Rule;

/**
 * @author Daniel Sanz
 */
public class DependencyManagementExportTaskPostActionTest
	extends BaseDependencyManagementTaskActionTestCase {

	@ClassRule
	@Rule
	public static final LiferayUnitTestRule liferayUnitTestRule =
		LiferayUnitTestRule.INSTANCE;

	@Override
	protected boolean isInProcess() {
		return ExportImportThreadLocal.isExportInProcess();
	}

	@Override
	protected String replaceContentReferences(
			ExportImportContentProcessor<String> exportImportContentProcessor,
			String content, PortletDataContext portletDataContext)
		throws Exception {

		return exportImportContentProcessor.replaceExportContentReferences(
			content, portletDataContext);
	}

	@Override
	protected void run(Item item) throws Exception {
		_dependencyManagementExportTaskPostAction.run(null, null, item);
	}

	private final DependencyManagementExportTaskPostAction
		_dependencyManagementExportTaskPostAction =
			new DependencyManagementExportTaskPostAction();

}