/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.portal.servlet.filters.requestbodymaxsize.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.petra.lang.SafeCloseable;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.servlet.HttpHeaders;
import com.liferay.portal.kernel.test.util.HTTPTestUtil;
import com.liferay.portal.kernel.test.util.PropsValuesTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.util.Base64;
import com.liferay.portal.kernel.util.ContentTypes;
import com.liferay.portal.kernel.util.Http;
import com.liferay.portal.kernel.util.HttpUtil;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.kernel.util.PropsValues;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import jakarta.servlet.http.HttpServletResponse;

import java.io.OutputStream;

import java.net.HttpURLConnection;
import java.net.URL;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Alejandro Tardín
 */
@RunWith(Arquillian.class)
public class RequestBodyMaxSizeFilterTest {

	@ClassRule
	@Rule
	public static final LiferayIntegrationTestRule liferayIntegrationTestRule =
		new LiferayIntegrationTestRule();

	@Test
	public void testProcessFilter() throws Exception {
		try (SafeCloseable safeCloseable1 =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_BATCH_MAX_SIZE", 4000L);
			SafeCloseable safeCloseable2 =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_GUEST_MAX_SIZE", 1000L);
			SafeCloseable safeCloseable3 =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_SIGNED_IN_MAX_SIZE", 2000L)) {

			_testProcessFilterWithBatch();
			_testProcessFilterWithGraphQL();
			_testProcessFilterWithHeadless();
			_testProcessFilterWithJSONWebService();
		}
	}

	private String _getBody(int length) {
		return JSONUtil.put(
			"name", RandomTestUtil.randomString(length)
		).toString();
	}

	private String _getCSV(String externalReferenceCode, int length) {
		return StringBundler.concat(
			"description,externalReferenceCode,name\n",
			RandomTestUtil.randomString(length), ",", externalReferenceCode,
			",", RandomTestUtil.randomString(), "\n");
	}

	private String _getGraphQLBody(int length) {
		return JSONUtil.put(
			"query", "{__typename}"
		).put(
			"variables", JSONUtil.put("x", RandomTestUtil.randomString(length))
		).toString();
	}

	private int _invokeChunkedToHttpCode(
			String body, String contentType, String credentials, String path)
		throws Exception {

		URL url = new URL(
			StringBundler.concat(
				"http://localhost:", PortalUtil.getPortalServerPort(false), "/",
				path));

		HttpURLConnection httpURLConnection =
			(HttpURLConnection)url.openConnection();

		httpURLConnection.setChunkedStreamingMode(100);
		httpURLConnection.setDoOutput(true);
		httpURLConnection.setRequestMethod(Http.Method.POST.name());
		httpURLConnection.setRequestProperty(
			HttpHeaders.CONTENT_TYPE, contentType);

		if (credentials != null) {
			httpURLConnection.setRequestProperty(
				HttpHeaders.AUTHORIZATION,
				"Basic " + Base64.encode(credentials.getBytes()));
		}

		try (OutputStream outputStream = httpURLConnection.getOutputStream()) {
			outputStream.write(body.getBytes(StringPool.UTF8));
		}

		return httpURLConnection.getResponseCode();
	}

	private int _invokeToHttpCode(String body, String contentType, String path)
		throws Exception {

		Http.Options options = new Http.Options();

		options.addHeader(HttpHeaders.CONTENT_TYPE, contentType);
		options.setBody(body, contentType, StringPool.UTF8);
		options.setLocation(
			StringBundler.concat(
				"http://localhost:", PortalUtil.getPortalServerPort(false), "/",
				path));
		options.setMethod(Http.Method.POST);

		HttpUtil.URLtoString(options);

		Http.Response response = options.getResponse();

		return response.getResponseCode();
	}

