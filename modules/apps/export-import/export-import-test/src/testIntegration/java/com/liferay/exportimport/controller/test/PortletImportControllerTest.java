/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.controller.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.exportimport.controller.PortletImportController;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationSettingsMapFactoryUtil;
import com.liferay.exportimport.kernel.configuration.constants.ExportImportConfigurationConstants;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.exportimport.kernel.lar.PortletDataContextFactoryUtil;
import com.liferay.exportimport.kernel.lar.PortletDataHandlerKeys;
import com.liferay.exportimport.kernel.model.ExportImportConfiguration;
import com.liferay.exportimport.kernel.service.ExportImportConfigurationLocalService;
import com.liferay.exportimport.kernel.service.ExportImportLocalService;
import com.liferay.layout.test.util.LayoutTestUtil;
import com.liferay.petra.function.transform.TransformUtil;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.GroupConstants;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.model.PasswordPolicy;
import com.liferay.portal.kernel.model.ResourceConstants;
import com.liferay.portal.kernel.model.Role;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.model.role.RoleConstants;
import com.liferay.portal.kernel.security.permission.ActionKeys;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.PasswordPolicyLocalService;
import com.liferay.portal.kernel.service.PortletPreferencesLocalService;
import com.liferay.portal.kernel.service.ResourcePermissionLocalService;
import com.liferay.portal.kernel.test.AssertUtils;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.RoleTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.util.FileUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.KeyValuePair;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.kernel.util.PortletKeys;
import com.liferay.portal.kernel.xml.Element;
import com.liferay.portal.kernel.xml.SAXReaderUtil;
import com.liferay.portal.kernel.zip.ZipReader;
import com.liferay.portal.kernel.zip.ZipWriter;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portlet.passwordpoliciesadmin.util.test.PasswordPolicyTestUtil;

import jakarta.portlet.PortletPreferences;

import java.io.File;

