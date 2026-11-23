/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.batch.engine.action;

import com.liferay.petra.function.UnsafeFunction;
import com.liferay.petra.reflect.ReflectionUtil;
import com.liferay.portal.kernel.util.GetterUtil;

import java.lang.reflect.Method;

import java.util.HashMap;
import java.util.Map;

/**
 * @author Daniel Sanz
 */
public abstract class BaseDependencyManagementTaskAction {

	protected Object apply(
			UnsafeFunction<String, String, Exception> unsafeFunction,
			Object value)
		throws Exception {

		if (!(value instanceof Map)) {
			return unsafeFunction.apply(GetterUtil.getString(value));
		}

		Map<Object, Object> map = new HashMap<>();

		Map<?, ?> valueMap = (Map<?, ?>)value;

		for (Map.Entry<?, ?> entry : valueMap.entrySet()) {
			Object entryValue = entry.getValue();

			if (entryValue instanceof String) {
				entryValue = unsafeFunction.apply((String)entryValue);
			}

			map.put(entry.getKey(), entryValue);
		}

		return map;
	}

	protected Method fetchDeclaredMethod(
		Class<?> clazz, String name, Class<?>... parameterTypes) {

		if (clazz == Object.class) {
			return null;
		}

		Method method = ReflectionUtil.fetchDeclaredMethod(
			clazz, name, parameterTypes);

		if (method == null) {
			return fetchDeclaredMethod(
				clazz.getSuperclass(), name, parameterTypes);
		}

		return method;
	}

}