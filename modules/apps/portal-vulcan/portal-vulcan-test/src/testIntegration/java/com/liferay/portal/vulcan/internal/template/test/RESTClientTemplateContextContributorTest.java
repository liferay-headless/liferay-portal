/**
 * SPDX-FileCopyrightText: (c) 2024 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.portal.vulcan.internal.template.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.petra.lang.SafeCloseable;
import com.liferay.portal.configuration.test.util.CompanyConfigurationTemporarySwapper;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.security.auth.PrincipalThreadLocal;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.template.TemplateContextContributor;
import com.liferay.portal.kernel.test.ReflectionTestUtil;
import com.liferay.portal.kernel.test.TestInfo;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.HTTPTestUtil;
import com.liferay.portal.kernel.test.util.PropsValuesTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.test.util.ZipFileTestUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.Http;
import com.liferay.portal.kernel.util.PropsValues;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.kernel.zip.ZipWriter;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import jakarta.servlet.http.HttpServletRequest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;

import java.io.InputStream;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.hamcrest.CoreMatchers;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceRegistration;

/**
 * @author Alejandro Tardín
 */
@RunWith(Arquillian.class)
public class RESTClientTemplateContextContributorTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Test
	@TestInfo({"LPD-102690", "LPD-120595"})
	public void test() throws Exception {
		_testUserContextObject();

		Bundle bundle = FrameworkUtil.getBundle(
			RESTClientTemplateContextContributorTest.class);

		BundleContext bundleContext = bundle.getBundleContext();

		bundle = bundleContext.installBundle(
			RandomTestUtil.randomString(), _toInputStream());

		bundle.start();

		try {
			String friendlyUrlPath = HTTPTestUtil.invokeToJSONObject(
				JSONUtil.put(
					"name", RandomTestUtil.randomString()
				).put(
					"templateKey",
					"com.liferay.portal.vulcan.test.site.initializer"
				).put(
					"templateType", "site-initializer"
				).toString(),
				"headless-admin-site/v1.0/sites", Http.Method.POST
			).getString(
				"friendlyUrlPath"
			);

			boolean termsOfUseRequired = PropsValues.TERMS_OF_USE_REQUIRED;

			PropsValues.TERMS_OF_USE_REQUIRED = false;

			try (SafeCloseable safeCloseable =
					PropsValuesTestUtil.swapWithSafeCloseable(
						"USERS_REMINDER_QUERIES_ENABLED", false)) {

				HTTPTestUtil.customize(
				).withoutModulePath(
				).apply(
					() -> _test(friendlyUrlPath, TestPropsValues.getUser())
				);
			}
			finally {
				PropsValues.TERMS_OF_USE_REQUIRED = termsOfUseRequired;
			}

			HTTPTestUtil.customize(
			).withoutModulePath(
			).apply(
				() -> HTTPTestUtil.invokeToString(
					null, "c/portal/logout", Http.Method.GET)
			);

			HTTPTestUtil.customize(
			).withoutModulePath(
			).withGuest(
			).apply(
				() -> _test(
					friendlyUrlPath,
					_userLocalService.getGuestUser(
						TestPropsValues.getCompanyId()))
			);
		}
		finally {
			bundle.uninstall();
		}
	}

	public class TestApplication extends Application {

		@GET
		@Path("/my-user-account")
		@Produces(MediaType.APPLICATION_JSON)
		public String getMyUserAccount(
				@Context HttpServletRequest httpServletRequest)
			throws Exception {

			Map<String, Object> contextObjects =
				HashMapBuilder.<String, Object>put(
					"user", _user
				).build();

			_templateContextContributor.prepare(
				contextObjects, httpServletRequest);

			return _getMyUserAccount(contextObjects);
		}

		@GET
		@Path("/my-user-account-without-principal")
		@Produces(MediaType.APPLICATION_JSON)
		public String getMyUserAccountWithoutPrincipal(
				@Context HttpServletRequest httpServletRequest)
			throws Exception {

			Map<String, Object> contextObjects = new HashMap<>();

			_templateContextContributor.prepare(
				contextObjects, httpServletRequest);

			String name = PrincipalThreadLocal.getName();
			Object userId = httpServletRequest.getAttribute(WebKeys.USER_ID);

			PrincipalThreadLocal.setName(null, false);

			httpServletRequest.setAttribute(WebKeys.USER_ID, _user.getUserId());

			try {
				return _getMyUserAccount(contextObjects);
			}
			finally {
				PrincipalThreadLocal.setName(name, false);

				httpServletRequest.setAttribute(WebKeys.USER_ID, userId);
			}
		}

		@Override
		public Set<Object> getSingletons() {
			return Collections.singleton(this);
		}

		private String _getMyUserAccount(Map<String, Object> contextObjects) {
			return _jsonFactory.looseSerialize(
				ReflectionTestUtil.invoke(
					contextObjects.get("restClient"), "get",
					new Class<?>[] {String.class},
					"/headless-admin-user/v1.0/my-user-account"));
		}

	}

	private void _test(String friendlyUrlPath, User user) throws Exception {
		try (CompanyConfigurationTemporarySwapper
				companyConfigurationTemporarySwapper =
					new CompanyConfigurationTemporarySwapper(
						TestPropsValues.getCompanyId(),
						"com.liferay.portal.security.auto.login.basic.auth." +
							"header",
						HashMapDictionaryBuilder.<String, Object>put(
							"enabled", true
						).build())) {

			Assert.assertThat(
				HTTPTestUtil.invokeToString(
					null, "de/web" + friendlyUrlPath + "/portal-vulcan-test",
					Http.Method.GET),
				CoreMatchers.allOf(
					CoreMatchers.containsString(
						"Site Page (1st call): Portal Vulcan Test DE."),
					CoreMatchers.containsString(
						"Site Page (2nd call): Portal Vulcan Test DE.")));

			Assert.assertThat(
				HTTPTestUtil.invokeToString(
					null,
					"web" + friendlyUrlPath + "/portal-vulcan-test?pageSize=2",
					Http.Method.GET),
				CoreMatchers.allOf(
					CoreMatchers.containsString("Name: spain."),
					CoreMatchers.containsString("Page Size (default): 20."),
					CoreMatchers.containsString("Page Size (query): 1."),
					CoreMatchers.containsString(
						"User: " + user.getScreenName() + ".")));
		}
	}

	private void _testUserContextObject() throws Exception {
		_user = UserTestUtil.addUser();

		Bundle bundle = FrameworkUtil.getBundle(
			RESTClientTemplateContextContributorTest.class);

		BundleContext bundleContext = bundle.getBundleContext();

		ServiceRegistration<Application> serviceRegistration =
			bundleContext.registerService(
				Application.class, new TestApplication(),
				HashMapDictionaryBuilder.<String, Object>put(
					"liferay.auth.verifier", true
				).put(
					"liferay.jackson", false
				).put(
					"liferay.oauth2", false
				).put(
					"osgi.jaxrs.application.base", "/test"
				).put(
					"osgi.jaxrs.extension.select",
					"(osgi.jaxrs.name=Liferay.Vulcan)"
				).build());

		try {
			Assert.assertEquals(
				TestPropsValues.getUserId(),
				HTTPTestUtil.invokeToJSONObject(
					null, "test/my-user-account", Http.Method.GET
				).getLong(
					"id"
				));

			User guestUser = _userLocalService.getGuestUser(
				TestPropsValues.getCompanyId());

			Assert.assertEquals(
				guestUser.getUserId(),
				HTTPTestUtil.invokeToJSONObject(
					null, "test/my-user-account-without-principal",
					Http.Method.GET
				).getLong(
					"id"
				));
		}
		finally {
			serviceRegistration.unregister();
		}
	}

	private InputStream _toInputStream() throws Exception {
		String basePath =
			"com/liferay/portal/vulcan/internal/template/test/dependencies" +
				"/site-initializer/";

		return ZipFileTestUtil.toInputStream(
			basePath,
			FrameworkUtil.getBundle(
				RESTClientTemplateContextContributorTest.class),
			new ZipWriter());
	}

	@Inject
	private JSONFactory _jsonFactory;

	@Inject(filter = "template.context.keys=restClient")
	private TemplateContextContributor _templateContextContributor;

	@DeleteAfterTestRun
	private User _user;

	@Inject
	private UserLocalService _userLocalService;

}