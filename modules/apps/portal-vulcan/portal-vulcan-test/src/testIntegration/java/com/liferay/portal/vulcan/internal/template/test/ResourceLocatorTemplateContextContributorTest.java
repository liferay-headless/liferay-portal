/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.portal.vulcan.internal.template.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.petra.function.UnsafeSupplierValue;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.template.TemplateContextContributor;
import com.liferay.portal.kernel.test.TestInfo;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;
import com.liferay.portal.vulcan.resource.locator.ResourceLocator;

import jakarta.servlet.http.HttpServletRequest;

import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceRegistration;

import org.springframework.mock.web.MockHttpServletRequest;

/**
 * @author Adolfo Pérez
 */
@RunWith(Arquillian.class)
public class ResourceLocatorTemplateContextContributorTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Test
	@TestInfo("LPD-120595")
	public void test() throws Exception {
		_user = UserTestUtil.addUser();

		Bundle bundle = FrameworkUtil.getBundle(
			ResourceLocatorTemplateContextContributorTest.class);

		BundleContext bundleContext = bundle.getBundleContext();

		ServiceRegistration<?> serviceRegistration =
			bundleContext.registerService(
				TestResource.Factory.class, new TestResourceFactoryImpl(),
				MapUtil.singletonDictionary(
					"resource.locator.key", "/test/v1.0/Test"));

		try {
			MockHttpServletRequest mockHttpServletRequest =
				new MockHttpServletRequest();

			mockHttpServletRequest.setAttribute(WebKeys.USER, _user);

			Map<String, Object> contextObjects = new HashMap<>();

			_templateContextContributor.prepare(
				contextObjects, mockHttpServletRequest);

			UnsafeSupplierValue<ResourceLocator, Exception>
				resourceLocatorUnsafeSupplierValue =
					(UnsafeSupplierValue<ResourceLocator, Exception>)
						contextObjects.get("resourceLocator");

			ResourceLocator resourceLocator =
				resourceLocatorUnsafeSupplierValue.getValue();

			User user = (User)resourceLocator.locate("/test/v1.0", "Test");

			Assert.assertEquals(TestPropsValues.getUserId(), user.getUserId());
		}
		finally {
			serviceRegistration.unregister();
		}
	}

	@Inject(filter = "template.context.keys=resourceLocator")
	private TemplateContextContributor _templateContextContributor;

	@DeleteAfterTestRun
	private User _user;

	private static class TestResourceFactoryImpl
		implements TestResource.Factory {

		@Override
		public TestResource.Builder create() {
			return new TestResource.Builder() {

				@Override
				public User build() {
					return _user;
				}

				@Override
				public TestResource.Builder httpServletRequest(
					HttpServletRequest httpServletRequest) {

					return this;
				}

				@Override
				public TestResource.Builder user(User user) {
					_user = user;

					return this;
				}

				private User _user;

			};
		}

	}

	private interface TestResource {

		public interface Builder {

			public User build();

			public Builder httpServletRequest(
				HttpServletRequest httpServletRequest);

			public Builder user(User user);

		}

		public interface Factory {

			public Builder create();

		}

	}

}