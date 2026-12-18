/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.dispatch.service.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.dispatch.executor.internal.messaging.TestDispatchTaskExecutor;
import com.liferay.dispatch.model.DispatchTrigger;
import com.liferay.dispatch.service.DispatchTriggerLocalService;
import com.liferay.dispatch.service.DispatchTriggerService;
import com.liferay.portal.kernel.model.Company;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DataGuard;
import com.liferay.portal.kernel.test.util.CompanyTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.UnicodeProperties;
import com.liferay.portal.kernel.util.UnicodePropertiesBuilder;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Alejandro Tardín
 */
@DataGuard(scope = DataGuard.Scope.METHOD)
@RunWith(Arquillian.class)
public class DispatchTriggerServiceTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Test
	public void testAddDispatchTrigger() throws Exception {
		Company company = CompanyTestUtil.addCompany();

		User user = UserTestUtil.addCompanyAdminUser(company);

		UserTestUtil.setUser(user);

		// Company administrator does not set JAVA_OPTS

		DispatchTrigger dispatchTrigger =
			_dispatchTriggerService.addDispatchTrigger(
				null, user.getUserId(),
				TestDispatchTaskExecutor.DISPATCH_TASK_EXECUTOR_TYPE_TEST,
				UnicodePropertiesBuilder.put(
					"key", "value"
				).build(),
				RandomTestUtil.randomString());

		UnicodeProperties dispatchTaskSettingsUnicodeProperties =
			dispatchTrigger.getDispatchTaskSettingsUnicodeProperties();

		Assert.assertEquals(
			"value", dispatchTaskSettingsUnicodeProperties.getProperty("key"));

		// Company administrator sets JAVA_OPTS

		try {
			_dispatchTriggerService.addDispatchTrigger(
				null, user.getUserId(),
				TestDispatchTaskExecutor.DISPATCH_TASK_EXECUTOR_TYPE_TEST,
				UnicodePropertiesBuilder.put(
					"JAVA_OPTS", RandomTestUtil.randomString()
				).build(),
				RandomTestUtil.randomString());

			Assert.fail();
		}
		catch (PrincipalException.MustBeOmniadmin principalException) {
		}
	}

	@Test
	public void testUpdateDispatchTrigger() throws Exception {
		Company company = CompanyTestUtil.addCompany();

		User user = UserTestUtil.addCompanyAdminUser(company);

		DispatchTrigger dispatchTrigger =
			_dispatchTriggerLocalService.addDispatchTrigger(
				null, user.getUserId(),
				TestDispatchTaskExecutor.DISPATCH_TASK_EXECUTOR_TYPE_TEST,
				UnicodePropertiesBuilder.put(
					"JAVA_OPTS", "-Xmx1g"
				).build(),
				RandomTestUtil.randomString(), false);

		UserTestUtil.setUser(user);

		// Company administrator changes JAVA_OPTS

		try {
			_dispatchTriggerService.updateDispatchTrigger(
				dispatchTrigger.getDispatchTriggerId(),
				UnicodePropertiesBuilder.put(
					"JAVA_OPTS", "-Xmx2g"
				).build(),
				dispatchTrigger.getName());

			Assert.fail();
		}
		catch (PrincipalException.MustBeOmniadmin principalException) {
		}

		// Company administrator keeps JAVA_OPTS

		dispatchTrigger = _dispatchTriggerService.updateDispatchTrigger(
			dispatchTrigger.getDispatchTriggerId(),
			UnicodePropertiesBuilder.put(
				"JAVA_OPTS", "-Xmx1g"
			).put(
				"key", "value"
			).build(),
			dispatchTrigger.getName());

		UnicodeProperties dispatchTaskSettingsUnicodeProperties =
			dispatchTrigger.getDispatchTaskSettingsUnicodeProperties();

		Assert.assertEquals(
			"-Xmx1g",
			dispatchTaskSettingsUnicodeProperties.getProperty("JAVA_OPTS"));
		Assert.assertEquals(
			"value", dispatchTaskSettingsUnicodeProperties.getProperty("key"));

		// Omniadmin changes JAVA_OPTS

		UserTestUtil.setUser(UserTestUtil.addOmniadminUser());

		dispatchTrigger = _dispatchTriggerService.updateDispatchTrigger(
			dispatchTrigger.getDispatchTriggerId(),
			UnicodePropertiesBuilder.put(
				"JAVA_OPTS", "-Xmx2g"
			).build(),
			dispatchTrigger.getName());

		dispatchTaskSettingsUnicodeProperties =
			dispatchTrigger.getDispatchTaskSettingsUnicodeProperties();

		Assert.assertEquals(
			"-Xmx2g",
			dispatchTaskSettingsUnicodeProperties.getProperty("JAVA_OPTS"));
	}

	@Inject
	private DispatchTriggerLocalService _dispatchTriggerLocalService;

	@Inject
	private DispatchTriggerService _dispatchTriggerService;

}