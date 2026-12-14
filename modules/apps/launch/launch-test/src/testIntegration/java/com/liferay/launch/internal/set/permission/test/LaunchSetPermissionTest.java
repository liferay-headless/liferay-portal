/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.launch.internal.set.permission.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.launch.set.permission.LaunchSetPermission;
import com.liferay.launch.test.util.BaseLaunchTestCase;
import com.liferay.object.constants.ObjectActionKeys;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.object.service.ObjectEntryService;
import com.liferay.petra.function.UnsafeRunnable;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.model.ResourceConstants;
import com.liferay.portal.kernel.model.Role;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.model.role.RoleConstants;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.security.permission.ActionKeys;
import com.liferay.portal.kernel.security.permission.PermissionCheckerFactoryUtil;
import com.liferay.portal.kernel.service.ResourcePermissionLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.test.AssertUtils;
import com.liferay.portal.kernel.test.TestInfo;
import com.liferay.portal.kernel.test.context.ContextUserReplace;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.RoleTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import java.io.Serializable;

import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Lourdes Fernández Besada
 */
@RunWith(Arquillian.class)
public class LaunchSetPermissionTest extends BaseLaunchTestCase {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Test
	@TestInfo("LPD-115787")
	public void testContains() throws Exception {
		Assert.assertFalse(
			_launchSetPermission.contains(
				PermissionCheckerFactoryUtil.create(TestPropsValues.getUser()),
				RandomTestUtil.randomLong(), ActionKeys.VIEW));

		ObjectEntry launchSetObjectEntry = _addLaunchSetObjectEntry();

		Assert.assertFalse(
			_launchSetPermission.contains(
				PermissionCheckerFactoryUtil.create(UserTestUtil.addUser()),
				launchSetObjectEntry.getObjectEntryId(), ActionKeys.VIEW));
		Assert.assertTrue(
			_launchSetPermission.contains(
				PermissionCheckerFactoryUtil.create(TestPropsValues.getUser()),
				launchSetObjectEntry.getObjectEntryId(), ActionKeys.VIEW));
	}

	@Test
	public void testLaunchEntryInheritsLaunchSetPermissions() throws Exception {
		ObjectEntry launchSetObjectEntry = _addLaunchSetObjectEntry();

		ObjectEntry launchEntryObjectEntry =
			_objectEntryLocalService.addObjectEntry(
				0, TestPropsValues.getUserId(),
				_getObjectDefinitionId("LaunchEntry"), 0,
				LocaleUtil.toLanguageId(LocaleUtil.getSiteDefault()),
				_getLaunchEntryValues(launchSetObjectEntry),
				ServiceContextTestUtil.getServiceContext());

		_role = RoleTestUtil.addRole(RoleConstants.TYPE_REGULAR);
		_user = UserTestUtil.addUser();

		_userLocalService.addRoleUser(_role.getRoleId(), _user);

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.getObjectDefinition(
				launchSetObjectEntry.getObjectDefinitionId());

		// No permission

		try (ContextUserReplace contextUserReplace = new ContextUserReplace(
				_user, PermissionCheckerFactoryUtil.create(_user))) {

			_assertMustHavePermission(
				ActionKeys.VIEW, launchSetObjectEntry, objectDefinition,
				() -> _objectEntryService.getObjectEntry(
					launchEntryObjectEntry.getObjectEntryId()));
		}

		// Update permission

		_setResourcePermissions(
			launchSetObjectEntry, objectDefinition, ActionKeys.UPDATE);

		try (ContextUserReplace contextUserReplace = new ContextUserReplace(
				_user, PermissionCheckerFactoryUtil.create(_user))) {

			Assert.assertNotNull(
				_objectEntryService.getObjectEntry(
					launchEntryObjectEntry.getObjectEntryId()));

			ObjectEntry objectEntry = _objectEntryService.addObjectEntry(
				0, _getObjectDefinitionId("LaunchEntry"), 0,
				LocaleUtil.toLanguageId(LocaleUtil.getSiteDefault()),
				_getLaunchEntryValues(launchSetObjectEntry),
				ServiceContextTestUtil.getServiceContext());

			_objectEntryService.deleteObjectEntry(
				objectEntry.getObjectEntryId());

			Assert.assertNull(
				_objectEntryLocalService.fetchObjectEntry(
					objectEntry.getObjectEntryId()));
		}

		// View permission

		_setResourcePermissions(
			launchSetObjectEntry, objectDefinition, ActionKeys.VIEW);

		try (ContextUserReplace contextUserReplace = new ContextUserReplace(
				_user, PermissionCheckerFactoryUtil.create(_user))) {

			Assert.assertNotNull(
				_objectEntryService.getObjectEntry(
					launchEntryObjectEntry.getObjectEntryId()));

			AssertUtils.assertFailure(
				PortalException.class,
				StringBundler.concat(
					"User ", _user.getUserId(), " must have ",
					ObjectActionKeys.ADD_OBJECT_ENTRY, " permission for ",
					objectDefinition.getResourceName(), StringPool.SPACE),
				() -> _objectEntryService.addObjectEntry(
					0, _getObjectDefinitionId("LaunchEntry"), 0,
					LocaleUtil.toLanguageId(LocaleUtil.getSiteDefault()),
					_getLaunchEntryValues(launchSetObjectEntry),
					ServiceContextTestUtil.getServiceContext()));
			_assertMustHavePermission(
				ActionKeys.DELETE, launchSetObjectEntry, objectDefinition,
				() -> _objectEntryService.deleteObjectEntry(
					launchEntryObjectEntry.getObjectEntryId()));
		}
	}

