/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.background.task.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.document.library.constants.DLPortletKeys;
import com.liferay.document.library.kernel.service.DLFolderLocalService;
import com.liferay.exportimport.constants.ExportImportPortletKeys;
import com.liferay.exportimport.test.util.ExportImportTestUtil;
import com.liferay.layout.test.util.LayoutTestUtil;
import com.liferay.portal.background.task.model.BackgroundTask;
import com.liferay.portal.background.task.service.BackgroundTaskLocalService;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.portlet.PortletConfigFactoryUtil;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCActionCommand;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.service.PortletLocalService;
import com.liferay.portal.kernel.service.ServiceContextThreadLocal;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.servlet.SessionErrors;
import com.liferay.portal.kernel.test.TestInfo;
import com.liferay.portal.kernel.test.context.ContextUserReplace;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionRequest;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionResponse;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.JavaConstants;
import com.liferay.portal.kernel.util.ListUtil;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Jaime León Rosado
 */
@RunWith(Arquillian.class)
public class ExportImportBackgroundTaskTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Before
	public void setUp() throws Exception {
		ServiceContextThreadLocal.pushServiceContext(
			ServiceContextTestUtil.getServiceContext());

		UserTestUtil.setUser(TestPropsValues.getUser());

		_group = GroupTestUtil.addGroup();

		_layout = LayoutTestUtil.addTypePortletLayout(_group);
	}

	@After
	public void tearDown() {
		ServiceContextThreadLocal.popServiceContext();
	}

	@Test
	@TestInfo("LRQA-29297")
	public void testDeleteExportProcessDeletesLARAttachments()
		throws Exception {

		_testDeleteExportProcessDeletesLARAttachments(
			ExportImportTestUtil.exportLayoutsInBackground(_group, _layout));

		_testDeleteExportProcessDeletesLARAttachments(
			ExportImportTestUtil.exportPortletInfoInBackground(
				_group, _layout, DLPortletKeys.DOCUMENT_LIBRARY));
	}

	@Test
	@TestInfo("LPS-166514")
	public void testLARAttachmentIsDeletedAfterImport() throws Exception {
		Group importGroup = GroupTestUtil.addGroup();

		_testLARAttachmentIsDeletedAfterImport(
			ExportImportTestUtil.importLayoutsInBackground(
				importGroup,
				ExportImportTestUtil.exportLayoutsAsFile(_group, _layout)));

		_testLARAttachmentIsDeletedAfterImport(
			ExportImportTestUtil.importPortletInfoInBackground(
				_group, _layout, DLPortletKeys.DOCUMENT_LIBRARY,
				ExportImportTestUtil.exportPortletInfoAsFile(
					_group, _layout, DLPortletKeys.DOCUMENT_LIBRARY)));

		GroupTestUtil.deleteGroup(importGroup);
	}

	@Test
	public void testProcessActionWithUserWithoutPermission() throws Exception {
		User user = UserTestUtil.addUser();

		_testProcessActionWithUserWithoutPermission(
			ExportImportTestUtil.exportLayoutsInBackground(_group, _layout),
			_deleteLayoutExportBackgroundTasksMVCActionCommand, user);

		Group importGroup = GroupTestUtil.addGroup();

		_testProcessActionWithUserWithoutPermission(
			ExportImportTestUtil.importLayoutsInBackground(
				importGroup,
				ExportImportTestUtil.exportLayoutsAsFile(_group, _layout)),
			_deleteLayoutImportBackgroundTasksMVCActionCommand, user);

		GroupTestUtil.deleteGroup(importGroup);

		_userLocalService.deleteUser(user);
	}

	private void _testDeleteExportProcessDeletesLARAttachments(
			long backgroundTaskId)
		throws Exception {

		ExportImportTestUtil.assertBackgroundTaskSuccessful(backgroundTaskId);

		BackgroundTask backgroundTask =
			_backgroundTaskLocalService.getBackgroundTask(backgroundTaskId);

		Assert.assertFalse(
			ListUtil.isEmpty(backgroundTask.getAttachmentsFileEntries()));

		long attachmentsFolderId = backgroundTask.getAttachmentsFolderId();

		_backgroundTaskLocalService.deleteBackgroundTask(backgroundTaskId);

		Assert.assertNull(
			_backgroundTaskLocalService.fetchBackgroundTask(backgroundTaskId));
		Assert.assertNull(
			_dlFolderLocalService.fetchDLFolder(attachmentsFolderId));
	}

	private void _testLARAttachmentIsDeletedAfterImport(long backgroundTaskId)
		throws Exception {

		ExportImportTestUtil.assertBackgroundTaskSuccessful(backgroundTaskId);

		BackgroundTask backgroundTask =
			_backgroundTaskLocalService.getBackgroundTask(backgroundTaskId);

		Assert.assertTrue(
			ListUtil.isEmpty(backgroundTask.getAttachmentsFileEntries()));
	}

	private void _testProcessActionWithUserWithoutPermission(
			long backgroundTaskId, MVCActionCommand mvcActionCommand, User user)
		throws Exception {

		ExportImportTestUtil.assertBackgroundTaskSuccessful(backgroundTaskId);

		MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
			new MockLiferayPortletActionRequest();

		mockLiferayPortletActionRequest.setAttribute(
			JavaConstants.JAKARTA_PORTLET_CONFIG,
			PortletConfigFactoryUtil.create(
				_portletLocalService.getPortletById(
					ExportImportPortletKeys.EXPORT),
				null));
		mockLiferayPortletActionRequest.setAttribute(
			WebKeys.PORTLET_ID, ExportImportPortletKeys.EXPORT);
		mockLiferayPortletActionRequest.setParameter(
			"deleteBackgroundTaskIds", String.valueOf(backgroundTaskId));

		try (ContextUserReplace contextUserReplace = new ContextUserReplace(
				user)) {

			mvcActionCommand.processAction(
				mockLiferayPortletActionRequest,
				new MockLiferayPortletActionResponse());
		}

		Assert.assertTrue(
			SessionErrors.contains(
				mockLiferayPortletActionRequest,
				PrincipalException.MustHavePermission.class));
		Assert.assertNotNull(
			_backgroundTaskLocalService.fetchBackgroundTask(backgroundTaskId));
	}

	@Inject
	private BackgroundTaskLocalService _backgroundTaskLocalService;

	@Inject(
		filter = "mvc.command.name=/export_import/delete_layout_export_background_tasks"
	)
	private MVCActionCommand _deleteLayoutExportBackgroundTasksMVCActionCommand;

	@Inject(
		filter = "mvc.command.name=/export_import/delete_layout_import_background_tasks"
	)
	private MVCActionCommand _deleteLayoutImportBackgroundTasksMVCActionCommand;

	@Inject
	private DLFolderLocalService _dlFolderLocalService;

	@DeleteAfterTestRun
	private Group _group;

	private Layout _layout;

	@Inject
	private PortletLocalService _portletLocalService;

	@Inject
	private UserLocalService _userLocalService;

}