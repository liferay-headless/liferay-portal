/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.portal.vulcan.internal.jaxrs.message.body;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import com.liferay.portal.kernel.servlet.RequestBodyMaxSizeUtil;
import com.liferay.portal.kernel.util.PropsValues;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.servlet.http.HttpServletRequest;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.ext.Provider;

import java.io.IOException;
import java.io.InputStream;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Type;

import java.util.Objects;

import org.apache.cxf.jaxrs.model.OperationResourceInfo;
import org.apache.cxf.message.Exchange;
import org.apache.cxf.message.Message;
import org.apache.cxf.phase.PhaseInterceptorChain;

/**
 * @author Javier Gamarra
 * @author Ivica Cardic
 */
@Consumes(MediaType.APPLICATION_JSON)
@Provider
public class JSONMessageBodyReader extends BaseMessageBodyReader {

	public JSONMessageBodyReader() {
		super(ObjectMapper.class, MediaType.APPLICATION_JSON_TYPE);
	}

	@Override
	public Object readFrom(
			Class clazz, Type type, Annotation[] annotations,
			MediaType mediaType, MultivaluedMap multivaluedMap,
			InputStream inputStream)
		throws IOException {

		_httpServletRequest.setAttribute(
			WebKeys.REQUEST_BODY_BATCH, Boolean.TRUE);

		if ((clazz != Object.class) || !_isBatch()) {
			try {
				return super.readFrom(
					clazz, type, annotations, mediaType, multivaluedMap,
					inputStream);
			}
			catch (StreamConstraintsException streamConstraintsException) {
				throw JsonMappingException.from(
					(JsonParser)null, streamConstraintsException.getMessage(),
					streamConstraintsException);
			}
		}

		byte[] bytes = RequestBodyMaxSizeUtil.read(
			_httpServletRequest, inputStream);

		try (JsonParser jsonParser = _jsonFactory.createParser(bytes)) {
			if (jsonParser.nextToken() == null) {
				throw new JsonParseException(
					jsonParser, "Request body is empty");
			}

			jsonParser.skipChildren();
		}

		return bytes;
	}

	@Override
	protected ObjectReader getObjectReader(
		Class<?> clazz, ObjectMapper objectMapper) {

		ObjectReader objectReader = objectMapper.readerFor(clazz);

		return objectReader.with(_getTokenLimitedJsonFactory(objectMapper));
	}

	private JsonFactory _getTokenLimitedJsonFactory(ObjectMapper objectMapper) {
		JsonFactory tokenLimitedJsonFactory = _tokenLimitedJsonFactory;

		if (tokenLimitedJsonFactory != null) {
			StreamReadConstraints streamReadConstraints =
				tokenLimitedJsonFactory.streamReadConstraints();

			if ((tokenLimitedJsonFactory.getCodec() == objectMapper) &&
				(streamReadConstraints.getMaxTokenCount() ==
					PropsValues.REQUEST_BODY_JSON_MAX_TOKEN_COUNT)) {

				return tokenLimitedJsonFactory;
			}
		}

		JsonFactory jsonFactory = objectMapper.getFactory();

		StreamReadConstraints streamReadConstraints =
			jsonFactory.streamReadConstraints();

		tokenLimitedJsonFactory = jsonFactory.rebuild(
		).streamReadConstraints(
			streamReadConstraints.rebuild(
			).maxTokenCount(
				PropsValues.REQUEST_BODY_JSON_MAX_TOKEN_COUNT
			).build()
		).build();

		tokenLimitedJsonFactory.setCodec(objectMapper);

		_tokenLimitedJsonFactory = tokenLimitedJsonFactory;

		return tokenLimitedJsonFactory;
	}

	private boolean _isBatch() {
		Message message = PhaseInterceptorChain.getCurrentMessage();

		if (message == null) {
			return false;
		}

		Exchange exchange = message.getExchange();

		OperationResourceInfo operationResourceInfo = exchange.get(
			OperationResourceInfo.class);

		if (operationResourceInfo == null) {
			return false;
		}

		Method annotatedMethod = operationResourceInfo.getAnnotatedMethod();

		for (Annotation[] parameterAnnotations :
				annotatedMethod.getParameterAnnotations()) {

			for (Annotation annotation : parameterAnnotations) {
				if (!(annotation instanceof QueryParam)) {
					continue;
				}

				QueryParam queryParam = (QueryParam)annotation;

				if (Objects.equals(queryParam.value(), "callbackURL")) {
					return true;
				}
			}
		}

		return false;
	}

	private static final JsonFactory _jsonFactory = new JsonFactory();

	@Context
	private HttpServletRequest _httpServletRequest;

	private volatile JsonFactory _tokenLimitedJsonFactory;

}