	private void _testProcessFilterWithBatch() throws Exception {
		Assert.assertEquals(
			HttpServletResponse.SC_BAD_REQUEST,
			HTTPTestUtil.invokeToHttpCode(
				"[{", "headless-admin-user/v1.0/accounts/batch",
				Http.Method.POST));
		Assert.assertEquals(
			HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
			HTTPTestUtil.invokeToHttpCode(
				JSONUtil.putAll(
					JSONUtil.put("name", RandomTestUtil.randomString(5000))
				).toString(),
				"headless-admin-user/v1.0/accounts/batch", Http.Method.POST));

		String externalReferenceCode = RandomTestUtil.randomString();

		String json = JSONUtil.put(
			"items",
			JSONUtil.putAll(
				JSONUtil.put(
					"externalReferenceCode", externalReferenceCode
				).put(
					"name", RandomTestUtil.randomString()
				))
		).toString();

		JSONObject jsonObject = HTTPTestUtil.invokeToJSONObject(
			json + StringPool.SPACE.repeat(3000),
			"headless-admin-user/v1.0/accounts/batch", Http.Method.POST);

		long importTaskId = jsonObject.getLong("id");

		Assert.assertNotEquals(0, importTaskId);

		_waitForImportTask(
			"headless-batch-engine/v1.0/import-task/" + importTaskId);

		Assert.assertEquals(
			HttpServletResponse.SC_NO_CONTENT,
			HTTPTestUtil.invokeToHttpCode(
				null,
				"headless-admin-user/v1.0/accounts/by-external-reference-code" +
					"/" + externalReferenceCode,
				Http.Method.DELETE));

		String credentials =
			"test@liferay.com:" + PropsValues.DEFAULT_ADMIN_PASSWORD;
		String importTaskExternalReferenceCode1 = RandomTestUtil.randomString();

		try (SafeCloseable safeCloseable1 =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_BATCH_MAX_SIZE", 40000L);
			SafeCloseable safeCloseable2 =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_SIGNED_IN_MAX_SIZE", 20000L)) {

			Assert.assertEquals(
				HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
				_invokeChunkedToHttpCode(
					_getCSV(RandomTestUtil.randomString(), 50000), "text/csv",
					credentials,
					StringBundler.concat(
						"o/headless-batch-engine/v1.0/import-task",
						"/com.liferay.headless.admin.user.dto.v1_0.Account",
						"?externalReferenceCode=",
						importTaskExternalReferenceCode1)));
		}

		Assert.assertEquals(
			HttpServletResponse.SC_NOT_FOUND,
			HTTPTestUtil.invokeToHttpCode(
				null,
				"headless-batch-engine/v1.0/import-task" +
					"/by-external-reference-code/" +
						importTaskExternalReferenceCode1,
				Http.Method.GET));

		externalReferenceCode = RandomTestUtil.randomString();
		String importTaskExternalReferenceCode2 = RandomTestUtil.randomString();

		Assert.assertEquals(
			HttpServletResponse.SC_OK,
			_invokeChunkedToHttpCode(
				_getCSV(externalReferenceCode, 3000), "text/csv", credentials,
				StringBundler.concat(
					"o/headless-batch-engine/v1.0/import-task",
					"/com.liferay.headless.admin.user.dto.v1_0.Account",
					"?externalReferenceCode=",
					importTaskExternalReferenceCode2)));

		_waitForImportTask(
			"headless-batch-engine/v1.0/import-task" +
				"/by-external-reference-code/" +
					importTaskExternalReferenceCode2);

		Assert.assertEquals(
			HttpServletResponse.SC_NO_CONTENT,
			HTTPTestUtil.invokeToHttpCode(
				null,
				"headless-admin-user/v1.0/accounts/by-external-reference-code" +
					"/" + externalReferenceCode,
				Http.Method.DELETE));
	}

