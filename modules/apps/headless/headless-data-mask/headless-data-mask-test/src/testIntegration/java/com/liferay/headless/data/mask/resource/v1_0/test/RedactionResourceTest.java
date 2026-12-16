/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.headless.data.mask.resource.v1_0.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.headless.data.mask.client.dto.v1_0.Redaction;
import com.liferay.headless.data.mask.client.problem.Problem;
import com.liferay.headless.data.mask.client.resource.v1_0.RedactionResource;
import com.liferay.headless.data.mask.test.util.DataMaskTestUtil;
import com.liferay.object.constants.ObjectActionKeys;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.portal.kernel.model.ResourceConstants;
import com.liferay.portal.kernel.model.Role;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.model.role.RoleConstants;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.RoleTestUtil;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.test.rule.Inject;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Jose Luis Navarro
 */
@RunWith(Arquillian.class)
public class RedactionResourceTest extends BaseRedactionResourceTestCase {

	@Before
	@Override
	public void setUp() throws Exception {
		super.setUp();

		DataMaskTestUtil.processBatchEngineUnits();
	}

	@Override
	@Test
	public void testGetRedaction() throws Exception {
		Redaction redaction = redactionResource.getRedaction(
			"\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b",
			"(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})\\.\\d{1,3}", "$1.0/24",
			"Connected from 192.168.1.42");

		Assert.assertNull(redaction.getError());
		Assert.assertEquals(
			"Connected from 192.168.1.0/24", redaction.getOutput());

		redaction = redactionResource.getRedaction(
			"[unclosed", null, "[REDACTED]", "anything");

		Assert.assertNotNull(redaction.getError());
		Assert.assertEquals("anything", redaction.getOutput());

		redaction = redactionResource.getRedaction(
			"\\b[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}\\b",
			"[unclosed", "[REDACTED]", "example@example.com");

		Assert.assertNotNull(redaction.getError());
		Assert.assertEquals("example@example.com", redaction.getOutput());

		String catastrophicText = "a".repeat(40);

		redaction = redactionResource.getRedaction(
			"(.*a){40}", null, RandomTestUtil.randomString(), catastrophicText);

		Assert.assertNotNull(redaction.getError());
		Assert.assertEquals(catastrophicText, redaction.getOutput());

		Problem.ProblemException problemException = Assert.assertThrows(
			Problem.ProblemException.class,
			() -> redactionResource.getRedaction(
				null, null, RandomTestUtil.randomString(),
				RandomTestUtil.randomString()));

		Problem problem = problemException.getProblem();

		Assert.assertEquals("BAD_REQUEST", problem.getStatus());
		Assert.assertEquals(
			"getRedaction.arg0 must not be null\n", problem.getTitle());

		problemException = Assert.assertThrows(
			Problem.ProblemException.class,
			() -> redactionResource.getRedaction(
				RandomTestUtil.randomString(), null, null,
				RandomTestUtil.randomString()));

		problem = problemException.getProblem();

		Assert.assertEquals("BAD_REQUEST", problem.getStatus());
		Assert.assertEquals(
			"getRedaction.arg2 must not be null\n", problem.getTitle());

		problemException = Assert.assertThrows(
			Problem.ProblemException.class,
			() -> redactionResource.getRedaction(
				RandomTestUtil.randomString(), null,
				RandomTestUtil.randomString(), null));

		problem = problemException.getProblem();

		Assert.assertEquals("BAD_REQUEST", problem.getStatus());
		Assert.assertEquals(
			"getRedaction.arg3 must not be null\n", problem.getTitle());

		_testGetRedactionWithAddObjectEntryPermission();
		_testGetRedactionWithoutAddObjectEntryPermission();
	}

	private RedactionResource _getRedactionResource(User user)
		throws Exception {

		String password = RandomTestUtil.randomString();

		_userLocalService.updatePassword(
			user.getUserId(), password, password, false, true);

		return RedactionResource.builder(
		).authentication(
			user.getEmailAddress(), password
		).endpoint(
			testCompany.getVirtualHostname(),
			PortalUtil.getPortalServerPort(false), "http"
		).locale(
			LocaleUtil.getDefault()
		).build();
	}

	private void _testGetRedactionWithAddObjectEntryPermission()
		throws Exception {

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.
				getObjectDefinitionByExternalReferenceCode(
					"L_DATA_MASK", testCompany.getCompanyId());
		Role role = RoleTestUtil.addRole(RoleConstants.TYPE_REGULAR);

		RoleTestUtil.addResourcePermission(
			role, objectDefinition.getResourceName(),
			ResourceConstants.SCOPE_COMPANY,
			String.valueOf(testCompany.getCompanyId()),
			ObjectActionKeys.ADD_OBJECT_ENTRY);

		User user = UserTestUtil.addUser(testGroup.getGroupId());

		_userLocalService.addRoleUser(role.getRoleId(), user);

		RedactionResource redactionResource = _getRedactionResource(user);

		Redaction redaction = redactionResource.getRedaction(
			"secret", null, "[REDACTED]", "The value is secret.");

		Assert.assertNull(redaction.getError());
		Assert.assertEquals("The value is [REDACTED].", redaction.getOutput());

		redaction = redactionResource.getRedaction(
			"[unclosed", null, "[REDACTED]", "anything");

		Assert.assertNotNull(redaction.getError());
		Assert.assertEquals("anything", redaction.getOutput());
	}

	private void _testGetRedactionWithoutAddObjectEntryPermission()
		throws Exception {

		RedactionResource redactionResource = _getRedactionResource(
			UserTestUtil.addUser(testGroup.getGroupId()));

		assertHttpResponseStatusCode(
			404,
			redactionResource.getRedactionHttpResponse(
				RandomTestUtil.randomString(), null,
				RandomTestUtil.randomString(), RandomTestUtil.randomString()));
	}

	@Inject
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Inject
	private UserLocalService _userLocalService;

}