	private ObjectEntry _addLaunchSetObjectEntry() throws Exception {
		return addLaunchSetObjectEntry(
			HashMapBuilder.<String, Serializable>put(
				"description", RandomTestUtil.randomString()
			).put(
				"name", RandomTestUtil.randomString()
			).build());
	}

	private void _assertMustHavePermission(
			String actionId, ObjectEntry launchSetObjectEntry,
			ObjectDefinition objectDefinition,
			UnsafeRunnable<Exception> unsafeRunnable)
		throws Exception {

		AssertUtils.assertFailure(
			PrincipalException.MustHavePermission.class,
			StringBundler.concat(
				"User ", _user.getUserId(), " must have ", actionId,
				" permission for ", objectDefinition.getClassName(),
				StringPool.SPACE, launchSetObjectEntry.getHeadObjectEntryId()),
			unsafeRunnable);
	}

	private Map<String, Serializable> _getLaunchEntryValues(
		ObjectEntry launchSetObjectEntry) {

		return HashMapBuilder.<String, Serializable>put(
			"baseVersionKey", RandomTestUtil.randomString()
		).put(
			"className", RandomTestUtil.randomString()
		).put(
			"classPK", RandomTestUtil.randomInt()
		).put(
			"r_launchSetToLaunchEntries_l_launchSetId",
			launchSetObjectEntry.getObjectEntryId()
		).build();
	}

	private long _getObjectDefinitionId(String name) throws Exception {
		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.getObjectDefinition(
				TestPropsValues.getCompanyId(), name);

		return objectDefinition.getObjectDefinitionId();
	}

	private void _setResourcePermissions(
			ObjectEntry launchSetObjectEntry, ObjectDefinition objectDefinition,
			String actionId)
		throws Exception {

		_resourcePermissionLocalService.setResourcePermissions(
			TestPropsValues.getCompanyId(), objectDefinition.getClassName(),
			ResourceConstants.SCOPE_INDIVIDUAL,
			String.valueOf(launchSetObjectEntry.getObjectEntryId()),
			_role.getRoleId(), new String[] {actionId});
	}

	@Inject
	private LaunchSetPermission _launchSetPermission;

	@Inject
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Inject
	private ObjectEntryLocalService _objectEntryLocalService;

	@Inject
	private ObjectEntryService _objectEntryService;

	@Inject
	private ResourcePermissionLocalService _resourcePermissionLocalService;

	@DeleteAfterTestRun
	private Role _role;

	@DeleteAfterTestRun
	private User _user;

	@Inject
	private UserLocalService _userLocalService;

}