	private void _testProcessFilterWithGraphQL() throws Exception {
		HTTPTestUtil.customize(
		).withGuest(
		).apply(
			() -> {
				Assert.assertEquals(
					HttpServletResponse.SC_OK,
					HTTPTestUtil.invokeToHttpCode(
						_getGraphQLBody(1), "graphql", Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					HTTPTestUtil.invokeToHttpCode(
						_getGraphQLBody(1000), "graphql", Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeChunkedToHttpCode(
						_getGraphQLBody(1000), ContentTypes.APPLICATION_JSON,
						null, "o/graphql"));
				Assert.assertEquals(
					HttpServletResponse.SC_OK,
					_invokeToHttpCode(
						_getGraphQLBody(1), ContentTypes.APPLICATION_JSON,
						"en/o/graphql"));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						_getGraphQLBody(1000),
						"Multipart/form-data; boundary=" +
							RandomTestUtil.randomString(),
						"o/graphql"));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						_getGraphQLBody(1000), ContentTypes.APPLICATION_JSON,
						"en/o/graphql"));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						_getGraphQLBody(1000),
						ContentTypes.MULTIPART_MIXED + "; boundary=" +
							RandomTestUtil.randomString(),
						"o/graphql"));
			}
		);

		Assert.assertEquals(
			HttpServletResponse.SC_OK,
			HTTPTestUtil.invokeToHttpCode(
				_getGraphQLBody(1000), "graphql", Http.Method.POST));
		Assert.assertEquals(
			HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
			HTTPTestUtil.invokeToHttpCode(
				_getGraphQLBody(2000), "graphql", Http.Method.POST));
	}

	private void _testProcessFilterWithHeadless() throws Exception {
		HTTPTestUtil.customize(
		).withGuest(
		).apply(
			() -> {
				Assert.assertNotEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					HTTPTestUtil.invokeToHttpCode(
						_getBody(1), "headless-admin-user/v1.0/accounts",
						Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					HTTPTestUtil.invokeToHttpCode(
						_getBody(1000), "headless-admin-user/v1.0/accounts",
						Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						_getBody(1000), ContentTypes.APPLICATION_JSON,
						"en/o/headless-admin-user/v1.0/accounts"));
			}
		);

		Assert.assertNotEquals(
			HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
			HTTPTestUtil.invokeToHttpCode(
				_getBody(1000), "headless-admin-user/v1.0/accounts",
				Http.Method.POST));
		Assert.assertNotEquals(
			HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
			HTTPTestUtil.invokeToHttpCode(
				_getBody(2000), "headless-admin-user/v1.0/accounts",
				Http.Method.POST));
		Assert.assertEquals(
			HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
			HTTPTestUtil.invokeToHttpCode(
				_getBody(4000), "headless-admin-user/v1.0/accounts",
				Http.Method.POST));

		try (SafeCloseable safeCloseable =
				PropsValuesTestUtil.swapWithSafeCloseable(
					"REQUEST_BODY_JSON_MAX_TOKEN_COUNT", 5L)) {

			String endpoint =
				"headless-admin-user/v1.0/accounts/" +
					RandomTestUtil.randomLong();

			Assert.assertEquals(
				HttpServletResponse.SC_BAD_REQUEST,
				HTTPTestUtil.invokeToHttpCode(
					JSONUtil.put(
						"description", RandomTestUtil.randomString()
					).put(
						"name", RandomTestUtil.randomString()
					).toString(),
					endpoint, Http.Method.PATCH));
			Assert.assertEquals(
				HttpServletResponse.SC_NOT_FOUND,
				HTTPTestUtil.invokeToHttpCode(
					_getBody(2000), endpoint, Http.Method.PATCH));
		}
	}

	private void _testProcessFilterWithJSONWebService() throws Exception {
		HTTPTestUtil.customize(
		).withGuest(
		).withoutModulePath(
		).apply(
			() -> {
				Assert.assertEquals(
					HttpServletResponse.SC_OK,
					HTTPTestUtil.invokeToHttpCode(
						JSONUtil.putAll(
						).toString(),
						"api/jsonws/invoke", Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					HTTPTestUtil.invokeToHttpCode(
						JSONUtil.putAll(
							RandomTestUtil.randomString(1000)
						).toString(),
						"api/jsonws/invoke", Http.Method.POST));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						JSONUtil.putAll(
							RandomTestUtil.randomString(1000)
						).toString(),
						ContentTypes.APPLICATION_JSON, "en/api/jsonws/invoke"));
				Assert.assertEquals(
					HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
					_invokeToHttpCode(
						JSONUtil.putAll(
							RandomTestUtil.randomString(1000)
						).toString(),
						ContentTypes.MULTIPART_FORM_DATA + "; boundary=" +
							RandomTestUtil.randomString(),
						"api/jsonws/invoke"));
				Assert.assertEquals(
					HttpServletResponse.SC_OK,
					_invokeToHttpCode(
						StringBundler.concat(
							"active=true&", RandomTestUtil.randomString(), "=",
							RandomTestUtil.randomString(1000)),
						ContentTypes.APPLICATION_X_WWW_FORM_URLENCODED,
						"api/jsonws/country/get-countries"));
			}
		);
	}

	private void _waitForImportTask(String endpoint) throws Exception {
		while (true) {
			JSONObject importTaskJSONObject = HTTPTestUtil.invokeToJSONObject(
				null, endpoint, Http.Method.GET);

			String executeStatus = importTaskJSONObject.getString(
				"executeStatus");

			if (executeStatus.equals("COMPLETED")) {
				break;
			}

			Assert.assertNotEquals("FAILED", executeStatus);
		}
	}

}