/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.web.internal.portlet.action.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationUtil;
import com.liferay.exportimport.kernel.configuration.constants.ExportImportConfigurationConstants;
import com.liferay.exportimport.kernel.lar.ExportImportHelper;
import com.liferay.exportimport.kernel.lar.PortletDataHandlerKeys;
import com.liferay.exportimport.kernel.model.ExportImportConfiguration;
import com.liferay.exportimport.kernel.service.ExportImportConfigurationLocalService;
import com.liferay.portal.kernel.dao.orm.DynamicQuery;
import com.liferay.portal.kernel.dao.orm.RestrictionsFactoryUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCActionCommand;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.LayoutService;
import com.liferay.portal.kernel.test.context.ContextUserReplace;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionRequest;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionResponse;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.Constants;
import com.liferay.portal.kernel.util.ContentTypes;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import java.io.ByteArrayInputStream;

import java.util.List;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Brian Wulbern
 */
@RunWith(Arquillian.class)
public class ImportLayoutsMVCActionCommandTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Test
	public void testProcessAction() throws Exception {
		Group group = GroupTestUtil.addGroup();

		try (ContextUserReplace contextUserReplace = new ContextUserReplace(
				TestPropsValues.getUser())) {

			_layoutService.addTempFileEntry(
				group.getGroupId(), ExportImportHelper.TEMP_FOLDER_NAME,
				RandomTestUtil.randomString(),
				new ByteArrayInputStream(RandomTestUtil.randomBytes()),
				ContentTypes.APPLICATION_ZIP);

			MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
				new MockLiferayPortletActionRequest();

			ThemeDisplay themeDisplay = new ThemeDisplay();

			User user = TestPropsValues.getUser();

			themeDisplay.setLocale(user.getLocale());
			themeDisplay.setTimeZone(user.getTimeZone());
			themeDisplay.setUser(user);

			mockLiferayPortletActionRequest.setAttribute(
				WebKeys.THEME_DISPLAY, themeDisplay);

			mockLiferayPortletActionRequest.setParameter(
				Constants.CMD, Constants.IMPORT);
			mockLiferayPortletActionRequest.setParameter(
				"groupId", String.valueOf(group.getGroupId()));
			mockLiferayPortletActionRequest.setParameter(
				PortletDataHandlerKeys.PERFORM_DIRECT_BINARY_IMPORT,
				Boolean.TRUE.toString());
			mockLiferayPortletActionRequest.setParameter(
				PortletDataHandlerKeys.PERMISSIONS, Boolean.TRUE.toString());
			mockLiferayPortletActionRequest.setParameter(
				"privateLayout", Boolean.FALSE.toString());

			_mvcActionCommand.processAction(
				mockLiferayPortletActionRequest,
				new MockLiferayPortletActionResponse());
		}

		DynamicQuery dynamicQuery =
			_exportImportConfigurationLocalService.dynamicQuery();

		dynamicQuery.add(
			RestrictionsFactoryUtil.eq("groupId", group.getGroupId()));
		dynamicQuery.add(
			RestrictionsFactoryUtil.eq(
				"type", ExportImportConfigurationConstants.TYPE_IMPORT_LAYOUT));

		List<ExportImportConfiguration> exportImportConfigurations =
			_exportImportConfigurationLocalService.dynamicQuery(dynamicQuery);

		Assert.assertFalse(exportImportConfigurations.isEmpty());

		for (ExportImportConfiguration exportImportConfiguration :
				exportImportConfigurations) {

			Assert.assertNull(
				ExportImportConfigurationUtil.
					getExportImportConfigurationParameter(
						exportImportConfiguration,
						PortletDataHandlerKeys.PERFORM_DIRECT_BINARY_IMPORT));
			Assert.assertNotNull(
				ExportImportConfigurationUtil.
					getExportImportConfigurationParameter(
						exportImportConfiguration,
						PortletDataHandlerKeys.PERMISSIONS));
		}

		_groupLocalService.deleteGroup(group);
	}

	@Inject
	private ExportImportConfigurationLocalService
		_exportImportConfigurationLocalService;

	@Inject
	private GroupLocalService _groupLocalService;

	@Inject
	private LayoutService _layoutService;

	@Inject(filter = "mvc.command.name=/export_import/import_layouts")
	private MVCActionCommand _mvcActionCommand;

}