import java.util.Collections;
import java.util.List;
import java.util.Map;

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
public class PortletImportControllerTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Before
	public void setUp() throws Exception {
		_group = GroupTestUtil.addGroup();

		_portletDataContext =
			PortletDataContextFactoryUtil.createPreparePortletDataContext(
				_group.getCompanyId(), _group.getGroupId(), null, null);
	}

	@Test
	public void testDeletePortletDataPortalLevel() throws Exception {
		_passwordPolicy = PasswordPolicyTestUtil.addPasswordPolicy(
			ServiceContextTestUtil.getServiceContext(_group.getGroupId()));

		Layout layout = LayoutTestUtil.addTypePortletLayout(_group);

		_deletePortletData(_group.getGroupId(), layout.getPlid());

		Assert.assertNotNull(
			_passwordPolicyLocalService.fetchPasswordPolicy(
				_passwordPolicy.getPasswordPolicyId()));

		Group companyGroup = _groupLocalService.getCompanyGroup(
			_group.getCompanyId());

		_deletePortletData(companyGroup.getGroupId(), layout.getPlid());

		Assert.assertNull(
			_passwordPolicyLocalService.fetchPasswordPolicy(
				_passwordPolicy.getPasswordPolicyId()));
	}

	@Test
	public void testImportDataDeletionsPortalLevel() throws Exception {
		Group controlPanelGroup = _groupLocalService.getGroup(
			_group.getCompanyId(), GroupConstants.CONTROL_PANEL);
		long controlPanelPlid = PortalUtil.getControlPanelPlid(
			_group.getCompanyId());
		Map<String, String[]> parameterMap = HashMapBuilder.put(
			PortletDataHandlerKeys.DELETIONS,
			new String[] {Boolean.TRUE.toString()}
		).build();
		User user = TestPropsValues.getUser();

		File file = _exportImportLocalService.exportPortletInfoAsFile(
			_exportImportConfigurationLocalService.
				addDraftExportImportConfiguration(
					user.getUserId(),
					ExportImportConfigurationConstants.TYPE_EXPORT_PORTLET,
					ExportImportConfigurationSettingsMapFactoryUtil.
						buildExportPortletSettingsMap(
							user, controlPanelPlid,
							controlPanelGroup.getGroupId(), PortletKeys.EXPANDO,
							parameterMap, RandomTestUtil.randomString())));

		try {
			ExportImportConfiguration exportImportConfiguration =
				_exportImportConfigurationLocalService.
					addDraftExportImportConfiguration(
						user.getUserId(),
						ExportImportConfigurationConstants.TYPE_IMPORT_PORTLET,
						ExportImportConfigurationSettingsMapFactoryUtil.
							buildImportPortletSettingsMap(
								user, controlPanelPlid, _group.getGroupId(),
								PortletKeys.EXPANDO, parameterMap));

			AssertUtils.assertFailure(
				PortalException.class,
				"Unable to import a company scoped element into a site group",
				() -> _portletImportController.importDataDeletions(
					exportImportConfiguration, file));
		}
		finally {
			FileUtil.delete(file);
		}
	}

	@Test
	public void testImportPortletDataPortalLevel() throws Exception {
		_role = RoleTestUtil.addRole(RoleConstants.TYPE_REGULAR);

		List<String> portalResourcePermissionStrings =
			_getPortalResourcePermissionStrings();

		AssertUtils.assertFailure(
			PortalException.class,
			"Unable to import a company scoped element into a site group",
			() -> _importPortletData(_group.getGroupId()));

		Assert.assertEquals(
			portalResourcePermissionStrings,
			_getPortalResourcePermissionStrings());
	}

	@Test
	public void testImportServicePortletPreferences() throws Exception {
		_testImportServicePortletPreferencesCompanyOwner();
		_testImportServicePortletPreferencesGroupOwner();
		_testImportServicePortletPreferencesUserOwner();
	}

	private void _deletePortletData(long groupId, long plid) throws Exception {
		PortletDataContext portletDataContext =
			PortletDataContextFactoryUtil.createPreparePortletDataContext(
				_group.getCompanyId(), groupId, null, null);

		portletDataContext.setPlid(plid);
		portletDataContext.setPortletId(PortletKeys.PASSWORD_POLICIES_ADMIN);

		_portletImportController.deletePortletData(portletDataContext);
	}

	private List<String> _getPortalResourcePermissionStrings() {
		return TransformUtil.transform(
			_resourcePermissionLocalService.getResourcePermissions(
				_group.getCompanyId(), PortletKeys.PORTAL,
				ResourceConstants.SCOPE_INDIVIDUAL,
				String.valueOf(_group.getCompanyId())),
			resourcePermission -> StringBundler.concat(
				resourcePermission.getRoleId(), StringPool.COLON,
				resourcePermission.getActionIds()));
	}

	private void _importPortletData(long groupId) throws Exception {
		ZipWriter zipWriter = new ZipWriter();

		zipWriter.addEntry(
			"/manifest.xml",
			StringBundler.concat(
				"<root><header company-id=\"", _group.getCompanyId(),
				"\" /></root>"));
		zipWriter.addEntry("/portlet-data.xml", "<users-admin-data />");

		zipWriter.finish();

		PortletDataContext portletDataContext =
			PortletDataContextFactoryUtil.createImportPortletDataContext(
				_group.getCompanyId(), groupId,
				HashMapBuilder.put(
					PortletDataHandlerKeys.PERMISSIONS,
					new String[] {Boolean.TRUE.toString()}
				).build(),
				null, new ZipReader(zipWriter.getFile()));

		portletDataContext.addPermissions(
			PortletKeys.PORTAL, _group.getCompanyId(),
			Collections.singletonList(
				new KeyValuePair(
					_role.getName(), ActionKeys.ADD_ORGANIZATION)));
		portletDataContext.setPlid(
			PortalUtil.getControlPanelPlid(_group.getCompanyId()));
		portletDataContext.setPortletId(PortletKeys.USERS_ADMIN);

		Element portletDataElement = SAXReaderUtil.createElement(
			"portlet-data");

		portletDataElement.addAttribute("path", "/portlet-data.xml");

		_portletImportController.importPortletData(
			portletDataContext, portletDataElement);
	}

	private void _importServicePortletPreferences(
			long ownerId, int ownerType, String serviceName)
		throws Exception {

		Element serviceElement = SAXReaderUtil.createElement(
			"portlet-preferences");

		serviceElement.addAttribute("owner-id", String.valueOf(ownerId));
		serviceElement.addAttribute("owner-type", String.valueOf(ownerType));
		serviceElement.addAttribute("service-name", serviceName);

		Element preferenceElement = serviceElement.addElement("preference");

		Element nameElement = preferenceElement.addElement("name");

		nameElement.addText("name");

		Element valueElement = preferenceElement.addElement("value");

		valueElement.addText("value");

		_portletImportController.importServicePortletPreferences(
			_portletDataContext, serviceElement);
	}

	private void _testImportServicePortletPreferencesCompanyOwner()
		throws Exception {

		String serviceName = RandomTestUtil.randomString();

		_importServicePortletPreferences(
			_group.getCompanyId(), PortletKeys.PREFS_OWNER_TYPE_COMPANY,
			serviceName);

		Assert.assertNull(
			_portletPreferencesLocalService.fetchPortletPreferences(
				_group.getCompanyId(), PortletKeys.PREFS_OWNER_TYPE_COMPANY,
				PortletKeys.PREFS_PLID_SHARED, serviceName));
	}

	private void _testImportServicePortletPreferencesGroupOwner()
		throws Exception {

		String serviceName = RandomTestUtil.randomString();

		_importServicePortletPreferences(
			RandomTestUtil.randomLong(), PortletKeys.PREFS_OWNER_TYPE_GROUP,
			serviceName);

		PortletPreferences portletPreferences =
			_portletPreferencesLocalService.getStrictPreferences(
				_group.getCompanyId(), _group.getGroupId(),
				PortletKeys.PREFS_OWNER_TYPE_GROUP,
				PortletKeys.PREFS_PLID_SHARED, serviceName);

		Assert.assertEquals(
			"value", portletPreferences.getValue("name", StringPool.BLANK));
	}

	private void _testImportServicePortletPreferencesUserOwner()
		throws Exception {

		String serviceName = RandomTestUtil.randomString();

		_importServicePortletPreferences(
			TestPropsValues.getUserId(), PortletKeys.PREFS_OWNER_TYPE_USER,
			serviceName);

		Assert.assertNull(
			_portletPreferencesLocalService.fetchPortletPreferences(
				TestPropsValues.getUserId(), PortletKeys.PREFS_OWNER_TYPE_USER,
				PortletKeys.PREFS_PLID_SHARED, serviceName));
	}

	@Inject
	private ExportImportConfigurationLocalService
		_exportImportConfigurationLocalService;

	@Inject
	private ExportImportLocalService _exportImportLocalService;

	@DeleteAfterTestRun
	private Group _group;

	@Inject
	private GroupLocalService _groupLocalService;

	@DeleteAfterTestRun
	private PasswordPolicy _passwordPolicy;

	@Inject
	private PasswordPolicyLocalService _passwordPolicyLocalService;

	private PortletDataContext _portletDataContext;

	@Inject
	private PortletImportController _portletImportController;

	@Inject
	private PortletPreferencesLocalService _portletPreferencesLocalService;

	@Inject
	private ResourcePermissionLocalService _resourcePermissionLocalService;

	@DeleteAfterTestRun
	private Role _role;

}