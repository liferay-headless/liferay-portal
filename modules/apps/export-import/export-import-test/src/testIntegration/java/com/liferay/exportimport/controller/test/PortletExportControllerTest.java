/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.controller.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.exportimport.controller.PortletExportController;
import com.liferay.exportimport.kernel.lar.ExportImportPathUtil;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.exportimport.kernel.lar.PortletDataContextFactoryUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.GroupConstants;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.kernel.util.PortletKeys;
import com.liferay.portal.kernel.xml.Document;
import com.liferay.portal.kernel.xml.SAXReaderUtil;
import com.liferay.portal.kernel.zip.ZipWriter;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import java.util.HashMap;

import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Adolfo Pérez
 */
@RunWith(Arquillian.class)
public class PortletExportControllerTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Before
	public void setUp() throws Exception {
		_group = GroupTestUtil.addGroup();
	}

	@Test
	public void testExportPortlet() throws Exception {
		_testExportPortlet(
			_groupLocalService.getCompanyGroup(_group.getCompanyId()), true);
		_testExportPortlet(
			_groupLocalService.getGroup(
				_group.getCompanyId(), GroupConstants.CONTROL_PANEL),
			true);
		_testExportPortlet(_group, false);
	}

	private void _testExportPortlet(Group group, boolean portletDataExported)
		throws Exception {

		PortletDataContext portletDataContext =
			PortletDataContextFactoryUtil.createExportPortletDataContext(
				_group.getCompanyId(), group.getGroupId(), new HashMap<>(),
				null, null, new ZipWriter());

		long plid = PortalUtil.getControlPanelPlid(_group.getCompanyId());

		portletDataContext.setPlid(plid);

		portletDataContext.setPortletId(PortletKeys.PASSWORD_POLICIES_ADMIN);

		Document document = SAXReaderUtil.createDocument();

		_portletExportController.exportPortlet(
			portletDataContext, plid, document.addElement("root"), false, false,
			true, false, false);

		Assert.assertEquals(
			group.getGroupKey(), portletDataExported,
			portletDataContext.hasPrimaryKey(
				String.class,
				ExportImportPathUtil.getPortletDataPath(portletDataContext)));
	}

	@DeleteAfterTestRun
	private Group _group;

	@Inject
	private GroupLocalService _groupLocalService;

	@Inject
	private PortletExportController _portletExportController;

}