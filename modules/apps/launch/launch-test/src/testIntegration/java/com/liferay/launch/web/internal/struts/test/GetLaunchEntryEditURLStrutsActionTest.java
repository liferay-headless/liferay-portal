/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.launch.web.internal.struts.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.journal.constants.JournalFolderConstants;
import com.liferay.journal.model.JournalArticle;
import com.liferay.journal.test.util.JournalTestUtil;
import com.liferay.layout.test.util.ContentLayoutTestUtil;
import com.liferay.layout.test.util.LayoutTestUtil;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.ServiceContextThreadLocal;
import com.liferay.portal.kernel.struts.StrutsAction;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.kernel.workflow.WorkflowConstants;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import jakarta.servlet.http.HttpServletResponse;

import java.io.Serializable;

import java.util.Map;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * @author Lourdes Fernández Besada
 */
@RunWith(Arquillian.class)
public class GetLaunchEntryEditURLStrutsActionTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		_group = GroupTestUtil.addGroup();

		ServiceContextThreadLocal.pushServiceContext(
			ServiceContextTestUtil.getServiceContext(
				_group.getGroupId(), TestPropsValues.getUserId()));

		_journalArticle = JournalTestUtil.addArticle(
			_group.getGroupId(),
			JournalFolderConstants.DEFAULT_PARENT_FOLDER_ID);
	}

	@After
	public void tearDown() {
		ServiceContextThreadLocal.popServiceContext();
	}

	@Test
	public void testExecute() throws Exception {
		Map<String, Serializable> values = _addLaunchEntryObjectEntryValues();

		JSONObject jsonObject = _jsonFactory.createJSONObject(
			_testExecute(
				JournalArticle.class.getName(),
				_journalArticle.getResourcePrimKey(),
				MapUtil.getLong(values, "draftId"),
				MapUtil.getLong(
					values, "r_launchSetToLaunchEntries_l_launchSetId"),
				HttpServletResponse.SC_OK));

		Assert.assertTrue(
			jsonObject.toString(),
			Validator.isNotNull(jsonObject.getString("editURL")));

		_testExecute(
			RandomTestUtil.randomString(), RandomTestUtil.randomLong(),
			RandomTestUtil.randomLong(), RandomTestUtil.randomLong(),
			HttpServletResponse.SC_NOT_FOUND);
		_testExecute(
			JournalArticle.class.getName(),
			_journalArticle.getResourcePrimKey(), RandomTestUtil.randomLong(),
			RandomTestUtil.randomLong(), HttpServletResponse.SC_NOT_FOUND);
	}

	private Map<String, Serializable> _addLaunchEntryObjectEntryValues()
		throws Exception {

		ObjectEntry launchSetObjectEntry = _addObjectEntry(
			"LaunchSet",
			HashMapBuilder.<String, Serializable>put(
				"description", RandomTestUtil.randomString()
			).put(
				"name", RandomTestUtil.randomString()
			).build(),
			WorkflowConstants.ACTION_SAVE_DRAFT);

		return _addLaunchEntryObjectEntryValues(
			launchSetObjectEntry.getObjectEntryId());
	}

	private Map<String, Serializable> _addLaunchEntryObjectEntryValues(
			long launchSetId)
		throws Exception {

		ObjectEntry launchEntryObjectEntry = _addObjectEntry(
			"LaunchEntry",
			HashMapBuilder.<String, Serializable>put(
				"baseVersionKey", String.valueOf(_journalArticle.getVersion())
			).put(
				"className", JournalArticle.class.getName()
			).put(
				"classPK", _journalArticle.getResourcePrimKey()
			).put(
				"r_launchSetToLaunchEntries_l_launchSetId", launchSetId
			).build(),
			WorkflowConstants.ACTION_PUBLISH);

		return launchEntryObjectEntry.getValues();
	}

	private ObjectEntry _addObjectEntry(
			String objectDefinitionName, Map<String, Serializable> values,
			int workflowAction)
		throws Exception {

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.getObjectDefinition(
				TestPropsValues.getCompanyId(), objectDefinitionName);

		ServiceContext serviceContext =
			ServiceContextTestUtil.getServiceContext(
				_group.getGroupId(), TestPropsValues.getUserId());

		serviceContext.setWorkflowAction(workflowAction);

		return _objectEntryLocalService.addObjectEntry(
			0, TestPropsValues.getUserId(),
			objectDefinition.getObjectDefinitionId(), 0,
			LocaleUtil.toLanguageId(LocaleUtil.getSiteDefault()), values,
			serviceContext);
	}

	private MockHttpServletRequest _getMockHttpServletRequest(
			String className, long classPK, long draftId, long launchSetId)
		throws Exception {

		MockHttpServletRequest mockHttpServletRequest =
			new MockHttpServletRequest();

		mockHttpServletRequest.setAttribute(
			WebKeys.THEME_DISPLAY,
			ContentLayoutTestUtil.getThemeDisplay(
				_companyLocalService.getCompany(_group.getCompanyId()), _group,
				LayoutTestUtil.addTypePortletLayout(_group)));

		mockHttpServletRequest.setParameter("className", className);
		mockHttpServletRequest.setParameter("classPK", String.valueOf(classPK));
		mockHttpServletRequest.setParameter("draftId", String.valueOf(draftId));
		mockHttpServletRequest.setParameter(
			"launchSetId", String.valueOf(launchSetId));
		mockHttpServletRequest.setParameter("redirect", _REDIRECT);

		return mockHttpServletRequest;
	}

	private String _testExecute(
			String className, long classPK, long draftId, long launchSetId,
			int status)
		throws Exception {

		MockHttpServletResponse mockHttpServletResponse =
			new MockHttpServletResponse();

		_strutsAction.execute(
			_getMockHttpServletRequest(
				className, classPK, draftId, launchSetId),
			mockHttpServletResponse);

		Assert.assertEquals(status, mockHttpServletResponse.getStatus());

		return mockHttpServletResponse.getContentAsString();
	}

	private static final String _REDIRECT =
		"/group/control_panel/manage?p_p_id=" +
			"com_liferay_launch_web_portlet_LaunchPortlet";

	@Inject
	private CompanyLocalService _companyLocalService;

	private Group _group;
	private JournalArticle _journalArticle;

	@Inject
	private JSONFactory _jsonFactory;

	@Inject
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Inject
	private ObjectEntryLocalService _objectEntryLocalService;

	@Inject(
		filter = "component.name=com.liferay.launch.web.internal.struts.GetLaunchEntryEditURLStrutsAction"
	)
	private StrutsAction _strutsAction;

}