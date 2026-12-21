/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.portal.tools.rest.builder.test.client.http;

import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.test.rule.LiferayUnitTestRule;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;

/**
 * @author Allen Ziegenfus
 */
public class HttpInvokerTest {

	@ClassRule
	@Rule
	public static final LiferayUnitTestRule liferayUnitTestRule =
		LiferayUnitTestRule.INSTANCE;

	@Before
	public void setUp() throws Exception {
		_httpServer = HttpServer.create(
			new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);

		_httpServer.createContext(
			"/",
			httpExchange -> {
				Headers headers = httpExchange.getRequestHeaders();

				URI uri = httpExchange.getRequestURI();

				_rawPath.set(uri.getRawPath());

				_userAgent.set(headers.getFirst("User-Agent"));

				httpExchange.sendResponseHeaders(204, -1);

				httpExchange.close();
			});

		_httpServer.start();
	}

	@After
	public void tearDown() {
		_httpServer.stop(0);
	}

	@Test
	public void testInvoke() throws Exception {
		_invoke(HttpInvoker.newHttpInvoker());

		Assert.assertEquals(
			"Liferay REST Client " +
				"(com.liferay.portal.tools.rest.builder.test.client)",
			_userAgent.get());

		HttpInvoker httpInvoker = HttpInvoker.newHttpInvoker();
		String userAgent = RandomTestUtil.randomString();

		httpInvoker.header("user-agent", userAgent);

		_invoke(httpInvoker);

		Assert.assertEquals(userAgent, _userAgent.get());
	}

	@Test
	public void testMultiSegmentPath() throws Exception {
		InetSocketAddress inetSocketAddress = _httpServer.getAddress();

		HttpInvoker httpInvoker = HttpInvoker.newHttpInvoker();

		httpInvoker.path(
			"http://localhost:" + inetSocketAddress.getPort() +
				"/sites/{siteId}/site-pages/{friendlyUrlPath}");

		httpInvoker.multiSegmentPath("friendlyUrlPath", "/a b/c?d#e%");
		httpInvoker.path("siteId", 1);

		HttpInvoker.HttpResponse httpResponse = httpInvoker.invoke();

		Assert.assertEquals(204, httpResponse.getStatusCode());

		Assert.assertEquals(
			"/sites/1/site-pages//a%20b/c%3Fd%23e%25", _rawPath.get());

		httpInvoker = HttpInvoker.newHttpInvoker();

		httpInvoker.path(
			"http://localhost:" + inetSocketAddress.getPort() +
				"/site-pages/{friendlyUrlPath}");

		httpInvoker.multiSegmentPath("friendlyUrlPath", null);

		httpResponse = httpInvoker.invoke();

		Assert.assertEquals(204, httpResponse.getStatusCode());

		Assert.assertEquals("/site-pages/null", _rawPath.get());

		_assertInvalidMultiSegmentPathValue(".", "./x");
		_assertInvalidMultiSegmentPathValue(".", "a/.");
		_assertInvalidMultiSegmentPathValue("..", "../x");
		_assertInvalidMultiSegmentPathValue("..", "a/..");
		_assertInvalidMultiSegmentPathValue("..", "a/../b");
	}

	@Test
	public void testPath() throws Exception {
		InetSocketAddress inetSocketAddress = _httpServer.getAddress();

		HttpInvoker httpInvoker = HttpInvoker.newHttpInvoker();

		httpInvoker.path(
			"http://localhost:" + inetSocketAddress.getPort() +
				"/accounts/{externalReferenceCode}/roles/{roleId}");

		httpInvoker.path("externalReferenceCode", "../1/users/2?a#b c%");
		httpInvoker.path("roleId", 3);

		HttpInvoker.HttpResponse httpResponse = httpInvoker.invoke();

		Assert.assertEquals(204, httpResponse.getStatusCode());

		Assert.assertEquals(
			"/accounts/..%2F1%2Fusers%2F2%3Fa%23b%20c%25/roles/3",
			_rawPath.get());

		_assertInvalidPathValue(".");
		_assertInvalidPathValue("..");
	}

	private void _assertInvalidMultiSegmentPathValue(
		String invalidSegment, String value) {

		HttpInvoker httpInvoker = HttpInvoker.newHttpInvoker();

		try {
			httpInvoker.path("http://localhost/{name}");
			httpInvoker.multiSegmentPath("name", value);

			Assert.fail();
		}
		catch (IllegalArgumentException illegalArgumentException) {
			Assert.assertEquals(
				"Invalid path parameter value " + invalidSegment,
				illegalArgumentException.getMessage());
		}
	}

	private void _assertInvalidPathValue(String value) {
		HttpInvoker httpInvoker = HttpInvoker.newHttpInvoker();

		try {
			httpInvoker.path("http://localhost/{name}");
			httpInvoker.path("name", value);

			Assert.fail();
		}
		catch (IllegalArgumentException illegalArgumentException) {
			Assert.assertEquals(
				"Invalid path parameter value " + value,
				illegalArgumentException.getMessage());
		}
	}

	private void _invoke(HttpInvoker httpInvoker) throws Exception {
		InetSocketAddress inetSocketAddress = _httpServer.getAddress();

		httpInvoker.path("http://localhost:" + inetSocketAddress.getPort());

		HttpInvoker.HttpResponse httpResponse = httpInvoker.invoke();

		Assert.assertEquals(204, httpResponse.getStatusCode());
	}

	private HttpServer _httpServer;
	private final AtomicReference<String> _rawPath = new AtomicReference<>();
	private final AtomicReference<String> _userAgent = new AtomicReference<>();

}