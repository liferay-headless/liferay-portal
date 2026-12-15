/**
 * SPDX-FileCopyrightText: (c) 2025 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.report.internal.util;

import com.liferay.batch.engine.thread.local.BatchEngineThreadLocal;
import com.liferay.exportimport.report.constants.ExportImportReportEntryConstants;
import com.liferay.portal.kernel.language.Language;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.staging.StagingGroupHelper;
import com.liferay.staging.StagingGroupHelperUtil;

/**
 * @author Petteri Karttunen
 */
public class ExportImportReportEntryUtil {

	public static String getMissingReferenceMessage(
		String classExternalReferenceCode,
		String itemScopeExternalReferenceCode, Language language,
		String modelNameLanguageKey) {

		return language.format(
			LocaleUtil.US,
			"missing-reference-entity-x-with-external-reference-code-x-in-" +
				"scope-x-was-not-found-please-ensure-the-referenced-entity-" +
					"is-imported",
			new String[] {
				GetterUtil.getString(modelNameLanguageKey, "<unknown>"),
				GetterUtil.getString(classExternalReferenceCode, "<unknown>"),
				itemScopeExternalReferenceCode
			});
	}

	public static int getOrigin() {
		if (BatchEngineThreadLocal.isBatchImportInProcess()) {
			return ExportImportReportEntryConstants.ORIGIN_BATCH;
		}

		return ExportImportReportEntryConstants.ORIGIN_STAGING;
	}

	public static boolean isCompanyScoped(
		long groupId, GroupLocalService groupLocalService) {

		if (groupId == 0) {
			return true;
		}

		Group group = groupLocalService.fetchGroup(groupId);

		StagingGroupHelper stagingGroupHelper =
			StagingGroupHelperUtil.getStagingGroupHelper();

		if ((group == null) || group.isCompany() ||
			stagingGroupHelper.isCompanyGroup(group)) {

			return true;
		}

		return false;
	}

}